package com.amaranto.core.model.io

import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.VerticalPosition
import java.nio.charset.Charset

/**
 * Escribe y lee texto enriquecido (.rtf) con código propio. Lleva párrafos, títulos, alineación,
 * negrita, cursiva, subrayado, tachado, superíndice y subíndice, fuente, tamaño, color, resaltado,
 * enlaces, listas (como texto con sangría francesa), tablas y saltos de página. Las imágenes,
 * notas y campos no viajan. El lector ignora lo que no conoce y nunca falla por un archivo roto.
 */
object Rtf {
    const val MimeType = "application/rtf"

    private val HeadingSizes = mapOf(1 to 32, 2 to 28, 3 to 26, 4 to 24, 5 to 24, 6 to 24)
    private const val TitleSize = 56
    private const val TwipsPerPixel = 15
    private const val MaxPageImage = 9000
    private const val MaxImageBytes = 20 * 1024 * 1024

    // ───────────────────────────── Escritura ─────────────────────────────

    fun export(document: Document, title: String, media: Map<String, ByteArray> = emptyMap()): String {
        val colors = ArrayList<Int>()
        val fonts = ArrayList<String>()
        fun colorIndex(color: Int) = (color and 0xFFFFFF).let { c -> colors.indexOf(c).let { if (it >= 0) it else colors.add(c).let { colors.size - 1 } } } + 1
        fun fontIndex(name: String) = fonts.indexOf(name).let { if (it >= 0) it else fonts.add(name).let { fonts.size - 1 } } + 1

        val body = StringBuilder()
        val labels = ListLabels.compute(document)
        for (index in 0 until document.blockCount) {
            when (val block = document.block(index)) {
                is Paragraph -> {
                    paragraph(body, block, labels[DocPosition(index, 0)], ::colorIndex, ::fontIndex, inTable = false)
                    body.append("\\par\n")
                }
                is Table -> table(body, block, media, ::colorIndex, ::fontIndex)
                is Image -> pict(block, media)?.let { body.append("\\pard").append(it).append("\\par\n") }
                is PageBreak -> body.append("\\pard\\page\n")
                else -> Unit
            }
        }

        val out = StringBuilder("{\\rtf1\\ansi\\ansicpg1252\\deff0\\uc1\n")
        out.append("{\\fonttbl{\\f0\\fnil\\fcharset0 Calibri;}")
        fonts.forEachIndexed { i, name -> out.append("{\\f${i + 1}\\fnil\\fcharset0 ").append(escape(name)).append(";}") }
        out.append("}\n{\\colortbl;")
        colors.forEach { out.append("\\red${(it shr 16) and 255}\\green${(it shr 8) and 255}\\blue${it and 255};") }
        out.append("}\n{\\info{\\title ").append(escape(title)).append("}}\n")
        out.append(body).append("}\n")
        return out.toString()
    }

    private fun paragraph(
        out: StringBuilder,
        paragraph: Paragraph,
        label: String?,
        colorIndex: (Int) -> Int,
        fontIndex: (String) -> Int,
        inTable: Boolean,
    ) {
        out.append("\\pard\\plain")
        if (inTable) out.append("\\intbl")
        when (paragraph.properties.alignment) {
            Alignment.CENTER -> out.append("\\qc")
            Alignment.END -> out.append("\\qr")
            Alignment.JUSTIFY -> out.append("\\qj")
            else -> Unit
        }
        val heading = when (paragraph.styleId) {
            "Title" -> 0
            "Heading1" -> 1
            "Heading2" -> 2
            "Heading3" -> 3
            "Heading4" -> 4
            "Heading5" -> 5
            "Heading6" -> 6
            else -> -1
        }
        if (heading >= 1) out.append("\\outlinelevel${heading - 1}")
        val ref = paragraph.properties.numbering?.takeIf { it.numId != 0 }
        if (ref != null && label != null) {
            out.append("\\li${720 * (ref.level + 1)}\\fi-360 ")
            out.append("{\\pntext ").append(escape(label)).append("\\tab}")
        } else {
            out.append(' ')
        }
        val base = when {
            heading == 0 -> "\\b\\fs$TitleSize"
            heading >= 1 -> "\\b\\fs${HeadingSizes.getValue(heading)}"
            else -> ""
        }
        for (run in paragraph.runs) {
            if (run.text.isEmpty()) continue
            val link = run.annotations.link?.takeIf { Hyperlinks.internalTarget(it) == null }
            if (link != null) out.append("{\\field{\\*\\fldinst HYPERLINK \"").append(escape(link)).append("\"}{\\fldrslt ")
            out.append('{')
            val opened = out.length
            out.append(base)
            val f = run.format
            if (f.bold == true && heading < 0) out.append("\\b")
            if (f.italic == true) out.append("\\i")
            if (f.underline == true) out.append(if (f.doubleUnderline == true) "\\uldb" else "\\ul")
            if (f.strikethrough == true) out.append("\\strike")
            if (f.allCaps == true) out.append("\\caps")
            when (f.verticalPosition) {
                VerticalPosition.SUPERSCRIPT -> out.append("\\super")
                VerticalPosition.SUBSCRIPT -> out.append("\\sub")
                else -> Unit
            }
            f.fontFamily?.let { out.append("\\f").append(fontIndex(it)) }
            f.fontSizeHalfPoints?.let { out.append("\\fs").append(it) }
            f.color?.let { out.append("\\cf").append(colorIndex(it)) }
            f.highlight?.let { out.append("\\highlight").append(colorIndex(it)) }
            if (out.length > opened) out.append(' ')
            out.append(escape(run.text)).append('}')
            if (link != null) out.append("}}")
        }
    }

    private fun table(out: StringBuilder, table: Table, media: Map<String, ByteArray>, colorIndex: (Int) -> Int, fontIndex: (String) -> Int) {
        for (row in table.rows) {
            out.append("\\trowd\\trgaph108")
            var edge = 0
            var column = 0
            for (cell in row.cells) {
                val vertical = when (cell.verticalMerge) {
                    VerticalMerge.RESTART -> "\\clvmgf"
                    VerticalMerge.CONTINUE -> "\\clvmrg"
                    VerticalMerge.NONE -> ""
                }
                for (k in 0 until cell.gridSpan) {
                    edge += table.columnWidths[column++]
                    if (cell.gridSpan > 1) out.append(if (k == 0) "\\clmgf" else "\\clmrg")
                    out.append(vertical)
                    out.append("\\clbrdrt\\brdrs\\brdrw10\\clbrdrl\\brdrs\\brdrw10\\clbrdrb\\brdrs\\brdrw10\\clbrdrr\\brdrs\\brdrw10")
                    out.append("\\cellx").append(edge)
                }
            }
            out.append('\n')
            for (cell in row.cells) {
                val blocks = cell.blocks.filter { it is Paragraph || it is Image }.ifEmpty { listOf(Paragraph()) }
                blocks.forEachIndexed { i, block ->
                    when (block) {
                        is Paragraph -> paragraph(out, block, null, colorIndex, fontIndex, inTable = true)
                        is Image -> {
                            out.append("\\pard\\intbl")
                            pict(block, media)?.let { out.append(it) }
                        }
                        else -> Unit
                    }
                    if (i < blocks.lastIndex) out.append("\\par")
                }
                out.append("\\cell\n")
                // Las celdas combinadas hacia la derecha llevan una marca de fin por cada columna que ocupan.
                repeat(cell.gridSpan - 1) { out.append("\\pard\\intbl\\cell\n") }
            }
            out.append("\\row\n")
        }
    }

    /** La imagen como grupo `\pict` con sus bytes en hexadecimal; null si no son PNG o JPEG (RTF no lleva GIF). */
    private fun pict(image: Image, media: Map<String, ByteArray>): String? {
        val bytes = media[image.mediaId] ?: return null
        val info = ImageInfo.of(bytes) ?: return null
        val blip = when (info.mime) {
            "image/png" -> "\\pngblip"
            "image/jpeg" -> "\\jpegblip"
            else -> return null
        }
        val out = StringBuilder("{\\pict").append(blip)
        out.append("\\picw${info.width}\\pich${info.height}\\picwgoal${image.width}\\pichgoal${image.height}\n")
        val digits = "0123456789abcdef"
        bytes.forEachIndexed { i, byte ->
            val v = byte.toInt() and 0xFF
            out.append(digits[v shr 4]).append(digits[v and 15])
            if (i % 40 == 39) out.append('\n')
        }
        return out.append("}").toString()
    }

    /** Escapa lo que RTF reserva y escribe lo que no es ASCII como `\uN?` (el `?` es la letra de repuesto). */
    private fun escape(text: String): String = buildString {
        for (c in text) {
            when {
                c == '\\' || c == '{' || c == '}' -> append('\\').append(c)
                c == '\n' -> append("\\line ")
                c == '\t' -> append("\\tab ")
                c.code in 32..126 -> append(c)
                c.code < 32 -> Unit
                else -> append("\\u").append(c.code.toShort().toInt()).append('?')
            }
        }
    }

    // ───────────────────────────── Lectura ─────────────────────────────

    /** Lee [rtf] como documento. */
    fun import(rtf: String): Document = RtfReader(rtf).read().document

    /** Lo que se lee de un archivo: el documento y los bytes de sus imágenes por `mediaId`. */
    class Imported(val document: Document, val media: Map<String, ByteArray>)

    /** Como [import], pero también devuelve las imágenes (PNG y JPEG) del archivo. */
    fun read(rtf: String): Imported = RtfReader(rtf).read()

    /** Título del documento (`\title`), si lo tiene. */
    fun titleOf(rtf: String): String? {
        val start = rtf.indexOf("{\\title")
        if (start < 0) return null
        val end = rtf.indexOf('}', start)
        if (end < 0) return null
        val raw = rtf.substring(start + "{\\title".length, end)
        return RtfReader(rtf).decodePlain(raw).trim().takeIf { it.isNotEmpty() }
    }

    /** Indica si [bytes] empieza como un archivo RTF. */
    fun looksLikeRtf(bytes: ByteArray): Boolean {
        val head = String(bytes, 0, minOf(bytes.size, 8), Charsets.ISO_8859_1)
        return head.startsWith("{\\rtf")
    }

    private class State(
        var format: CharFormat = CharFormat(),
        var link: String? = null,
        var skip: Boolean = false,
        var destination: String? = null,
        var unicodeSkip: Int = 1,
    ) {
        fun copy() = State(format, link, skip, destination, unicodeSkip)
    }

    private class Pending(
        var alignment: Alignment? = null,
        var leftIndent: Int = 0,
        var heading: Int = 0,
        var inTable: Boolean = false,
    )

    private class RtfReader(private val source: String) {
        private val blocks = ArrayList<Block>()
        private var numbering = Numbering()
        private var charset: Charset = Charset.forName("windows-1252")
        private val fonts = HashMap<Int, String>()
        private val colors = ArrayList<Int?>()
        private var defaultFont = 0
        private var fontIndex = -1
        private var colorParts = intArrayOf(-1, -1, -1)

        private var runs = ArrayList<Run>()
        private var paragraph = Pending()
        private var listLabel: StringBuilder? = null
        private var fieldText = StringBuilder()
        private var currentList: Pair<Int, ListKind>? = null

        private var tableCells = ArrayList<TableCell>()
        private var cellParagraphs = ArrayList<Block>()
        private val media = LinkedHashMap<String, ByteArray>()
        private var cellFlags = ArrayList<Int>()
        private var pendingFlags = 0
        private var pictType: String? = null
        private var pictHex = StringBuilder()
        private var pictWidth = 0
        private var pictHeight = 0
        private var lastWasImage = false
        private var tableRows = ArrayList<TableRow>()
        private var rowEdges = ArrayList<Int>()
        private var tableEdges: List<Int> = emptyList()
        private var unicodePending = 0
        private val states = ArrayList<State>()
        private var state = State()

        fun decodePlain(raw: String): String {
            val out = StringBuilder()
            var i = 0
            var skip = 0
            while (i < raw.length) {
                val c = raw[i]
                if (c == '\\' && i + 1 < raw.length) {
                    val n = raw[i + 1]
                    when {
                        n == 'u' && raw.getOrNull(i + 2)?.let { it == '-' || it.isDigit() } == true -> {
                            var j = i + 2
                            while (j < raw.length && (raw[j] == '-' || raw[j].isDigit())) j++
                            out.append(raw.substring(i + 2, j).toIntOrNull()?.toChar() ?: '?')
                            if (raw.getOrNull(j) != null) j++ // letra de repuesto
                            i = j
                            continue
                        }
                        n == '\'' && i + 3 < raw.length + 0 && raw.length >= i + 4 -> {
                            out.append(raw.substring(i + 2, i + 4).toIntOrNull(16)?.let { String(byteArrayOf(it.toByte()), charset) } ?: "")
                            i += 4
                            continue
                        }
                        else -> {
                            i += 2
                            continue
                        }
                    }
                }
                if (skip == 0) out.append(c)
                i++
            }
            return out.toString()
        }

        fun read(): Imported {
            // Un archivo que no empieza como RTF se lee como texto suelto.
            if (!source.trimStart().startsWith("{\\rtf")) {
                val lines = source.replace("\r\n", "\n").split('\n')
                for (line in lines) blocks.add(Paragraph(if (line.isEmpty()) emptyList() else listOf(Run(line))))
                return Imported(Document(sections = listOf(Section(blocks))), media)
            }
            var i = 0
            val n = source.length
            while (i < n) {
                when (val c = source[i]) {
                    '{' -> {
                        states.add(state)
                        state = state.copy()
                        i++
                    }
                    '}' -> {
                        endGroup()
                        i++
                    }
                    '\\' -> i = control(i)
                    '\r', '\n' -> i++
                    else -> {
                        text(c.toString())
                        i++
                    }
                }
            }
            closeParagraph(force = false)
            closeTable()
            if (blocks.isEmpty()) blocks.add(Paragraph())
            return Imported(Document(sections = listOf(Section(finish(blocks))), numbering = numbering), media)
        }

        private fun endGroup() {
            if (state.destination == "pntext" || state.destination == "listtext") {
                // El texto de la etiqueta ya está en listLabel.
            }
            if (state.destination == "fonttbl-entry") fontIndex = -1
            if (state.destination == "pict") finishPicture()
            if (states.isNotEmpty()) state = states.removeAt(states.lastIndex)
        }

        /** Lee una palabra o símbolo de control en [at] y devuelve la posición siguiente. */
        private fun control(at: Int): Int {
            var i = at + 1
            if (i >= source.length) return i
            val c = source[i]
            if (!c.isLetter()) {
                when (c) {
                    '\'' -> {
                        val hex = source.substring(i + 1, minOf(i + 3, source.length))
                        hex.toIntOrNull(16)?.let { byte ->
                            if (unicodePending > 0) unicodePending-- else text(String(byteArrayOf(byte.toByte()), charset))
                        }
                        return minOf(i + 3, source.length)
                    }
                    '*' -> {
                        // Destino opcional: se ignora salvo los que se conocen.
                        val next = source.indexOf('\\', i + 1)
                        val word = if (next >= 0) Regex("[a-zA-Z]+").find(source, next + 1)?.takeIf { it.range.first == next + 1 }?.value else null
                        when (word) {
                            "fldinst" -> state.destination = "fldinst"
                            "shppict" -> Unit // Word guarda ahí la imagen buena; la copia de «nonshppict» se ignora.
                            else -> state.skip = true
                        }
                        return i + 1
                    }
                    '\\', '{', '}' -> text(c.toString())
                    '~' -> text("\u00A0")
                    '_' -> text("\u2011")
                    '-' -> Unit
                    '\n', '\r' -> closeParagraph(force = true)
                }
                return i + 1
            }
            val start = i
            while (i < source.length && source[i].isLetter()) i++
            val word = source.substring(start, i)
            var sign = 1
            if (i < source.length && source[i] == '-') {
                sign = -1
                i++
            }
            val digits = i
            while (i < source.length && source[i].isDigit()) i++
            val number = if (i > digits) source.substring(digits, i).toIntOrNull()?.times(sign) else null
            if (i == digits && sign == -1) i = digits - 1
            if (i < source.length && source[i] == ' ') i++
            word(word, number)
            return i
        }

        private fun word(word: String, number: Int?) {
            // Destinos que se descartan enteros.
            if (state.destination == null) {
                when (word) {
                    "fonttbl" -> state.destination = "fonttbl"
                    "colortbl" -> {
                        state.destination = "colortbl"
                        colors.clear()
                        colorParts = intArrayOf(-1, -1, -1)
                    }
                    "title" -> state.destination = "title"
                    "pict" -> {
                        state.destination = "pict"
                        pictType = null
                        pictHex = StringBuilder()
                        pictWidth = 0
                        pictHeight = 0
                    }
                    "pntext", "listtext" -> {
                        state.destination = word
                        listLabel = StringBuilder()
                    }
                    "stylesheet", "info", "header", "headerl", "headerr", "headerf", "footer", "footerl", "footerr",
                    "footerf", "listtable", "listoverridetable", "revtbl", "rsidtbl", "generator", "themedata",
                    "colorschememapping", "latentstyles", "datastore", "xmlnstbl", "footnote", "object", "shpinst",
                    "nonshppict", "pnseclvl", "pn", "bkmkstart", "bkmkend", "fldinst" -> {
                        if (word == "fldinst") state.destination = "fldinst" else state.skip = true
                    }
                }
                if (state.destination == "info" && word == "title") state.destination = "title"
            }
            if (word == "info") return
            if (state.destination == "fonttbl") {
                when (word) {
                    "f" -> if (number != null) {
                        fontIndex = number
                        state.destination = "fonttbl-entry"
                    }
                }
                return
            }
            if (state.destination == "fonttbl-entry") return
            if (state.destination == "pict") {
                when (word) {
                    "pngblip" -> pictType = "png"
                    "jpegblip" -> pictType = "jpeg"
                    "picwgoal" -> pictWidth = number ?: 0
                    "pichgoal" -> pictHeight = number ?: 0
                }
                return
            }
            if (state.destination == "colortbl") {
                when (word) {
                    "red" -> colorParts[0] = number ?: 0
                    "green" -> colorParts[1] = number ?: 0
                    "blue" -> colorParts[2] = number ?: 0
                }
                return
            }
            if (state.skip) return
            val f = state.format
            when (word) {
                "ansicpg" -> number?.let { runCatching { charset = Charset.forName("windows-$it") } }
                "deff" -> defaultFont = number ?: 0
                "uc" -> state.unicodeSkip = (number ?: 1).coerceIn(0, 8)
                "u" -> if (number != null) {
                    text((number and 0xFFFF).toChar().toString())
                    unicodePending = state.unicodeSkip
                }
                "par" -> closeParagraph(force = true)
                "line" -> text("\n")
                "tab" -> text("\t")
                "page" -> {
                    closeParagraph(force = false)
                    closeTable()
                    blocks.add(PageBreak)
                }
                "emdash" -> text("—")
                "endash" -> text("–")
                "bullet" -> text("•")
                "lquote" -> text("‘")
                "rquote" -> text("’")
                "ldblquote" -> text("“")
                "rdblquote" -> text("”")
                "emspace" -> text("\u2003")
                "enspace" -> text("\u2002")
                "plain" -> state.format = CharFormat()
                "pard" -> paragraph = Pending(inTable = paragraph.inTable && false)
                "b" -> state.format = f.copy(bold = flag(number))
                "i" -> state.format = f.copy(italic = flag(number))
                "ul", "uld", "ulw" -> state.format = f.copy(underline = flag(number), doubleUnderline = null)
                "uldb" -> state.format = f.copy(underline = flag(number), doubleUnderline = flag(number).takeIf { it == true })
                "ulnone" -> state.format = f.copy(underline = null, doubleUnderline = null)
                "strike", "striked" -> state.format = f.copy(strikethrough = flag(number))
                "caps" -> state.format = f.copy(allCaps = flag(number))
                "super" -> state.format = f.copy(verticalPosition = VerticalPosition.SUPERSCRIPT)
                "sub" -> state.format = f.copy(verticalPosition = VerticalPosition.SUBSCRIPT)
                "nosupersub" -> state.format = f.copy(verticalPosition = null)
                "f" -> if (number != null) state.format = f.copy(fontFamily = fonts[number].takeIf { number != defaultFont })
                "fs" -> if (number != null && number in 2..800) state.format = f.copy(fontSizeHalfPoints = number)
                "cf" -> state.format = f.copy(color = number?.let { colors.getOrNull(it) })
                "highlight", "cb" -> if (word == "highlight") state.format = f.copy(highlight = number?.let { colors.getOrNull(it) })
                "qc" -> paragraph.alignment = Alignment.CENTER
                "qr" -> paragraph.alignment = Alignment.END
                "qj" -> paragraph.alignment = Alignment.JUSTIFY
                "ql" -> paragraph.alignment = null
                "li" -> paragraph.leftIndent = number ?: 0
                "outlinelevel" -> if (number != null && number in 0..5) paragraph.heading = number + 1
                "intbl" -> paragraph.inTable = true
                "trowd" -> {
                    rowEdges = ArrayList()
                    cellFlags = ArrayList()
                    pendingFlags = 0
                    tableCells = ArrayList()
                }
                "clmgf" -> pendingFlags = pendingFlags or 1
                "clmrg" -> pendingFlags = pendingFlags or 2
                "clvmgf" -> pendingFlags = pendingFlags or 4
                "clvmrg" -> pendingFlags = pendingFlags or 8
                "cellx" -> if (number != null) {
                    rowEdges.add(number)
                    cellFlags.add(pendingFlags)
                    pendingFlags = 0
                }
                "cell" -> endCell()
                "row" -> endRow()
                "fldrslt" -> state.link = linkOf(fieldText.toString())
                "field" -> fieldText = StringBuilder()
            }
        }

        private fun flag(number: Int?): Boolean? = if (number == 0) null else true

        private fun linkOf(instruction: String): String? {
            val match = Regex("""HYPERLINK\s+"([^"]+)"""", RegexOption.IGNORE_CASE).find(instruction) ?: return null
            return match.groupValues[1].takeIf {
                val lower = it.lowercase()
                lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:") || lower.startsWith("tel:")
            }
        }

        private fun text(chunk: String) {
            if (unicodePending > 0) {
                unicodePending--
                return
            }
            when (state.destination) {
                "fonttbl-entry" -> {
                    if (chunk == ";") fontIndex = -1
                    else if (fontIndex >= 0) fonts[fontIndex] = (fonts[fontIndex] ?: "") + chunk
                    return
                }
                "fonttbl" -> return
                "colortbl" -> {
                    if (chunk == ";") {
                        val parts = colorParts
                        colors.add(if (parts.all { it >= 0 }) (parts[0].coerceIn(0, 255) shl 16) or (parts[1].coerceIn(0, 255) shl 8) or parts[2].coerceIn(0, 255) else null)
                        colorParts = intArrayOf(-1, -1, -1)
                    }
                    return
                }
                "pntext", "listtext" -> {
                    listLabel?.append(chunk)
                    return
                }
                "fldinst" -> {
                    fieldText.append(chunk)
                    return
                }
                "title" -> return
                "pict" -> {
                    for (c in chunk) if (c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F') pictHex.append(c)
                    return
                }
            }
            if (state.skip) return
            if (state.destination != null) return
            lastWasImage = false
            val format = state.format
            val annotations = state.link?.let { RunAnnotations(link = it) } ?: RunAnnotations.NONE
            val last = runs.lastOrNull()
            if (last != null && last.format == format && last.annotations == annotations) {
                runs[runs.lastIndex] = last.copy(text = last.text + chunk)
            } else {
                runs.add(Run(chunk, format, annotations = annotations))
            }
        }

        private fun closeParagraph(force: Boolean) {
            val label = listLabel?.toString()?.trim()
            if (runs.isEmpty() && !force && label == null) return
            // El «\par» que cierra el párrafo de una imagen no debe dejar un párrafo vacío.
            if (runs.isEmpty() && lastWasImage && label == null) {
                lastWasImage = false
                paragraph = Pending(inTable = paragraph.inTable)
                return
            }
            val ref = label?.takeIf { it.isNotEmpty() }?.let { listRef(it, paragraph.leftIndent) }
            if (ref == null) currentList = null
            val p = Paragraph(
                runs = runs.toList(),
                styleId = if (paragraph.heading in 1..6) "Heading${paragraph.heading}" else StyleSheet.NORMAL,
                properties = ParagraphProperties(alignment = paragraph.alignment, numbering = ref),
            )
            runs = ArrayList()
            listLabel = null
            if (paragraph.inTable) {
                cellParagraphs.add(p)
            } else {
                closeTable()
                blocks.add(p)
            }
            // La propiedad de tabla vale para un solo párrafo, salvo que el archivo la repita.
            paragraph = Pending(inTable = paragraph.inTable)
        }

        private fun listRef(label: String, leftIndent: Int): NumberingRef {
            val kind = when {
                !label.first().isLetterOrDigit() -> ListKind.BULLET
                label.first().isDigit() -> ListKind.DECIMAL
                else -> ListKind.LOWER_LETTER
            }
            val current = currentList
            val level = ((leftIndent + 359) / 720 - 1).coerceIn(0, 8)
            // Los niveles interiores siguen la lista en curso aunque su etiqueta sea de otro tipo (1. → a.).
            val id = if (current != null && (level > 0 || current.second == kind)) current.first else {
                val (updated, newId) = numbering.addList(kind)
                numbering = updated
                currentList = newId to kind
                newId
            }
            return NumberingRef(id, level)
        }

        private fun endCell() {
            if (runs.isNotEmpty() || cellParagraphs.isEmpty()) closeParagraph(force = true)
            tableCells.add(TableCell(blocks = cellParagraphs.toList().ifEmpty { listOf(Paragraph()) }))
            cellParagraphs = ArrayList()
        }

        private fun endRow() {
            if (tableCells.isEmpty()) return
            if (tableRows.isEmpty()) tableEdges = rowEdges.toList()
            val merged = ArrayList<TableCell>()
            tableCells.forEachIndexed { i, cell ->
                val flags = cellFlags.getOrElse(i) { 0 }
                if (flags and 2 != 0 && merged.isNotEmpty()) {
                    // Celda absorbida por la de su izquierda.
                    merged[merged.lastIndex] = merged.last().let { it.copy(gridSpan = it.gridSpan + 1) }
                } else {
                    val vertical = when {
                        flags and 4 != 0 -> VerticalMerge.RESTART
                        flags and 8 != 0 -> VerticalMerge.CONTINUE
                        else -> VerticalMerge.NONE
                    }
                    merged.add(if (vertical == VerticalMerge.NONE) cell else cell.copy(verticalMerge = vertical))
                }
            }
            tableRows.add(TableRow(merged.toList()))
            tableCells = ArrayList()
            paragraph = Pending()
        }

        /** Termina el grupo `\pict`: si es PNG o JPEG y los bytes cuadran con su cabecera, agrega la imagen. */
        private fun finishPicture() {
            val type = pictType ?: return
            if (pictHex.length % 2 != 0 || pictHex.length > MaxImageBytes * 2) return
            val bytes = ByteArray(pictHex.length / 2) { pictHex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
            val info = ImageInfo.of(bytes) ?: return
            if (info.mime != "image/$type") return
            var width = if (pictWidth > 0) pictWidth else info.width * TwipsPerPixel
            var height = if (pictHeight > 0) pictHeight else info.height * TwipsPerPixel
            if (width > MaxPageImage) {
                height = (height.toLong() * MaxPageImage / width).toInt().coerceAtLeast(1)
                width = MaxPageImage
            }
            val id = "rtf-${media.size + 1}"
            media[id] = bytes
            val image = Image(id, width, height, align = paragraph.alignment ?: Alignment.START)
            // Lo que se había escrito antes de la imagen queda como párrafo propio.
            val keep = paragraph
            closeParagraph(force = false)
            paragraph = keep
            if (paragraph.inTable) {
                cellParagraphs.add(image)
            } else {
                closeTable()
                blocks.add(image)
            }
            lastWasImage = true
        }

        private fun closeTable() {
            if (tableRows.isEmpty()) return
            val columns = tableRows.maxOf { row -> row.cells.sumOf { it.gridSpan } }
            val widths = widthsFor(columns)
            val rows = tableRows.map { row ->
                val missing = columns - row.cells.sumOf { it.gridSpan }
                if (missing > 0) row.copy(cells = row.cells + List(missing) { TableCell() }) else row
            }
            blocks.add(Table(widths, rows))
            tableRows = ArrayList()
            tableEdges = emptyList()
        }

        private fun widthsFor(columns: Int): List<Int> {
            val edges = tableEdges
            if (edges.size == columns && edges.zipWithNext().all { it.second > it.first } && edges.first() > 0) {
                return edges.mapIndexed { i, edge -> edge - (if (i == 0) 0 else edges[i - 1]) }
            }
            return List(columns) { 9000 / columns }
        }

        /** Quita lo que el lector añadió por defecto: la fuente y el tamaño base del archivo y la negrita/tamaño de los títulos. */
        private fun finish(list: List<Block>): List<Block> {
            val first = list.asSequence().filterIsInstance<Paragraph>().flatMap { it.runs.asSequence() }.firstOrNull()
            val baseSize = first?.format?.fontSizeHalfPoints
            val baseFont = first?.format?.fontFamily
            fun clean(p: Paragraph): Paragraph {
                val headingSize = when (p.styleId) {
                    "Heading1" -> 32
                    "Heading2" -> 28
                    "Heading3" -> 26
                    else -> null
                }
                val isHeading = p.styleId.startsWith("Heading")
                val runs = p.runs.map { run ->
                    var f = run.format
                    if (f.fontSizeHalfPoints != null && (f.fontSizeHalfPoints == baseSize || f.fontSizeHalfPoints == headingSize)) f = f.copy(fontSizeHalfPoints = null)
                    if (f.fontFamily != null && f.fontFamily == baseFont) f = f.copy(fontFamily = null)
                    if (isHeading && f.bold == true) f = f.copy(bold = null)
                    if (f == run.format) run else run.copy(format = f)
                }
                return if (runs == p.runs) p else p.copy(runs = runs)
            }
            return list.map { block ->
                when (block) {
                    is Paragraph -> clean(block)
                    is Table -> Table(
                        block.columnWidths,
                        block.rows.map { row -> row.copy(cells = row.cells.map { cell -> cell.copy(blocks = cell.blocks.map { b -> if (b is Paragraph) clean(b) else b }) }) },
                    )
                    else -> block
                }
            }
        }
    }
}
