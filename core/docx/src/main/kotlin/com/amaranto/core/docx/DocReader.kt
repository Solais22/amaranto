package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.VerticalPosition

/**
 * Lee archivos `.doc` de Word 97 a 2003 (formato binario [MS-DOC] dentro de un contenedor OLE).
 *
 * Se leen el texto, los estilos de título, el formato de letra (negrita, cursiva, subrayado, tachado,
 * tamaño, color, tipo de letra, resaltado, mayúsculas, super y subíndice), la alineación, las sangrías y
 * los espacios de los párrafos, las tablas, los saltos de página, los enlaces y el tamaño de hoja de cada
 * sección. Imágenes, formas, listas, encabezados, pies y notas no se importan, y el archivo lo avisa.
 * El contenido se trata como no fiable.
 */
object DocReader {
    /** Si [file] tiene la firma de un archivo de Office antiguo (OLE 2). */
    fun looksLikeDoc(file: ByteArray): Boolean = OleFile.isOle(file)

    /** @throws DocxException si el archivo no es un documento de Word legible. */
    fun read(file: ByteArray): DocxImport = try {
        Parser(file).run()
    } catch (error: DocxException) {
        throw error
    } catch (error: RuntimeException) {
        throw DocxException("El archivo de Word está dañado", error)
    }

    private const val Damaged = "El archivo de Word está dañado"
    private const val PageSizeMax = 31680
    private const val MaxChars = 20_000_000

    // Índices de los pares (posición, tamaño) de la tabla de la cabecera de Word 97.
    private const val FcStshf = 1
    private const val FcSed = 6
    private const val FcFfn = 15
    private const val FcChpx = 12
    private const val FcPapx = 13
    private const val FcClx = 33

    private class Sprm(val opcode: Int, val operand: ByteArray) {
        fun u8(): Int = operand[0].toInt() and 0xFF
        fun u16(): Int = (operand[0].toInt() and 0xFF) or ((operand[1].toInt() and 0xFF) shl 8)
        fun i16(): Int = u16().toShort().toInt()
        fun i32(): Int = u16() or (((operand[2].toInt() and 0xFF) or ((operand[3].toInt() and 0xFF) shl 8)) shl 16)
    }

    private class ParaInfo(
        val styleIndex: Int,
        val properties: ParagraphProperties,
        val inTable: Boolean,
        val rowEnd: Boolean,
        val inList: Boolean,
        /** Bordes entre celdas, en twips, de la definición de la fila; null si no la trae. */
        val cellEdges: List<Int>?,
    )

    private class FcRun(val start: Int, val end: Int, val data: ByteArray, val styleIndex: Int = 0)

    private class Piece(val cpStart: Int, val cpEnd: Int, val fc: Int, val unicode: Boolean)

    private class Open(val text: StringBuilder, val format: CharFormat, val link: String?)

    private class FieldState {
        val instruction = StringBuilder()
        var result = false
        var link: String? = null
    }

    private class Parser(private val file: ByteArray) {
        private lateinit var word: ByteArray
        private lateinit var table: ByteArray
        private val losses = LinkedHashSet<String>()
        private var pictures = 0
        private var lists = 0

        fun run(): DocxImport {
            val ole = OleFile.open(file)
            word = ole.stream("WordDocument") ?: throw DocxException("Este archivo no es un documento de Word")
            if (word.size < 0x200 || u16(word, 0) != 0xA5EC) throw DocxException("Este archivo no es un documento de Word")
            val version = u16(word, 2)
            val flags = u16(word, 0x0A)
            if (flags and 0x0100 != 0) {
                throw DocxException("El documento tiene contraseña: quítasela en Word y vuelve a abrirlo")
            }
            if (version < 0x00C1) {
                throw DocxException("Es un documento de Word anterior a 1997: ábrelo en Word y guárdalo de nuevo")
            }
            table = ole.stream(if (flags and 0x0200 != 0) "1Table" else "0Table") ?: throw DocxException(Damaged)

            val csw = u16(word, 32)
            val wordsEnd = 34 + csw * 2
            val cslw = u16(word, wordsEnd)
            val longs = wordsEnd + 2
            fun long(index: Int): Int = if (index < cslw) i32(word, longs + index * 4) else 0
            val textLength = long(3)
            val otherStories = long(4).toLong() + long(5) + long(7) + long(8) + long(9) + long(10)
            if (textLength < 0 || textLength > MaxChars) throw DocxException(Damaged)
            val pairsAt = longs + cslw * 4
            val pairCount = u16(word, pairsAt)
            fun pair(index: Int): Pair<Int, Int>? =
                if (index < pairCount) i32(word, pairsAt + 2 + index * 8) to i32(word, pairsAt + 6 + index * 8) else null

            val pieces = readPieces(pair(FcClx) ?: throw DocxException(Damaged), textLength)
            val chars = CharArray(textLength)
            for (piece in pieces) decode(piece, chars)

            val charFormats = ArrayList<CharFormat>().apply { add(CharFormat()) }
            val fonts = pair(FcFfn)?.let { readFonts(it) } ?: emptyMap()
            val chars2 = IntArray(textLength)
            val formatKeys = HashMap<String, Int>()
            pair(FcChpx)?.let { (fc, length) ->
                for (run in readFkps(fc, length, papx = false)) {
                    val key = String(run.data, Charsets.ISO_8859_1)
                    val index = formatKeys.getOrPut(key) {
                        charFormats.add(charFormat(parseSprms(run.data, 0, run.data.size), fonts))
                        charFormats.lastIndex
                    }
                    paint(pieces, run, index, chars2)
                }
            }

            val styles = pair(FcStshf)?.let { readStyleKinds(it) } ?: emptyMap()
            val paraInfos = ArrayList<ParaInfo>().apply { add(ParaInfo(0, ParagraphProperties(), false, false, false, null)) }
            val paras = IntArray(textLength)
            val paraKeys = HashMap<String, Int>()
            pair(FcPapx)?.let { (fc, length) ->
                for (run in readFkps(fc, length, papx = true)) {
                    val key = run.styleIndex.toString() + ":" + String(run.data, Charsets.ISO_8859_1)
                    val index = paraKeys.getOrPut(key) {
                        paraInfos.add(paraInfo(run.styleIndex, parseSprms(run.data, 0, run.data.size)))
                        paraInfos.lastIndex
                    }
                    paint(pieces, run, index, paras)
                }
            }

            val sections = pair(FcSed)?.let { readSections(it, textLength) } ?: listOf(Int.MAX_VALUE to PageSetup())
            val blocks = Builder(chars, chars2, charFormats, paras, paraInfos, styles, sections).build()
            if (pictures > 0) losses.add("Imágenes, formas y objetos: no se importan ($pictures)")
            if (lists > 0) losses.add("Listas con viñetas o números: se conserva el texto sin las viñetas ni los números ($lists)")
            if (otherStories > 0) losses.add("Encabezados, pies, notas al pie, notas finales y comentarios: no se importan")
            val styleSheet = StyleSheet.builtIn().let { base ->
                base.copy(styles = base.styles + (4..9).associate { n -> "Heading$n" to heading(n) }.filterKeys { it !in base.styles })
            }
            return DocxImport(Document(blocks, styleSheet), emptyMap(), losses.toList())
        }

        private fun heading(level: Int) = Style(
            id = "Heading$level",
            name = "Título $level",
            basedOn = StyleSheet.NORMAL,
            nextStyleId = StyleSheet.NORMAL,
            charFormat = CharFormat(bold = true, fontSizeHalfPoints = 24, color = 0xFF2F4F9E.toInt()),
            paragraphProperties = ParagraphProperties(spaceBefore = 240, spaceAfter = 80, outlineLevel = level - 1),
        )

        // ───────────────────────────── Texto y trozos ─────────────────────────────

        private fun readPieces(clx: Pair<Int, Int>, textLength: Int): List<Piece> {
            var at = clx.first
            val end = clx.first + clx.second
            if (at < 0 || end > table.size) throw DocxException(Damaged)
            while (at < end) {
                when (table[at].toInt() and 0xFF) {
                    1 -> at += 3 + u16(table, at + 1)
                    2 -> {
                        val length = i32(table, at + 1)
                        val plc = at + 5
                        val count = (length - 4) / 12
                        if (count < 0 || plc + length > table.size) throw DocxException(Damaged)
                        val result = ArrayList<Piece>()
                        for (i in 0 until count) {
                            val start = i32(table, plc + i * 4)
                            val stop = minOf(i32(table, plc + (i + 1) * 4), textLength)
                            if (start < 0 || start >= textLength || stop <= start) continue
                            val raw = i32(table, plc + (count + 1) * 4 + i * 8 + 2)
                            val compressed = raw and 0x40000000 != 0
                            result.add(Piece(start, stop, if (compressed) (raw and 0x3FFFFFFF) / 2 else raw, !compressed))
                        }
                        return result
                    }
                    else -> throw DocxException(Damaged)
                }
            }
            throw DocxException(Damaged)
        }

        private fun decode(piece: Piece, into: CharArray) {
            val count = piece.cpEnd - piece.cpStart
            val bytes = if (piece.unicode) count * 2 else count
            if (piece.fc < 0 || piece.fc + bytes > word.size) throw DocxException(Damaged)
            if (piece.unicode) {
                for (i in 0 until count) into[piece.cpStart + i] = u16(word, piece.fc + i * 2).toChar()
            } else {
                val text = String(word, piece.fc, count, Charset1252)
                text.toCharArray(into, piece.cpStart, 0, count)
            }
        }

        /** Pone [value] en cada posición de texto que cubre [run], pasando de posiciones del archivo a posiciones del texto. */
        private fun paint(pieces: List<Piece>, run: FcRun, value: Int, target: IntArray) {
            for (piece in pieces) {
                val width = if (piece.unicode) 2 else 1
                val pieceEnd = piece.fc + (piece.cpEnd - piece.cpStart) * width
                val from = maxOf(run.start, piece.fc)
                val to = minOf(run.end, pieceEnd)
                if (from >= to) continue
                val first = piece.cpStart + (from - piece.fc) / width
                val last = piece.cpStart + (to - piece.fc + width - 1) / width
                for (cp in first until minOf(last, piece.cpEnd)) target[cp] = value
            }
        }

        // ───────────────────────────── Páginas de formato (FKP) ─────────────────────────────

        private fun readFkps(fc: Int, length: Int, papx: Boolean): List<FcRun> {
            if (length < 4 || fc < 0 || fc + length > table.size) return emptyList()
            val count = (length - 4) / 8
            val result = ArrayList<FcRun>()
            for (i in 0 until count) {
                val page = (i32(table, fc + (count + 1) * 4 + i * 4) and 0x3FFFFF) * 512
                if (page < 0 || page + 512 > word.size) continue
                val runs = word[page + 511].toInt() and 0xFF
                for (j in 0 until runs) {
                    val start = i32(word, page + j * 4)
                    val end = i32(word, page + (j + 1) * 4)
                    if (end <= start) continue
                    if (papx) {
                        val offset = (word[page + (runs + 1) * 4 + j * 13].toInt() and 0xFF) * 2
                        if (offset == 0 || offset >= 511) continue
                        var size = word[page + offset].toInt() and 0xFF
                        var from = page + offset + 1
                        if (size == 0) {
                            size = (word[from].toInt() and 0xFF) * 2
                            from++
                        } else {
                            size = size * 2 - 1
                        }
                        if (size < 2 || from + size > page + 512) continue
                        result.add(FcRun(start, end, word.copyOfRange(from + 2, from + size), u16(word, from)))
                    } else {
                        val offset = (word[page + (runs + 1) * 4 + j].toInt() and 0xFF) * 2
                        if (offset == 0 || offset >= 511) continue
                        val size = word[page + offset].toInt() and 0xFF
                        if (page + offset + 1 + size > page + 512) continue
                        result.add(FcRun(start, end, word.copyOfRange(page + offset + 1, page + offset + 1 + size)))
                    }
                }
            }
            result.sortBy { it.start }
            return result
        }

        private fun parseSprms(buffer: ByteArray, from: Int, to: Int): List<Sprm> {
            val result = ArrayList<Sprm>()
            var at = from
            while (at + 2 <= to) {
                val opcode = u16(buffer, at)
                at += 2
                val size = when (opcode ushr 13) {
                    0, 1 -> 1
                    2, 4, 5 -> 2
                    3 -> 4
                    7 -> 3
                    else -> when (opcode) {
                        0xD608 -> if (at + 2 <= to) u16(buffer, at) - 1 + 2 else return result
                        else -> if (at < to) 1 + (buffer[at].toInt() and 0xFF) else return result
                    }
                }
                if (size < 1 || at + size > to) return result
                val operand = if (opcode == 0xD608) buffer.copyOfRange(at + 2, at + size) else if (opcode ushr 13 == 6) buffer.copyOfRange(at + 1, at + size) else buffer.copyOfRange(at, at + size)
                result.add(Sprm(opcode, operand))
                at += size
            }
            return result
        }

        // ───────────────────────────── Formato de letra ─────────────────────────────

        private fun charFormat(sprms: List<Sprm>, fonts: Map<Int, String>): CharFormat {
            var f = CharFormat()
            for (sprm in sprms) {
                if (sprm.operand.isEmpty()) continue
                when (sprm.opcode) {
                    0x0835 -> f = f.copy(bold = toggle(sprm))
                    0x0836 -> f = f.copy(italic = toggle(sprm))
                    0x0837 -> f = f.copy(strikethrough = toggle(sprm))
                    0x083B -> f = f.copy(smallCaps = toggle(sprm))
                    0x083C -> f = f.copy(allCaps = toggle(sprm))
                    0x2A3E -> f = f.copy(underline = sprm.u8() != 0)
                    0x4A43 -> f = f.copy(fontSizeHalfPoints = sprm.u16().takeIf { it in 2..3276 })
                    0x2A42 -> palette(sprm.u8())?.let { f = f.copy(color = it) }
                    0x2A0C -> palette(sprm.u8())?.let { f = f.copy(highlight = it) }
                    0x6870 -> if (sprm.operand.size >= 4 && sprm.operand[3].toInt() != -1) {
                        val r = sprm.operand[0].toInt() and 0xFF
                        val g = sprm.operand[1].toInt() and 0xFF
                        val b = sprm.operand[2].toInt() and 0xFF
                        f = f.copy(color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b)
                    }
                    0x2A48 -> f = f.copy(
                        verticalPosition = when (sprm.u8()) {
                            1 -> VerticalPosition.SUPERSCRIPT
                            2 -> VerticalPosition.SUBSCRIPT
                            else -> null
                        },
                    )
                    0x8840 -> f = f.copy(letterSpacing = sprm.i16().takeIf { it != 0 })
                    0x4A4F -> fonts[sprm.u16()]?.let { f = f.copy(fontFamily = it) }
                }
            }
            return f
        }

        /** Los interruptores de Word: 0 apaga, 1 enciende y 0x80 / 0x81 dependen del estilo (aquí no cambian nada). */
        private fun toggle(sprm: Sprm): Boolean? = when (sprm.u8()) {
            0 -> false
            1 -> true
            else -> null
        }

        private fun palette(index: Int): Int? = Palette.getOrNull(index - 1)

        private fun readFonts(location: Pair<Int, Int>): Map<Int, String> {
            val (fc, length) = location
            if (length < 4 || fc < 0 || fc + length > table.size) return emptyMap()
            val result = HashMap<Int, String>()
            try {
                val count = u16(table, fc)
                var at = fc + 4
                for (index in 0 until count) {
                    if (at >= fc + length) break
                    val size = (table[at].toInt() and 0xFF) + 1
                    // La parte fija del registro mide 39 bytes; después viene el nombre en UTF-16, terminado en cero.
                    var end = at + 40
                    val builder = StringBuilder()
                    while (end + 2 <= at + size) {
                        val c = u16(table, end)
                        if (c == 0) break
                        builder.append(c.toChar())
                        end += 2
                    }
                    if (builder.isNotEmpty()) result[index] = builder.toString()
                    at += size
                }
            } catch (_: RuntimeException) {
                return emptyMap()
            }
            return result
        }

        // ───────────────────────────── Párrafos ─────────────────────────────

        private fun paraInfo(styleIndex: Int, sprms: List<Sprm>): ParaInfo {
            var p = ParagraphProperties()
            var inTable = false
            var rowEnd = false
            var inList = false
            var edges: List<Int>? = null
            for (sprm in sprms) {
                if (sprm.operand.isEmpty()) continue
                when (sprm.opcode) {
                    0x2461, 0x2403 -> p = p.copy(
                        alignment = when (sprm.u8()) {
                            0 -> Alignment.START
                            1 -> Alignment.CENTER
                            2 -> Alignment.END
                            else -> Alignment.JUSTIFY
                        },
                    )
                    0x845E, 0x840F -> p = p.copy(indentStart = sprm.i16().coerceIn(0, MaxIndent))
                    0x845D, 0x840E -> p = p.copy(indentEnd = sprm.i16().coerceIn(0, MaxIndent))
                    0x8460, 0x8411 -> p = p.copy(firstLineIndent = sprm.i16().coerceIn(-MaxIndent, MaxIndent))
                    0xA413 -> p = p.copy(spaceBefore = sprm.u16().coerceAtMost(MaxSpace))
                    0xA414 -> p = p.copy(spaceAfter = sprm.u16().coerceAtMost(MaxSpace))
                    0x6412 -> if (sprm.operand.size >= 4 && (sprm.operand[2].toInt() and 0xFF) == 1) {
                        p = p.copy(lineSpacing = sprm.u16().coerceIn(1, 1440))
                    }
                    0x2405 -> p = p.copy(keepWithNext = sprm.u8() == 1)
                    0x2406 -> p = p.copy(keepLinesTogether = sprm.u8() == 1)
                    0x2407 -> p = p.copy(pageBreakBefore = sprm.u8() == 1)
                    0x2416 -> inTable = sprm.u8() == 1
                    0x2417 -> rowEnd = sprm.u8() == 1
                    0x460B -> inList = sprm.u16() != 0
                    0xD608 -> edges = tableEdges(sprm.operand)
                }
            }
            return ParaInfo(styleIndex, p, inTable, rowEnd, inList, edges)
        }

        /** Los bordes de columna de la definición de una fila: número de celdas y sus posiciones en twips. */
        private fun tableEdges(operand: ByteArray): List<Int>? {
            if (operand.isEmpty()) return null
            val cells = operand[0].toInt() and 0xFF
            if (cells < 1 || 1 + (cells + 1) * 2 > operand.size) return null
            return List(cells + 1) { ((operand[1 + it * 2].toInt() and 0xFF) or (operand[2 + it * 2].toInt() shl 8)).toShort().toInt() }
        }

        // ───────────────────────────── Estilos y secciones ─────────────────────────────

        /** Qué estilo de Word es cada número de estilo: «Título 1» a «Título 9», «Título» o «Subtítulo». */
        private fun readStyleKinds(location: Pair<Int, Int>): Map<Int, String> {
            val (fc, length) = location
            if (length < 6 || fc < 0 || fc + length > table.size) return emptyMap()
            val result = HashMap<Int, String>()
            try {
                val headerSize = u16(table, fc)
                val count = u16(table, fc + 2)
                val baseSize = u16(table, fc + 4)
                var at = fc + 2 + headerSize
                for (index in 0 until count) {
                    if (at + 2 > fc + length) break
                    val size = u16(table, at)
                    at += 2
                    if (size >= baseSize + 2 && baseSize >= 2) {
                        val sti = u16(table, at) and 0x0FFF
                        val id = when (sti) {
                            in 1..9 -> "Heading$sti"
                            TitleSti -> "Title"
                            SubtitleSti -> "Subtitle"
                            else -> null
                        } ?: nameStyle(at + baseSize, at + size)
                        if (id != null) result[index] = id
                    }
                    at += size + (size and 1)
                }
            } catch (_: RuntimeException) {
                return emptyMap()
            }
            return result
        }

        private fun nameStyle(from: Int, to: Int): String? {
            if (from + 2 > to) return null
            val chars = u16(table, from)
            if (chars <= 0 || from + 2 + chars * 2 > to) return null
            val name = String(table, from + 2, chars * 2, Charsets.UTF_16LE).lowercase()
            return when (name) {
                "title", "título" -> "Title"
                "subtitle", "subtítulo" -> "Subtitle"
                else -> null
            }
        }

        private fun readSections(location: Pair<Int, Int>, textLength: Int): List<Pair<Int, PageSetup>> {
            val (fc, length) = location
            if (length < 4 || fc < 0 || fc + length > table.size) return listOf(Int.MAX_VALUE to PageSetup())
            val count = (length - 4) / 16
            val result = ArrayList<Pair<Int, PageSetup>>()
            for (i in 0 until count) {
                val end = if (i == count - 1) Int.MAX_VALUE else i32(table, fc + (i + 1) * 4)
                val sepx = i32(table, fc + (count + 1) * 4 + i * 12 + 2)
                val setup = if (sepx < 0 || sepx + 2 > word.size) {
                    PageSetup()
                } else {
                    val size = u16(word, sepx)
                    if (sepx + 2 + size > word.size) PageSetup() else pageSetup(parseSprms(word, sepx + 2, sepx + 2 + size))
                }
                if (end > textLength && i < count - 1) continue
                result.add(end to setup)
            }
            return result.ifEmpty { listOf(Int.MAX_VALUE to PageSetup()) }
        }

        private fun pageSetup(sprms: List<Sprm>): PageSetup {
            var width = 12240
            var height = 15840
            var landscape = false
            var top = 1440
            var bottom = 1440
            var left = 1800
            var right = 1800
            var columns = 1
            for (sprm in sprms) {
                if (sprm.operand.isEmpty()) continue
                when (sprm.opcode) {
                    0xB01F -> width = sprm.u16()
                    0xB020 -> height = sprm.u16()
                    0x301D -> landscape = sprm.u8() == 2
                    0xB021 -> left = sprm.u16()
                    0xB022 -> right = sprm.u16()
                    0x9023 -> top = kotlin.math.abs(sprm.i16())
                    0x9024 -> bottom = kotlin.math.abs(sprm.i16())
                    0x500B -> columns = sprm.u16() + 1
                }
            }
            return try {
                if (width !in 1000..PageSizeMax || height !in 1000..PageSizeMax) throw IllegalArgumentException()
                val short = minOf(width, height)
                val long = maxOf(width, height)
                PageSetup(
                    PageSize(short, long),
                    if (landscape || width > height) Orientation.LANDSCAPE else Orientation.PORTRAIT,
                    Margins(top, bottom, left, right),
                    columns = columns.coerceIn(1, PageSetup.MaxColumns),
                )
            } catch (_: IllegalArgumentException) {
                PageSetup()
            }
        }

        // ───────────────────────────── Armado del documento ─────────────────────────────

        private inner class Builder(
            private val chars: CharArray,
            private val charIndex: IntArray,
            private val charFormats: List<CharFormat>,
            private val paraIndex: IntArray,
            private val paraInfos: List<ParaInfo>,
            private val styles: Map<Int, String>,
            private val sections: List<Pair<Int, PageSetup>>,
        ) {
            private val done = Array(sections.size) { ArrayList<Block>() }
            private var section = 0

            private val runs = ArrayList<Run>()
            private var open: Open? = null
            private val fields = ArrayList<FieldState>()

            private val cellBlocks = ArrayList<Block>()
            private val rowCells = ArrayList<List<Block>>()
            private val rows = ArrayList<List<List<Block>>>()
            private var rowEdges = ArrayList<List<Int>?>()
            private var skipBlank = false

            fun build(): List<Section> {
                var cp = 0
                while (cp < chars.size) {
                    while (section < sections.lastIndex && cp >= sections[section].first) {
                        flushTable()
                        section++
                    }
                    val c = chars[cp]
                    when {
                        c == '\u0013' -> fields.add(FieldState())
                        c == '\u0014' -> fields.lastOrNull()?.let {
                            it.result = true
                            it.link = Regex("""HYPERLINK\s+"([^"]+)"""", RegexOption.IGNORE_CASE)
                                .find(it.instruction)?.groupValues?.get(1)?.let(Hyperlinks::normalize)
                        }
                        c == '\u0015' -> if (fields.isNotEmpty()) fields.removeAt(fields.lastIndex)
                        fields.lastOrNull()?.result == false -> fields.last().instruction.append(c)
                        c == '\r' -> endParagraph(cp, cell = false)
                        c == '\u0007' -> endCell(cp)
                        c == '\u000C' -> pageBreak(cp)
                        else -> add(c, cp)
                    }
                    cp++
                }
                if (open != null || runs.isNotEmpty()) endParagraph(chars.size - 1, cell = false)
                flushTable()
                return sections.mapIndexed { n, (_, setup) ->
                    Section(done[n].ifEmpty { arrayListOf(Paragraph()) }, setup)
                }
            }

            private fun add(c: Char, cp: Int) {
                val text = when {
                    c == '\t' -> "\t"
                    c == '\u000B' -> " "
                    c == '\u001E' -> "-"
                    c == '\u0001' -> { pictures++; null }
                    c < ' ' || c == '\u001F' -> null
                    else -> c.toString()
                } ?: return
                val format = charFormats[charIndex[cp]]
                val link = fields.lastOrNull { it.link != null }?.link
                val current = open
                if (current != null && current.format == format && current.link == link) {
                    current.text.append(text)
                } else {
                    closeRun()
                    open = Open(StringBuilder(text), format, link)
                }
            }

            private fun closeRun() {
                val current = open ?: return
                runs.add(
                    Run(
                        current.text.toString(),
                        current.format,
                        annotations = if (current.link != null) RunAnnotations(link = current.link) else RunAnnotations.NONE,
                    ),
                )
                open = null
            }

            private fun paragraph(cp: Int): Paragraph {
                closeRun()
                val info = paraInfos[paraIndex[cp]]
                if (info.inList) lists++
                val result = Paragraph(
                    runs = runs.toList(),
                    styleId = styles[info.styleIndex] ?: StyleSheet.NORMAL,
                    properties = info.properties,
                )
                runs.clear()
                return result
            }

            private fun endParagraph(cp: Int, cell: Boolean) {
                val info = paraInfos[paraIndex[cp]]
                if (skipBlank && runs.isEmpty() && open == null && !info.inTable) {
                    skipBlank = false
                    return
                }
                skipBlank = false
                val result = paragraph(cp)
                if (info.inTable || cell) {
                    cellBlocks.add(result)
                } else {
                    flushTable()
                    done[section].add(result)
                }
            }

            private fun endCell(cp: Int) {
                val info = paraInfos[paraIndex[cp]]
                if (!info.inTable && !info.rowEnd) return
                if (info.rowEnd && runs.isEmpty() && open == null) {
                    // Marca de fin de fila: junta las celdas reunidas en una fila.
                    if (rowCells.isNotEmpty()) {
                        rows.add(rowCells.toList())
                        rowEdges.add(info.cellEdges)
                        rowCells.clear()
                    }
                    cellBlocks.clear()
                    return
                }
                cellBlocks.add(paragraph(cp))
                rowCells.add(cellBlocks.toList())
                cellBlocks.clear()
            }

            private fun flushTable() {
                if (rows.isEmpty()) {
                    rowCells.clear()
                    cellBlocks.clear()
                    return
                }
                val columns = rows.maxOf { it.size }
                val widest = rows.indices.firstOrNull { rows[it].size == columns }
                val edges = widest?.let { rowEdges[it] }
                val widths = if (edges != null && edges.size == columns + 1) {
                    List(columns) { (edges[it + 1] - edges[it]).coerceAtLeast(MinColumn) }
                } else {
                    List(columns) { DefaultTableWidth / columns }
                }
                val tableRows = rows.map { cells ->
                    TableRow(
                        cells.mapIndexed { n, blocks ->
                            val span = if (n == cells.lastIndex) columns - cells.size + 1 else 1
                            TableCell(blocks.ifEmpty { listOf(Paragraph()) }, gridSpan = span)
                        },
                    )
                }
                done[section].add(Table(widths, tableRows))
                rows.clear()
                rowEdges = ArrayList()
            }

            private fun pageBreak(cp: Int) {
                val boundary = sections.getOrNull(section)?.first
                if (boundary != null && boundary != Int.MAX_VALUE && cp + 1 >= boundary) {
                    // El salto es el final de la sección: la sección siguiente ya empieza en hoja nueva.
                    endParagraph(cp, cell = false)
                    return
                }
                if (open != null || runs.isNotEmpty()) endParagraph(cp, cell = false)
                flushTable()
                done[section].add(PageBreak)
                skipBlank = true
            }
        }
    }

    private val Charset1252 = charset("windows-1252")
    private const val TitleSti = 62
    private const val SubtitleSti = 74
    private const val MaxIndent = 31680
    private const val MaxSpace = 31680
    private const val MinColumn = 200
    private const val DefaultTableWidth = 9000

    /** Los 16 colores de la paleta antigua de Word (ARGB). */
    private val Palette = listOf(
        0xFF000000, 0xFF0000FF, 0xFF00FFFF, 0xFF00FF00, 0xFFFF00FF, 0xFFFF0000, 0xFFFFFF00, 0xFFFFFFFF,
        0xFF000080, 0xFF008080, 0xFF008000, 0xFF800080, 0xFF800000, 0xFF808000, 0xFF808080, 0xFFC0C0C0,
    ).map { it.toInt() }

    private fun u16(b: ByteArray, at: Int): Int {
        if (at < 0 || at + 2 > b.size) throw DocxException(Damaged)
        return (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)
    }

    private fun i32(b: ByteArray, at: Int): Int {
        if (at < 0 || at + 4 > b.size) throw DocxException(Damaged)
        return (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or
            ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)
    }
}
