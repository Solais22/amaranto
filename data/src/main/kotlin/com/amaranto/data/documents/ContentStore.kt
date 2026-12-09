package com.amaranto.data.documents

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Contenido de cada documento, un archivo por documento. Va fuera de la base de datos porque
 * Android no puede leer filas de más de unos 2 MB y un documento largo puede pasarlos.
 *
 * Las llamadas bloquean: se hacen fuera del hilo principal.
 */
class ContentStore(private val directory: File) {

    /** El contenido guardado, o null si no hay ninguno. */
    @Throws(IOException::class)
    fun read(id: String): ByteArray? {
        val file = file(id)
        return if (file.exists()) file.readBytes() else null
    }

    /**
     * Sustituye el contenido de una vez: se escribe en un archivo aparte, se fuerza a disco y
     * se cambia por el anterior. Si la app se cierra a medias, queda el anterior entero.
     */
    @Throws(IOException::class)
    fun write(id: String, content: ByteArray) {
        val target = file(id)
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("No se pudo crear la carpeta de documentos")
        }
        val draft = File(directory, "$id.tmp")
        try {
            FileOutputStream(draft).use { stream ->
                stream.write(content)
                stream.fd.sync()
            }
            Files.move(
                draft.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            if (draft.exists()) draft.delete()
        }
    }

    /** Borra el contenido y las imágenes de un documento. */
    @Throws(IOException::class)
    fun delete(id: String) {
        Files.deleteIfExists(file(id).toPath())
        val images = mediaFolder(id)
        images.listFiles()?.forEach { Files.deleteIfExists(it.toPath()) }
        Files.deleteIfExists(images.toPath())
    }

    /** Guarda las imágenes de un documento nuevo. Se llama antes de que el documento exista. */
    @Throws(IOException::class)
    fun writeMedia(id: String, media: Map<String, ByteArray>) {
        val folder = mediaFolder(id)
        if (media.isEmpty()) return
        if (!folder.isDirectory && !folder.mkdirs()) {
            throw IOException("No se pudo crear la carpeta de imágenes")
        }
        for ((name, bytes) in media) {
            require(MediaName.matches(name)) { "Nombre de imagen no válido: $name" }
            FileOutputStream(File(folder, name)).use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
        }
    }

    /** Las imágenes de un documento; vacío si no tiene. */
    @Throws(IOException::class)
    fun readMedia(id: String): Map<String, ByteArray> =
        mediaFolder(id).listFiles().orEmpty().sortedBy { it.name }.associate { it.name to it.readBytes() }

    /** Una imagen de un documento; null si no existe o su nombre no es válido. */
    @Throws(IOException::class)
    fun readMediaItem(id: String, name: String): ByteArray? {
        if (!MediaName.matches(name)) return null
        val file = File(mediaFolder(id), name)
        return if (file.isFile) file.readBytes() else null
    }

    private fun file(id: String): File = File(directory, "${checked(id)}.amd")

    private fun mediaFolder(id: String): File = File(File(directory, "imagenes"), checked(id))

    private fun checked(id: String): String {
        require(id.isNotEmpty() && id.all { it.isLetterOrDigit() || it == '-' }) {
            "Identificador no válido: $id"
        }
        return id
    }

    private companion object {
        /** Sin separadores de carpetas ni nombres ocultos. */
        val MediaName = Regex("[A-Za-z0-9_-][A-Za-z0-9._-]*")
    }
}
