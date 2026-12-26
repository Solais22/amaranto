package com.amaranto.data.documents

import com.amaranto.core.model.Document
import com.amaranto.core.model.io.DocumentCodec
import java.io.File
import java.io.IOException
import java.util.UUID

/** Una plantilla guardada por el usuario. */
data class UserTemplate(val id: String, val name: String)

/**
 * Plantillas propias: una copia del documento y de sus imágenes, aparte de los documentos.
 * Las llamadas bloquean: se hacen fuera del hilo principal.
 */
class UserTemplates(private val directory: File) {

    private val store = ContentStore(directory)

    /** Por orden alfabético. */
    fun list(): List<UserTemplate> = directory.listFiles().orEmpty()
        .filter { it.name.endsWith(NameSuffix) }
        .map { UserTemplate(it.name.removeSuffix(NameSuffix), it.readText()) }
        .sortedBy { it.name.lowercase() }

    /** Guarda la plantilla; si ya hay una con ese nombre, la sustituye. */
    @Throws(IOException::class)
    fun save(name: String, content: Document, media: Map<String, ByteArray>): UserTemplate {
        val clean = name.trim().ifEmpty { "Sin título" }
        val previous = list().filter { it.name == clean }
        val id = UUID.randomUUID().toString()
        store.write(id, DocumentCodec.encode(content))
        store.writeMedia(id, media)
        // El nombre se escribe al final: hasta entonces la plantilla no aparece en la lista.
        File(directory, id + NameSuffix).writeText(clean)
        previous.forEach { delete(it.id) }
        return UserTemplate(id, clean)
    }

    /** El contenido y las imágenes, o null si ya no existe. */
    @Throws(IOException::class)
    fun load(id: String): Pair<Document, Map<String, ByteArray>>? {
        val bytes = store.read(id) ?: return null
        return DocumentCodec.decode(bytes) to store.readMedia(id)
    }

    @Throws(IOException::class)
    fun delete(id: String) {
        File(directory, id + NameSuffix).delete()
        store.delete(id)
    }

    private companion object {
        const val NameSuffix = ".nombre"
    }
}
