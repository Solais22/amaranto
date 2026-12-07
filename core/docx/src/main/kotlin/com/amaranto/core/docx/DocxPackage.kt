package com.amaranto.core.docx

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Relación de una parte con otra. [type] es la última palabra del tipo: "styles", "image"… */
internal data class Relationship(val id: String, val type: String, val target: String, val external: Boolean)

/** El archivo .docx abierto: un zip de partes XML e imágenes, con límites de tamaño. */
internal class DocxPackage private constructor(private val entries: Map<String, ByteArray>) {

    fun bytes(path: String): ByteArray? = entries[path.lowercase()]

    fun xml(path: String): XmlNode? = bytes(path)?.let(Xml::parse)

    /** Relaciones de la parte [path]; con cadena vacía, las del paquete. */
    fun relationships(path: String): List<Relationship> {
        val folder = path.substringBeforeLast('/', "")
        val name = path.substringAfterLast('/')
        val file = (if (folder.isEmpty()) "" else "$folder/") + "_rels/$name.rels"
        val root = xml(file) ?: return emptyList()
        return root.children.mapNotNull { node ->
            val id = node["Id"] ?: return@mapNotNull null
            val target = node["Target"] ?: return@mapNotNull null
            val external = node["TargetMode"] == "External"
            Relationship(
                id = id,
                type = node["Type"].orEmpty().substringAfterLast('/'),
                target = if (external) target else resolve(folder, target),
                external = external,
            )
        }
    }

    private fun resolve(folder: String, target: String): String {
        val parts = ArrayList<String>()
        if (!target.startsWith("/")) parts.addAll(folder.split('/').filter { it.isNotEmpty() })
        for (part in target.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts.add(part)
            }
        }
        return parts.joinToString("/")
    }

    companion object {
        const val MaxFileBytes = 60 * 1024 * 1024
        private const val MaxEntries = 4_000
        private const val MegaByte = 1024 * 1024
        private const val MaxEntryBytes = 40 * MegaByte
        private const val MaxTotalBytes = 160 * 1024 * 1024

        fun open(file: ByteArray): DocxPackage {
            if (file.size > MaxFileBytes) throw DocxException("El archivo es demasiado grande")
            if (file.startsWith(0xD0, 0xCF, 0x11, 0xE0)) {
                throw DocxException(
                    "Es un archivo .doc antiguo o está protegido con contraseña. Guárdalo en Word como .docx sin contraseña.",
                )
            }
            if (!file.startsWith(0x50, 0x4B)) throw DocxException("No es un archivo de Word (.docx)")
            val entries = HashMap<String, ByteArray>()
            var count = 0
            var total = 0L
            try {
                ZipInputStream(ByteArrayInputStream(file)).use { zip ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (++count > MaxEntries) throw DocxException("El archivo tiene demasiadas partes")
                        if (entry.isDirectory) continue
                        val content = ByteArrayOutputStream()
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            total += read
                            // Un zip pequeño puede crecer sin medida al abrirlo.
                            if (content.size() + read > MaxEntryBytes) {
                                // Se dice cuál parte es la culpable: casi siempre es una imagen enorme.
                                throw DocxException(
                                    "El documento es demasiado grande: «${entry.name.substringAfterLast('/').take(40)}» " +
                                        "ocupa más de ${MaxEntryBytes / MegaByte} MB al abrirse",
                                )
                            }
                            if (total > MaxTotalBytes) {
                                throw DocxException(
                                    "El documento es demasiado grande: ocupa más de ${MaxTotalBytes / MegaByte} MB al abrirse",
                                )
                            }
                            content.write(buffer, 0, read)
                        }
                        // Los nombres no distinguen mayúsculas. Nunca se usan como rutas del teléfono.
                        entries[entry.name.removePrefix("/").lowercase()] = content.toByteArray()
                    }
                }
            } catch (error: ZipException) {
                throw DocxException("El archivo está dañado", error)
            } catch (error: java.io.EOFException) {
                throw DocxException("El archivo está incompleto", error)
            } catch (error: IllegalArgumentException) {
                throw DocxException("El archivo está dañado", error)
            }
            return DocxPackage(entries)
        }

        private fun ByteArray.startsWith(vararg prefix: Int): Boolean =
            size >= prefix.size && prefix.indices.all { this[it] == prefix[it].toByte() }
    }
}
