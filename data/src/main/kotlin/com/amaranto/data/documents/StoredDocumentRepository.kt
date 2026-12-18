package com.amaranto.data.documents

import com.amaranto.core.model.Document
import com.amaranto.core.model.io.DocumentCodec
import com.amaranto.core.model.io.UnreadableDocumentException
import com.amaranto.data.model.DocumentColor
import com.amaranto.data.model.DocumentSummary
import com.amaranto.data.model.TemplateKind
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Documentos guardados en el teléfono: las fichas en [index] y el contenido en [store]. */
class StoredDocumentRepository(
    private val index: DocumentIndex,
    private val store: ContentStore,
    private val clock: () -> Instant = Instant::now,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : DocumentRepository {

    // Los cambios van de uno en uno: cada uno lee una ficha y la vuelve a escribir.
    private val mutex = Mutex()

    override val documents: Flow<List<DocumentSummary>> = index.records.map { all ->
        all.filter { it.trashedAtMillis == null }
            .map { it.summary() }
            .sortedByDescending { it.updatedAt }
    }

    override val trash: Flow<List<DocumentSummary>> = index.records.map { all ->
        all.filter { it.trashedAtMillis != null }
            .sortedByDescending { it.trashedAtMillis }
            .map { it.summary() }
    }

    override suspend fun create(template: TemplateKind): String = locked {
        val base = if (template == TemplateKind.Blank) "Documento sin título" else template.title
        val record = DocumentRecord(
            id = newId(),
            title = uniqueTitle(base),
            pageCount = 1,
            updatedAtMillis = clock().toEpochMilli(),
            color = template.color.name,
        )
        // Primero el contenido: una ficha nunca queda sin su documento.
        store.write(record.id, DocumentCodec.encode(templateContent(template)))
        index.put(record)
        FreshDocuments.mark(record.id)
        record.id
    }

    override suspend fun add(title: String, content: Document, media: Map<String, ByteArray>): String = locked {
        val record = DocumentRecord(
            id = newId(),
            title = uniqueTitle(title.trim().ifEmpty { "Documento importado" }),
            pageCount = 1,
            updatedAtMillis = clock().toEpochMilli(),
            color = DocumentColor.Blue.name,
        )
        try {
            store.writeMedia(record.id, media)
            store.write(record.id, DocumentCodec.encode(content))
            index.put(record)
        } catch (error: Exception) {
            // Si algo falla (por ejemplo, el teléfono está lleno) no quedan restos.
            runCatching { store.delete(record.id) }
            throw error
        }
        record.id
    }

    override suspend fun addMedia(id: String, mediaId: String, bytes: ByteArray) = locked {
        store.writeMedia(id, mapOf(mediaId to bytes))
    }

    override suspend fun media(id: String): Map<String, ByteArray> = locked { store.readMedia(id) }

    override suspend fun mediaItem(id: String, mediaId: String): ByteArray? = locked { store.readMediaItem(id, mediaId) }

    override suspend fun rename(id: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        change(id) {
            if (it.title == clean) it else it.copy(title = clean, updatedAtMillis = clock().toEpochMilli())
        }
    }

    override suspend fun duplicate(id: String) = locked {
        val source = index.find(id)
        val content = source?.let { store.read(id) }
        if (source != null && content != null) {
            val copy = source.copy(
                id = newId(),
                title = uniqueTitle("${source.title} (copia)"),
                updatedAtMillis = clock().toEpochMilli(),
                favorite = false,
                trashedAtMillis = null,
            )
            store.writeMedia(copy.id, store.readMedia(id))
            store.write(copy.id, content)
            index.put(copy)
        }
    }

    override suspend fun setFavorite(id: String, favorite: Boolean) =
        change(id) { it.copy(favorite = favorite) }

    override suspend fun moveToTrash(id: String) =
        change(id) { it.copy(trashedAtMillis = it.trashedAtMillis ?: clock().toEpochMilli()) }

    override suspend fun restore(id: String) = change(id) { it.copy(trashedAtMillis = null) }

    override suspend fun deleteForever(id: String) = locked {
        // Solo se borra lo que ya está en la papelera.
        if (index.find(id)?.trashedAtMillis != null) remove(id)
    }

    override suspend fun purgeExpired() = locked {
        val limit = clock().minus(TrashRetention).toEpochMilli()
        index.all()
            .filter { record -> record.trashedAtMillis?.let { it <= limit } == true }
            .forEach { remove(it.id) }
    }

    override suspend fun content(id: String): Document? = locked {
        if (index.find(id) == null) {
            null
        } else {
            val bytes = store.read(id) ?: throw UnreadableDocumentException("Falta el archivo del documento")
            DocumentCodec.decode(bytes)
        }
    }

    override suspend fun saveContent(id: String, content: Document, pageCount: Int) = locked {
        val record = index.find(id)
        if (record != null) {
            val bytes = DocumentCodec.encode(content)
            val modified = store.read(id)?.contentEquals(bytes) != true
            if (modified) store.write(id, bytes)
            val updated = record.copy(
                pageCount = pageCount,
                updatedAtMillis = if (modified) clock().toEpochMilli() else record.updatedAtMillis,
            )
            if (updated != record) index.put(updated)
        }
    }

    /** La ficha se quita antes que el archivo: si algo falla queda un archivo suelto, no un hueco. */
    private suspend fun remove(id: String) {
        index.remove(id)
        store.delete(id)
    }

    private suspend fun change(id: String, transform: (DocumentRecord) -> DocumentRecord) = locked {
        val record = index.find(id)
        if (record != null) {
            val updated = transform(record)
            if (updated != record) index.put(updated)
        }
    }

    private suspend fun <T> locked(block: suspend () -> T): T =
        mutex.withLock { withContext(io) { block() } }

    /** Añade un número cuando ya hay un documento visible con ese nombre. */
    private suspend fun uniqueTitle(base: String): String {
        val used = index.all().filter { it.trashedAtMillis == null }.map { it.title }.toSet()
        if (base !in used) return base
        return generateSequence(2) { it + 1 }.map { "$base $it" }.first { it !in used }
    }

    private fun DocumentRecord.summary() = DocumentSummary(
        id = id,
        title = title,
        pageCount = pageCount,
        updatedAt = Instant.ofEpochMilli(updatedAtMillis),
        color = DocumentColor.entries.firstOrNull { it.name == color } ?: DocumentColor.Blue,
        favorite = favorite,
        trashedAt = trashedAtMillis?.let(Instant::ofEpochMilli),
    )

    companion object {
        /** Tiempo que un documento espera en la papelera antes de borrarse. */
        val TrashRetention: Duration = Duration.ofDays(30)
    }
}
