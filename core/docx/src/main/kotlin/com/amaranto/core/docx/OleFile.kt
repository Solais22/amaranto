package com.amaranto.core.docx

/**
 * Lector de archivos de Office antiguos: el contenedor «OLE 2» (también llamado CFB) de los
 * `.doc`, `.xls` y `.ppt` de Word 97 a 2003. Solo lee: busca flujos por nombre y los devuelve enteros.
 * El contenido se trata como no fiable: cada cadena de sectores se recorre con límites.
 */
internal class OleFile private constructor(
    private val data: ByteArray,
    private val sectorSize: Int,
    private val miniSectorSize: Int,
    private val miniCutoff: Int,
    private val fat: IntArray,
    private val entries: List<Entry>,
    private val miniStream: ByteArray,
    private val miniFat: IntArray,
) {
    private class Entry(val name: String, val type: Int, val start: Int, val size: Long)

    /** Nombres de los flujos del archivo. */
    val streamNames: List<String> get() = entries.filter { it.type == StreamType }.map { it.name }

    /** El contenido del flujo [name], o null si no existe. */
    fun stream(name: String): ByteArray? {
        val entry = entries.firstOrNull { it.type == StreamType && it.name == name } ?: return null
        if (entry.size > MaxStreamBytes) throw DocxException("El archivo es demasiado grande")
        val size = entry.size.toInt()
        return if (size < miniCutoff) readMini(entry.start, size) else readChain(entry.start, size)
    }

    private fun readChain(start: Int, size: Int): ByteArray {
        val out = ByteArray(size)
        var sector = start
        var written = 0
        var guard = 0
        while (written < size) {
            if (sector < 0 || sector >= fat.size || ++guard > fat.size) throw DocxException(Damaged)
            val from = (sector + 1).toLong() * sectorSize
            if (from + sectorSize > data.size) {
                // El último sector puede quedar cortado: se copia lo que haya.
                if (from >= data.size) throw DocxException(Damaged)
            }
            val count = minOf(sectorSize, size - written, (data.size - from).toInt())
            System.arraycopy(data, from.toInt(), out, written, count)
            written += count
            sector = fat[sector]
        }
        return out
    }

    private fun readMini(start: Int, size: Int): ByteArray {
        val out = ByteArray(size)
        var sector = start
        var written = 0
        var guard = 0
        while (written < size) {
            if (sector < 0 || sector >= miniFat.size || ++guard > miniFat.size) throw DocxException(Damaged)
            val from = sector.toLong() * miniSectorSize
            if (from >= miniStream.size) throw DocxException(Damaged)
            val count = minOf(miniSectorSize, size - written, (miniStream.size - from).toInt())
            System.arraycopy(miniStream, from.toInt(), out, written, count)
            written += count
            sector = miniFat[sector]
        }
        return out
    }

    companion object {
        private const val Damaged = "El archivo de Word está dañado"
        private const val StreamType = 2
        private const val RootType = 5
        private const val EndOfChain = -2
        private const val Free = -1
        private const val HeaderSize = 512
        private const val DirectoryEntrySize = 128
        private const val MaxStreamBytes = 200L * 1024 * 1024
        private val Signature = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte(),
        )

        /** Si [file] empieza con la firma de un archivo OLE 2. */
        fun isOle(file: ByteArray): Boolean =
            file.size >= HeaderSize && Signature.indices.all { file[it] == Signature[it] }

        fun open(file: ByteArray): OleFile {
            if (!isOle(file)) throw DocxException("Este archivo no es un documento de Word")
            val shift = u16(file, 0x1E)
            val miniShift = u16(file, 0x20)
            if (shift !in 7..16 || miniShift !in 4..shift) throw DocxException(Damaged)
            val sectorSize = 1 shl shift
            val miniSectorSize = 1 shl miniShift
            val fatSectors = i32(file, 0x2C)
            val firstDirectory = i32(file, 0x30)
            val miniCutoff = i32(file, 0x38)
            val firstMiniFat = i32(file, 0x3C)
            val miniFatSectors = i32(file, 0x40)
            val firstDifat = i32(file, 0x44)
            val difatSectors = i32(file, 0x48)
            if (fatSectors < 0 || miniFatSectors < 0 || difatSectors < 0) throw DocxException(Damaged)
            val totalSectors = (file.size - HeaderSize) / sectorSize + 1
            if (fatSectors > totalSectors || miniFatSectors > totalSectors || difatSectors > totalSectors) {
                throw DocxException(Damaged)
            }

            fun sectorOffset(sector: Int): Int {
                val offset = (sector.toLong() + 1) * sectorSize
                if (sector < 0 || offset + sectorSize > file.size + sectorSize - 1 || offset >= file.size) {
                    throw DocxException(Damaged)
                }
                return offset.toInt()
            }

            // Dónde están los sectores de la tabla de asignación (FAT): 109 en la cabecera y el resto en la DIFAT.
            val fatLocations = ArrayList<Int>()
            for (i in 0 until 109) {
                val sector = i32(file, 0x4C + i * 4)
                if (sector >= 0) fatLocations.add(sector)
            }
            var difat = firstDifat
            var guard = 0
            val perDifat = sectorSize / 4 - 1
            while (difat >= 0 && guard++ < difatSectors) {
                val base = sectorOffset(difat)
                for (i in 0 until perDifat) {
                    val sector = i32Safe(file, base + i * 4)
                    if (sector >= 0) fatLocations.add(sector)
                }
                difat = i32Safe(file, base + perDifat * 4)
            }
            val perSector = sectorSize / 4
            val fat = IntArray(fatLocations.size * perSector)
            fatLocations.forEachIndexed { n, sector ->
                val base = sectorOffset(sector)
                for (i in 0 until perSector) fat[n * perSector + i] = i32Safe(file, base + i * 4)
            }

            fun chain(start: Int): List<Int> {
                val result = ArrayList<Int>()
                var sector = start
                while (sector >= 0) {
                    if (sector >= fat.size || result.size > fat.size) throw DocxException(Damaged)
                    result.add(sector)
                    sector = fat[sector]
                }
                return result
            }

            // Directorio: entradas de 128 bytes repartidas en una cadena de sectores.
            val directory = java.io.ByteArrayOutputStream()
            for (sector in chain(firstDirectory)) directory.write(file, sectorOffset(sector), sectorSize)
            val raw = directory.toByteArray()
            val entries = ArrayList<Entry>()
            for (base in 0 until raw.size / DirectoryEntrySize) {
                val at = base * DirectoryEntrySize
                val nameBytes = u16(raw, at + 0x40)
                val type = raw[at + 0x42].toInt()
                if (type == 0 || nameBytes < 2 || nameBytes > 64) {
                    entries.add(Entry("", 0, Free, 0))
                    continue
                }
                val name = String(raw, at, nameBytes - 2, Charsets.UTF_16LE)
                val size = i32(raw, at + 0x78).toLong() and 0xFFFFFFFFL
                entries.add(Entry(name, type, i32(raw, at + 0x74), size))
            }
            val root = entries.firstOrNull { it.type == RootType } ?: throw DocxException(Damaged)

            fun read(chain: List<Int>, limit: Long): ByteArray {
                val size = minOf(limit, chain.size.toLong() * sectorSize).toInt()
                val out = ByteArray(size)
                var written = 0
                for (sector in chain) {
                    if (written >= size) break
                    val base = sectorOffset(sector)
                    val count = minOf(sectorSize, size - written, file.size - base)
                    System.arraycopy(file, base, out, written, count)
                    written += count
                }
                return out
            }

            val miniFat = if (miniFatSectors == 0 || firstMiniFat < 0) {
                IntArray(0)
            } else {
                val bytes = read(chain(firstMiniFat), Long.MAX_VALUE)
                IntArray(bytes.size / 4) { i32(bytes, it * 4) }
            }
            val miniStream = if (root.start >= 0 && root.size > 0) {
                read(chain(root.start), root.size)
            } else {
                ByteArray(0)
            }
            return OleFile(file, sectorSize, miniSectorSize, miniCutoff, fat, entries, miniStream, miniFat)
        }

        private fun u16(b: ByteArray, at: Int): Int {
            if (at < 0 || at + 2 > b.size) throw DocxException(Damaged)
            return (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)
        }

        private fun i32(b: ByteArray, at: Int): Int {
            if (at < 0 || at + 4 > b.size) throw DocxException(Damaged)
            return (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or
                ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)
        }

        private fun i32Safe(b: ByteArray, at: Int): Int = i32(b, at)
    }
}
