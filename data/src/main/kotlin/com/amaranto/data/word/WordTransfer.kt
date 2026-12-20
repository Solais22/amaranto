package com.amaranto.data.word

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.amaranto.core.docx.DocReader
import com.amaranto.core.docx.DocxException
import com.amaranto.core.docx.DocxReader
import com.amaranto.core.docx.DocxWriter
import com.amaranto.core.docx.OdtReader
import com.amaranto.core.docx.OdtWriter
import com.amaranto.core.model.Document
import com.amaranto.core.model.io.Html
import com.amaranto.core.model.io.PlainText
import com.amaranto.core.model.io.Rtf
import com.amaranto.data.documents.DocumentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Un archivo de Word ya convertido en documento; [warnings] es lo que no se pudo conservar. */
data class OpenedWord(val documentId: String, val warnings: List<String>)

/** Un fallo al abrir o guardar un archivo; el mensaje es para la persona. */
class WordTransferException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Trae y lleva archivos de Word a través del selector de Android. La app solo accede al
 * archivo que la persona elige: no pide permisos de almacenamiento.
 */
class WordTransfer @Inject constructor(
    @ApplicationContext context: Context,
    private val documents: DocumentRepository,
) {
    private val resolver: ContentResolver = context.contentResolver

    /**
     * Crea un documento nuevo a partir del archivo; el original no se toca.
     *
     * @throws WordTransferException si no se puede leer o no es un archivo de Word.
     */
    suspend fun open(uri: Uri): OpenedWord = withContext(Dispatchers.IO) {
        // Solo archivos que otra app entrega: nunca rutas, que podrían apuntar a datos propios.
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            throw WordTransferException("Ese archivo no se puede abrir desde aquí")
        }
        val bytes = try {
            resolver.openInputStream(uri)?.use(::readLimited)
        } catch (error: WordTransferException) {
            throw error
        } catch (error: IOException) {
            throw WordTransferException(Unreadable, error)
        } catch (error: SecurityException) {
            throw WordTransferException(Unreadable, error)
        } ?: throw WordTransferException(Unreadable)

        val name = displayName(uri)
        if (WordNames.isRtf(name) || resolver.getType(uri) in RtfMimeTypes || Rtf.looksLikeRtf(bytes)) {
            // Texto enriquecido: el archivo es ASCII (lo demás va escapado), así que se lee byte a byte.
            val text = String(bytes, Charsets.ISO_8859_1)
            val rtfId = try {
                Rtf.read(text).let { documents.add(Rtf.titleOf(text) ?: WordNames.title(name), it.document, it.media) }
            } catch (error: IOException) {
                throw WordTransferException("No se pudo guardar el documento en el teléfono", error)
            }
            return@withContext OpenedWord(
                rtfId,
                listOf("Las notas, los estilos y los encabezados del archivo no se importan; de las imágenes solo entran las PNG y JPEG."),
            )
        }
        if (WordNames.isHtml(name) || resolver.getType(uri) == Html.MimeType) {
            // Página web: se lee como UTF-8 con el lector propio de Amaranto.
            val text = String(bytes, Charsets.UTF_8)
            val webId = try {
                Html.read(text).let { documents.add(Html.titleOf(text) ?: WordNames.title(name), it.document, it.media) }
            } catch (error: IOException) {
                throw WordTransferException("No se pudo guardar el documento en el teléfono", error)
            }
            return@withContext OpenedWord(
                webId,
                listOf("Del diseño de la página solo se toma el formato del texto y las imágenes incrustadas; las que están en internet no se descargan."),
            )
        }
        if (WordNames.isText(name) || resolver.getType(uri)?.startsWith("text/") == true) {
            // Texto o Markdown: se lee como UTF-8 y se convierte en un documento nuevo.
            val converted = PlainText.import(String(bytes, Charsets.UTF_8), WordNames.isMarkdown(name))
            val textId = try {
                documents.add(WordNames.title(name), converted, emptyMap())
            } catch (error: IOException) {
                throw WordTransferException("No se pudo guardar el documento en el teléfono", error)
            }
            return@withContext OpenedWord(textId, emptyList())
        }
        if (WordNames.isOdt(name) || resolver.getType(uri) == OdtWriter.MimeType) {
            val odt = try {
                OdtReader.read(bytes)
            } catch (error: DocxException) {
                throw WordTransferException(error.message.orEmpty(), error)
            }
            val odtId = try {
                documents.add(odt.title ?: WordNames.title(name), odt.document, odt.media)
            } catch (error: IOException) {
                throw WordTransferException("No se pudo guardar el documento en el teléfono", error)
            }
            return@withContext OpenedWord(odtId, odt.losses)
        }
        val imported = try {
            // Un .doc antiguo (Word 97 a 2003) tiene otro formato por dentro: se reconoce por su firma.
            if (DocReader.looksLikeDoc(bytes)) DocReader.read(bytes) else DocxReader.read(bytes)
        } catch (error: DocxException) {
            throw WordTransferException(error.message.orEmpty(), error)
        }
        val id = try {
            documents.add(WordNames.title(name), imported.document, imported.media)
        } catch (error: IOException) {
            throw WordTransferException("No se pudo guardar el documento en el teléfono", error)
        }
        OpenedWord(id, imported.losses)
    }

    /**
     * Lee el archivo solo para compararlo: no se guarda en la biblioteca ni se toca el original.
     *
     * @throws WordTransferException si no se puede leer o no es un formato conocido.
     */
    suspend fun readForComparison(uri: Uri): Document = withContext(Dispatchers.IO) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            throw WordTransferException("Ese archivo no se puede abrir desde aquí")
        }
        val bytes = try {
            resolver.openInputStream(uri)?.use(::readLimited)
        } catch (error: WordTransferException) {
            throw error
        } catch (error: IOException) {
            throw WordTransferException(Unreadable, error)
        } catch (error: SecurityException) {
            throw WordTransferException(Unreadable, error)
        } ?: throw WordTransferException(Unreadable)
        val name = displayName(uri)
        val type = resolver.getType(uri)
        try {
            when {
                WordNames.isRtf(name) || type in RtfMimeTypes || Rtf.looksLikeRtf(bytes) ->
                    Rtf.read(String(bytes, Charsets.ISO_8859_1)).document
                WordNames.isHtml(name) || type == Html.MimeType -> Html.read(String(bytes, Charsets.UTF_8)).document
                WordNames.isText(name) || type?.startsWith("text/") == true ->
                    PlainText.import(String(bytes, Charsets.UTF_8), WordNames.isMarkdown(name))
                WordNames.isOdt(name) || type == OdtWriter.MimeType -> OdtReader.read(bytes).document
                DocReader.looksLikeDoc(bytes) -> DocReader.read(bytes).document
                else -> DocxReader.read(bytes).document
            }
        } catch (error: DocxException) {
            throw WordTransferException(error.message.orEmpty(), error)
        }
    }

    /**
     * Escribe [content], el contenido del documento [documentId], en el archivo elegido.
     *
     * @throws WordTransferException si no se puede escribir.
     */
    suspend fun save(
        uri: Uri,
        documentId: String,
        content: Document,
        title: String,
        /** Cambia el documento y sus imágenes justo antes de escribir (p. ej. figuras al tamaño actual). */
        prepare: (Document, Map<String, ByteArray>) -> Pair<Document, Map<String, ByteArray>> = { d, m -> d to m },
    ) =
        withContext(Dispatchers.IO) {
            try {
                // Se prepara entero antes de tocar el destino.
                val (finalContent, finalMedia) = prepare(content, documents.media(documentId))
                val bytes = DocxWriter.write(finalContent, finalMedia, title)
                val stream = resolver.openOutputStream(uri, "wt")
                    ?: throw WordTransferException(Unwritable)
                stream.use { it.write(bytes) }
            } catch (error: WordTransferException) {
                throw error
            } catch (error: IOException) {
                throw WordTransferException(Unwritable, error)
            } catch (error: SecurityException) {
                throw WordTransferException(Unwritable, error)
            } catch (error: UnsupportedOperationException) {
                throw WordTransferException(Unwritable, error)
            } catch (error: IllegalArgumentException) {
                throw WordTransferException(Unwritable, error)
            }
        }

    /**
     * Escribe [content] como texto (o Markdown) en el archivo elegido; solo lleva lo que ese
     * formato puede decir.
     *
     * @throws WordTransferException si no se puede escribir.
     */
    suspend fun saveText(uri: Uri, content: Document, markdown: Boolean) = withContext(Dispatchers.IO) {
        try {
            val bytes = PlainText.export(content, markdown).toByteArray(Charsets.UTF_8)
            val stream = resolver.openOutputStream(uri, "wt") ?: throw WordTransferException(Unwritable)
            stream.use { it.write(bytes) }
        } catch (error: WordTransferException) {
            throw error
        } catch (error: IOException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: SecurityException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: UnsupportedOperationException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: IllegalArgumentException) {
            throw WordTransferException(Unwritable, error)
        }
    }

    /**
     * Escribe [content] como página web (.html) en el archivo elegido; las imágenes PNG y JPEG (GIF solo en .html) viajan dentro del archivo.
     *
     * @throws WordTransferException si no se puede escribir.
     */
    suspend fun saveHtml(uri: Uri, content: Document, title: String, media: Map<String, ByteArray>) = withContext(Dispatchers.IO) {
        try {
            val bytes = Html.export(content, title, media).toByteArray(Charsets.UTF_8)
            val stream = resolver.openOutputStream(uri, "wt") ?: throw WordTransferException(Unwritable)
            stream.use { it.write(bytes) }
        } catch (error: WordTransferException) {
            throw error
        } catch (error: IOException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: SecurityException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: UnsupportedOperationException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: IllegalArgumentException) {
            throw WordTransferException(Unwritable, error)
        }
    }

    /**
     * Escribe [content] como documento de OpenDocument Texto (.odt) en el archivo elegido.
     *
     * @throws WordTransferException si no se puede escribir.
     */
    suspend fun saveOdt(uri: Uri, content: Document, title: String, media: Map<String, ByteArray>) = withContext(Dispatchers.IO) {
        try {
            val bytes = OdtWriter.write(content, media, title)
            val stream = resolver.openOutputStream(uri, "wt") ?: throw WordTransferException(Unwritable)
            stream.use { it.write(bytes) }
        } catch (error: WordTransferException) {
            throw error
        } catch (error: IOException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: SecurityException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: UnsupportedOperationException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: IllegalArgumentException) {
            throw WordTransferException(Unwritable, error)
        }
    }

    /**
     * Escribe [content] como texto enriquecido (.rtf) en el archivo elegido; las imágenes PNG y JPEG (GIF solo en .html) viajan dentro del archivo.
     *
     * @throws WordTransferException si no se puede escribir.
     */
    suspend fun saveRtf(uri: Uri, content: Document, title: String, media: Map<String, ByteArray>) = withContext(Dispatchers.IO) {
        try {
            val bytes = Rtf.export(content, title, media).toByteArray(Charsets.ISO_8859_1)
            val stream = resolver.openOutputStream(uri, "wt") ?: throw WordTransferException(Unwritable)
            stream.use { it.write(bytes) }
        } catch (error: WordTransferException) {
            throw error
        } catch (error: IOException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: SecurityException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: UnsupportedOperationException) {
            throw WordTransferException(Unwritable, error)
        } catch (error: IllegalArgumentException) {
            throw WordTransferException(Unwritable, error)
        }
    }

    private fun readLimited(stream: InputStream): ByteArray {
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            if (result.size() + read > DocxReader.MaxFileBytes) {
                throw WordTransferException("El archivo es demasiado grande")
            }
            result.write(buffer, 0, read)
        }
        return result.toByteArray()
    }

    /** El nombre del archivo, si quien lo entrega lo dice. */
    private fun displayName(uri: Uri): String? = try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
        }
    } catch (_: RuntimeException) {
        // Cada app implementa esta consulta a su manera; sin nombre se usa uno genérico.
        null
    }

    companion object {
        const val MimeType = DocxWriter.MimeType
        const val OdtMimeType = OdtWriter.MimeType

        /** Lo que ofrece el selector: algunas apps entregan los `.docx` sin decir qué son. */
        val OpenTypes = listOf(
            MimeType, "application/octet-stream", "text/plain", "text/markdown", "text/x-markdown", Html.MimeType, Rtf.MimeType, "text/rtf", OdtWriter.MimeType,
            "application/msword",
        )

        const val TextMimeType = "text/plain"
        val RtfMimeTypes = setOf(Rtf.MimeType, "text/rtf")
        const val MarkdownMimeType = "text/markdown"

        private const val Unreadable = "No se pudo leer el archivo"
        private const val Unwritable = "No se pudo guardar el archivo. Prueba en otra carpeta."
    }
}
