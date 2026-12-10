package com.amaranto.core.docx

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Relación de una parte con otra. [type] es la última palabra del tipo: "styles", "image"… */
internal data class Relationship(val id: String, val type: String, val target: String, val external: Boolean)

/**
 * El archivo .docx abierto: un zip de partes XML e imágenes, con límites de tamaño. Las partes
 * pequeñas se guardan en memoria; las que pasan de [SmallEntryBytes] (casi siempre el cuerpo de un
 * documento enorme) se vuelven a abrir del zip solo cuando se piden y se leen como flujo.
 */
internal class DocxPackage private constructor(
    private val file: ByteArray,
    private val entries: Map<String, ByteArray>,
    private val large: Set<String>,
) {

    private fun key(path: String) = path.lowercase()

    fun bytes(path: String): ByteArray? {
        val name = key(path)
        entries[name]?.let { return it }
        if (name !in large) return null
        val result = ByteArrayOutputStream()
        openLarge(name, MaxEntryBytes)?.use { it.copyTo(result) }
        return result.toByteArray()
    }

    fun xml(path: String): XmlNode? {
        val name = key(path)
        entries[name]?.let { return Xml.parse(it) }
        return if (name in large) openLarge(name, MaxEntryBytes)?.use(Xml::parse) else null
    }

    /** La parte como árbol que conserva el orden del texto entre elementos (`#text`). */
    fun xmlMixed(path: String): XmlNode? = bytes(path)?.let { Xml.parseMixed(it) }

    /** La parte como flujo, sin cargarla entera. Quien la lea debe cerrarla. */
    fun stream(path: String): InputStream? {
        val name = key(path)
        entries[name]?.let { return ByteArrayInputStream(it) }
        return if (name in large) openLarge(name, MaxStreamBytes) else null
    }

    /** Busca [name] en el zip y devuelve su contenido, que lanza [DocxException] si pasa de [limit]. */
    private fun openLarge(name: String, limit: Long): InputStream? {
        val zip = ZipInputStream(ByteArrayInputStream(file))
        try {
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.removePrefix("/").lowercase() == name) return Limited(zip, limit, entry.name)
            }
        } catch (error: ZipException) {
            zip.close()
            throw DocxException("El archivo está dañado", error)
        }
        zip.close()
        return null
    }

    /** Corta la lectura de una parte que crece más de lo permitido. */
    private class Limited(input: InputStream, private val limit: Long, private val name: String) :
        FilterInputStream(input) {
        private var total = 0L

        private fun count(read: Int) {
            if (read > 0) total += read
            if (total > limit) throw tooLarge(name, limit)
        }

        override fun read(): Int = super.read().also { count(if (it >= 0) 1 else 0) }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            super.read(buffer, offset, length).also(::count)
    }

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
        const val MaxFileBytes = 100 * 1024 * 1024
        private const val MaxEntries = 4_000
        private const val MegaByte = 1024 * 1024L
        /** Partes de más de esto no se guardan al abrir: se releen cuando hacen falta. */
        private const val SmallEntryBytes = 8 * MegaByte
        /** Lo más que puede ocupar una imagen o una parte pequeña al abrirse. */
        private const val MaxEntryBytes = 40 * MegaByte
        /** Lo más que puede ocupar el XML que se lee como flujo (el cuerpo de un documento enorme). */
        private const val MaxStreamBytes = 400 * MegaByte
        /** Lo más que se guarda en memoria de todas las partes juntas. */
        private const val MaxKeptBytes = 160 * MegaByte
        /** Lo más que se descomprime al recorrer el zip, para frenar las bombas de compresión. */
        private const val MaxTotalBytes = 600 * MegaByte

        private fun tooLarge(name: String, limit: Long) = DocxException(
            "El documento es demasiado grande: «${name.substringAfterLast('/').take(40)}» " +
                "ocupa más de ${limit / MegaByte} MB al abrirse",
        )

        fun open(file: ByteArray): DocxPackage {
            if (file.size > MaxFileBytes) throw DocxException("El archivo es demasiado grande")
            if (file.startsWith(0xD0, 0xCF, 0x11, 0xE0)) {
                throw DocxException(
                    "Es un archivo .doc antiguo o está protegido con contraseña. Guárdalo en Word como .docx sin contraseña.",
                )
            }
            if (!file.startsWith(0x50, 0x4B)) throw DocxException("No es un archivo de Word (.docx)")
            val entries = HashMap<String, ByteArray>()
            val large = HashSet<String>()
            var count = 0
            var total = 0L
            var kept = 0L
            try {
                ZipInputStream(ByteArrayInputStream(file)).use { zip ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (++count > MaxEntries) throw DocxException("El archivo tiene demasiadas partes")
                        if (entry.isDirectory) continue
                        val content = ByteArrayOutputStream()
                        var size = 0L
                        var overflow = false
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            size += read
                            total += read
                            // Un zip pequeño puede crecer sin medida al abrirlo.
                            if (size > MaxStreamBytes) throw tooLarge(entry.name, MaxStreamBytes)
                            if (total > MaxTotalBytes) {
                                throw DocxException(
                                    "El documento es demasiado grande: ocupa más de ${MaxTotalBytes / MegaByte} MB al abrirse",
                                )
                            }
                            if (!overflow && size > SmallEntryBytes) overflow = true
                            if (!overflow) content.write(buffer, 0, read)
                        }
                        // Los nombres no distinguen mayúsculas. Nunca se usan como rutas del teléfono.
                        val name = entry.name.removePrefix("/").lowercase()
                        if (overflow) {
                            large.add(name)
                            entries.remove(name)
                        } else {
                            kept += size
                            if (kept > MaxKeptBytes) {
                                throw DocxException(
                                    "El documento es demasiado grande: sus partes ocupan más de ${MaxKeptBytes / MegaByte} MB",
                                )
                            }
                            large.remove(name)
                            entries[name] = content.toByteArray()
                        }
                    }
                }
            } catch (error: ZipException) {
                throw DocxException("El archivo está dañado", error)
            } catch (error: java.io.EOFException) {
                throw DocxException("El archivo está incompleto", error)
            } catch (error: IllegalArgumentException) {
                throw DocxException("El archivo está dañado", error)
            }
            return DocxPackage(file, entries, large)
        }

        private fun ByteArray.startsWith(vararg prefix: Int): Boolean =
            size >= prefix.size && prefix.indices.all { this[it] == prefix[it].toByte() }
    }
}
