package com.amaranto.feature.editor.media

import android.content.Context
import com.amaranto.core.model.Document
import com.amaranto.core.model.io.DocumentCodec
import java.io.File
import java.io.IOException

/**
 * Copia de recuperación de un documento con cambios sin guardar. Con «Guardar a mano», si Android
 * cierra la app mientras está en segundo plano, esta copia permite recuperar lo escrito.
 * Vive en la carpeta privada de la app y se borra al guardar o descartar.
 */
internal class RecoveryDraft(context: Context, documentId: String) {
    private val folder = File(context.filesDir, "recuperacion")
    private val file = File(folder, documentId.filter { it.isLetterOrDigit() || it == '-' || it == '_' } + ".borrador")

    /** Escribe [document] sin dejar un archivo a medias si algo falla. */
    fun write(document: Document) {
        folder.mkdirs()
        val temporary = File(folder, file.name + ".tmp")
        try {
            temporary.writeBytes(DocumentCodec.encode(document))
            if (!temporary.renameTo(file)) throw IOException("No se pudo guardar la copia de recuperación")
        } catch (error: IOException) {
            temporary.delete()
            throw error
        }
    }

    /** La copia guardada, o null si no hay o no se puede leer (en ese caso se borra). */
    fun read(): Document? {
        if (!file.isFile) return null
        return try {
            DocumentCodec.decode(file.readBytes())
        } catch (error: Exception) {
            file.delete()
            null
        }
    }

    fun clear() {
        file.delete()
        File(folder, file.name + ".tmp").delete()
    }
}
