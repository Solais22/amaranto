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
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.VerticalPosition

/**
 * Escribe y lee páginas web (.html). El lector es propio y tolerante: entiende títulos, párrafos,
 * énfasis, enlaces, listas anidadas, tablas simples y saltos de página; ignora scripts, estilos
 * y todo lo que no sabe representar. Las imágenes no viajan en este formato.
 */
object Html {
    const val MimeType = "text/html"

    private const val PageBreakMark = "page-break-after:always"
    private val HeadingStyles = listOf("Heading1", "Heading2", "Heading3", "Heading4", "Heading5", "Heading6")

    // ───────────────────────────── Escritura ─────────────────────────────

    fun export(document: Document, title: String, media: Map<String, ByteArray> = emptyMap()): String {
        val out = StringBuilder()
        out.append("<!DOCTYPE html>\n<html lang=\"es\">\n<head>\n<meta charset=\"utf-8\">\n")
        out.append("<title>").append(escape(title)).append("</title>\n")
        out.append("<style>body{font-family:sans-serif;max-width:48rem;margin:2rem auto;padding:0 1rem;line-height:1.5}")
        out.append("table{border-collapse:collapse}td,th{border:1px solid #888;padding:.3rem .5rem;vertical-align:top}</style>\n")
        out.append("</head>\n<body>\n")
        val lists = ArrayList<String>()
        fun closeLists(to: Int) {
            while (lists.size > to) out.append("</li></${lists.removeAt(lists.lastIndex)}>\n")
        }
        for (block in document.blocks) {
            val numbering = (block as? Paragraph)?.properties?.numbering
            if (numbering == null || numbering.numId == 0) closeLists(0)
            when (block) {
                is Paragraph -> if (numbering != null && numbering.numId != 0) {
                    val tag = if (document.numbering.kindOf(numbering.numId).let { it == null || it == ListKind.BULLET }) "ul" else "ol"
                    val depth = numbering.level + 1
                    closeLists(depth.coerceAtMost(lists.size))
                    if (lists.size == depth && lists.last() != tag) closeLists(depth - 1)
                    else if (lists.size == depth) out.append("</li>\n")
                    while (lists.size < depth) {
                        lists.add(tag)
                        out.append('<').append(tag).append(">\n")
                    }
                    out.append("<li>").append(inline(block.runs))
                } else {
                    paragraph(out, block)
                }
                is Table -> table(out, block, media)
                is Image -> imageTag(block, media)?.let { out.append("<p>").append(it).append("</p>\n") }
                is PageBreak -> out.append("<div style=\"").append(PageBreakMark).append("\"></div>\n")
                else -> Unit
            }
        }
        closeLists(0)
        out.append("</body>\n</html>\n")
        return out.toString()
    }

    private fun paragraph(out: StringBuilder, paragraph: Paragraph) {
        val level = when (paragraph.styleId) {
            "Title", "Heading1" -> 1
            "Heading2" -> 2
            "Heading3" -> 3
            "Heading4" -> 4
            "Heading5" -> 5
            "Heading6" -> 6
            else -> 0
        }
        val tag = if (level > 0) "h$level" else "p"
        val align = when (paragraph.properties.alignment) {
            Alignment.CENTER -> "center"
            Alignment.END -> "right"
            Alignment.JUSTIFY -> "justify"
            else -> null
        }
        out.append('<').append(tag)
        if (align != null) out.append(" style=\"text-align:").append(align).append('"')
        out.append('>').append(inline(paragraph.runs)).append("</").append(tag).append(">\n")
    }

    private fun table(out: StringBuilder, table: Table, media: Map<String, ByteArray>) {
        out.append("<table>\n")
        for ((r, row) in table.rows.withIndex()) {
            out.append("<tr>")
            var column = 0
            for (cell in row.cells) {
                val start = column
                column += cell.gridSpan
                if (cell.verticalMerge == VerticalMerge.CONTINUE) continue
                var rows = 1
                if (cell.verticalMerge == VerticalMerge.RESTART) {
                    while (r + rows < table.rows.size && continuesAt(table.rows[r + rows], start)) rows++
                }
                val tag = if (row.isHeader) "th" else "td"
                out.append('<').append(tag)
                if (cell.gridSpan > 1) out.append(" colspan=\"").append(cell.gridSpan).append('"')
                if (rows > 1) out.append(" rowspan=\"").append(rows).append('"')
                out.append('>')
                out.append(
                    cell.blocks.mapNotNull {
                        when (it) {
                            is Paragraph -> inline(it.runs)
                            is Image -> imageTag(it, media)
                            else -> null
                        }
                    }.joinToString("<br>"),
                )
                out.append("</").append(tag).append(">")
            }
            out.append("</tr>\n")
        }
        out.append("</table>\n")
    }

    /** Si la fila [row] tiene, empezando en la columna [column], una celda que continúa la de arriba. */
    private fun continuesAt(row: TableRow, column: Int): Boolean {
        var at = 0
        for (cell in row.cells) {
            if (at == column) return cell.verticalMerge == VerticalMerge.CONTINUE
            at += cell.gridSpan
        }
        return false
    }

    /** La imagen como `<img>` con sus bytes dentro de la página; null si no hay bytes o no es PNG, JPEG ni GIF. */
    private fun imageTag(image: Image, media: Map<String, ByteArray>): String? {
        val bytes = media[image.mediaId] ?: return null
        val info = ImageInfo.of(bytes) ?: return null
        val data = java.util.Base64.getEncoder().encodeToString(bytes)
        return "<img src=\"data:${info.mime};base64,$data\" width=\"${image.width / TwipsPerPixel}\" " +
            "height=\"${image.height / TwipsPerPixel}\" alt=\"${escape(image.altText)}\">"
    }

    private fun inline(runs: List<Run>): String = buildString {
        for (run in runs) {
            if (run.text.isEmpty()) continue
            val f = run.format
            val css = ArrayList<String>()
            f.color?.let { css.add("color:#${hex(it)}") }
            f.highlight?.let { css.add("background-color:#${hex(it)}") }
            f.fontFamily?.let { css.add("font-family:'${it.replace("'", "").replace("\"", "").replace(";", "")}'") }
            f.fontSizeHalfPoints?.let { css.add("font-size:${if (it % 2 == 0) it / 2 else "${it / 2}.5"}pt") }
            if (f.allCaps == true) css.add("text-transform:uppercase")
            val tags = ArrayList<String>()
            run.annotations.link?.takeIf { Hyperlinks.internalTarget(it) == null }?.let { tags.add("a") }
            if (css.isNotEmpty()) tags.add("span")
            if (f.bold == true) tags.add("b")
            if (f.italic == true) tags.add("i")
            if (f.underline == true) tags.add("u")
            if (f.strikethrough == true) tags.add("s")
            when (f.verticalPosition) {
                VerticalPosition.SUPERSCRIPT -> tags.add("sup")
                VerticalPosition.SUBSCRIPT -> tags.add("sub")
                else -> Unit
            }
            for (tag in tags) {
                when (tag) {
                    "a" -> append("<a href=\"").append(escape(run.annotations.link!!)).append("\">")
                    "span" -> append("<span style=\"").append(css.joinToString(";")).append("\">")
                    else -> append('<').append(tag).append('>')
                }
            }
            append(escape(run.text).replace("\n", "<br>").replace("\t", "&emsp;"))
            for (tag in tags.asReversed()) append("</").append(tag).append('>')
        }
    }

    private fun hex(color: Int) = (color and 0xFFFFFF).toString(16).padStart(6, '0')

    private fun escape(text: String) =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    // ───────────────────────────── Lectura ─────────────────────────────

    /** Lee [html] como documento; lo que no entiende se ignora y el texto siempre se conserva. */
    fun import(html: String): Document = HtmlReader(html).read().document

    /** Lo que se lee de una página: el documento y los bytes de sus imágenes por `mediaId`. */
    class Imported(val document: Document, val media: Map<String, ByteArray>)

    /** Como [import], pero también devuelve las imágenes incrustadas en la página (`data:`). */
    fun read(html: String): Imported = HtmlReader(html).read()

    /** Título de la página, o null si no tiene. */
    fun titleOf(html: String): String? =
        Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.let { decode(it).trim().replace(Regex("\\s+"), " ") }?.takeIf { it.isNotEmpty() }

    private val Entities = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "aacute" to "á", "eacute" to "é", "iacute" to "í", "oacute" to "ó", "uacute" to "ú",
        "Aacute" to "Á", "Eacute" to "É", "Iacute" to "Í", "Oacute" to "Ó", "Uacute" to "Ú",
        "ntilde" to "ñ", "Ntilde" to "Ñ", "uuml" to "ü", "Uuml" to "Ü", "iexcl" to "¡", "iquest" to "¿",
        "laquo" to "«", "raquo" to "»", "ndash" to "–", "mdash" to "—", "hellip" to "…", "euro" to "€",
        "ldquo" to "“", "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’", "bull" to "•", "copy" to "©",
        "emsp" to " ", "ensp" to " ", "middot" to "·", "deg" to "°",
    )

    internal fun decode(text: String): String {
        if ('&' !in text) return text
        return Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);").replace(text) { match ->
            val name = match.groupValues[1]
            when {
                name.startsWith("#x") -> codePoint(name.substring(2).toIntOrNull(16))
                name.startsWith("#") -> codePoint(name.substring(1).toIntOrNull())
                else -> Entities[name]
            } ?: match.value
        }
    }

    private fun codePoint(value: Int?): String? =
        value?.takeIf { it in 1..0x10FFFF && it !in 0xD800..0xDFFF }?.let { String(Character.toChars(it)) }

    private class Frame(val tag: String, val format: CharFormat, val link: String?)

    private class HtmlReader(private val source: String) {
        private val blocks = ArrayList<Block>()
        private var numbering = Numbering()
        private val frames = ArrayList<Frame>()
        private var runs = ArrayList<Run>()
        private var style = StyleSheet.NORMAL
        private var alignment: Alignment? = null
        private var pendingSpace = false
        private var inPre = false
        private var skipUntil: String? = null
        private var inBody = false

        // Listas abiertas: (id de lista, nivel). El id se crea al llegar el primer elemento.
        private class OpenList(val kind: ListKind, var id: Int? = null)
        private val lists = ArrayList<OpenList>()
        private var currentItem: NumberingRef? = null

        // Tabla en curso (una sola; las anidadas se aplanan en texto).
        private class TableBuilder {
            val rows = ArrayList<TableRow>()
            var cells = ArrayList<TableCell>()
            var header = false
            var cellBlocks: ArrayList<Block>? = null
            var span = 1
            var rowSpan = 1
            val rowSpans = ArrayList<Int>()
            val carried = HashMap<Int, IntArray>() // columna → [filas que faltan, ancho en columnas]
        }
        private var table: TableBuilder? = null
        private var tableDepth = 0

        private val media = LinkedHashMap<String, ByteArray>()

        fun read(): Imported {
            var i = 0
            val text = source.removePrefix("﻿")
            while (i < text.length) {
                val lt = text.indexOf('<', i)
                if (lt < 0) {
                    chars(text.substring(i))
                    break
                }
                if (lt > i) chars(text.substring(i, lt))
                if (text.startsWith("<!--", lt)) {
                    val end = text.indexOf("-->", lt + 4)
                    i = if (end < 0) text.length else end + 3
                    continue
                }
                val end = tagEnd(text, lt)
                if (end < 0) {
                    chars(text.substring(lt))
                    break
                }
                tag(text.substring(lt + 1, end))
                i = end + 1
            }
            flush(force = false)
            closeTable()
            if (blocks.isEmpty()) blocks.add(Paragraph())
            return Imported(Document(sections = listOf(Section(blocks)), numbering = numbering), media)
        }

        /** Posición del `>` que cierra la marca, sin contar los que van entre comillas. */
        private fun tagEnd(text: String, start: Int): Int {
            var quote = '\u0000'
            var i = start + 1
            while (i < text.length) {
                val c = text[i]
                if (quote != '\u0000') {
                    if (c == quote) quote = '\u0000'
                } else if (c == '"' || c == '\'') quote = c
                else if (c == '>') return i
                i++
            }
            return -1
        }

        private fun chars(raw: String) {
            if (skipUntil != null || !inBody && frames.isEmpty() && raw.isBlank()) return
            val decoded = decode(raw)
            if (inPre) {
                // Un bloque preformateado respeta los saltos de línea y los espacios.
                val lines = decoded.replace("\r\n", "\n").split('\n')
                lines.forEachIndexed { index, line ->
                    if (index > 0) flush(force = true)
                    if (line.isNotEmpty()) addText(line)
                }
                return
            }
            val collapsed = StringBuilder()
            var space = false
            for (c in decoded) {
                if (c == ' ' || c == '\n' || c == '\t' || c == '\r') space = true
                else {
                    if (space && collapsed.isNotEmpty()) collapsed.append(' ')
                    space = false
                    collapsed.append(c)
                }
            }
            val startsWithSpace = decoded.firstOrNull()?.let { it == ' ' || it == '\n' || it == '\t' || it == '\r' } == true
            if (collapsed.isEmpty()) {
                if (decoded.isNotEmpty()) pendingSpace = true
                return
            }
            if (startsWithSpace) pendingSpace = true
            addText(collapsed.toString())
            if (space) pendingSpace = true
        }

        private fun currentFormat(): CharFormat =
            frames.fold(CharFormat()) { acc, frame -> frame.format.over(acc) }

        private fun addText(text: String) {
            val lead = if (pendingSpace && runs.isNotEmpty() && !runs.last().text.endsWith(' ')) " " else ""
            pendingSpace = false
            val link = frames.lastOrNull { it.link != null }?.link
            val annotations = if (link != null) com.amaranto.core.model.review.RunAnnotations(link = link)
            else com.amaranto.core.model.review.RunAnnotations.NONE
            val run = Run(text, currentFormat(), annotations = annotations)
            if (lead.isNotEmpty()) {
                val before = runs.lastOrNull()
                when {
                    before != null && before.annotations.link == null && before.field == null ->
                        runs[runs.lastIndex] = before.copy(text = before.text + lead)
                    link == null -> {
                        append(run.copy(text = lead + text))
                        return
                    }
                    else -> runs.add(Run(lead, CharFormat()))
                }
            }
            append(run)
        }

        /** Añade [run] uniéndolo al anterior si tienen el mismo formato. */
        private fun append(run: Run) {
            val last = runs.lastOrNull()
            if (last != null && last.format == run.format && last.annotations == run.annotations && last.field == null) {
                runs[runs.lastIndex] = last.copy(text = last.text + run.text)
            } else {
                runs.add(run)
            }
        }

        /** Cierra el párrafo en curso. Sin [force], un párrafo sin texto no se escribe. */
        private fun flush(force: Boolean) {
            val trimmed = trimEnds(runs)
            pendingSpace = false
            if (trimmed.isNotEmpty() || force) {
                val paragraph = Paragraph(
                    runs = trimmed,
                    styleId = style,
                    properties = ParagraphProperties(alignment = alignment, numbering = currentItem),
                )
                emit(paragraph)
            }
            runs = ArrayList()
        }

        private fun trimEnds(list: List<Run>): List<Run> {
            val result = ArrayList(list)
            if (!inPre) {
                while (result.isNotEmpty() && result.first().text.isBlank()) result.removeAt(0)
                while (result.isNotEmpty() && result.last().text.isBlank()) result.removeAt(result.lastIndex)
                if (result.isNotEmpty()) result[0] = result[0].copy(text = result[0].text.trimStart())
                if (result.isNotEmpty()) result[result.lastIndex] = result.last().copy(text = result.last().text.trimEnd())
            }
            return result
        }

        private fun emit(block: Block) {
            val cell = table?.cellBlocks
            if (cell != null) {
                if (block !is PageBreak) cell.add(block)
            } else {
                closeTable()
                blocks.add(block)
            }
        }

        private fun closeTable() {
            val t = table ?: return
            if (tableDepth > 0) return
            table = null
            closeRow(t)
            if (t.rows.isEmpty()) return
            val columns = t.rows.maxOf { row -> row.cells.sumOf { it.gridSpan } }
            val rows = t.rows.map { row ->
                val missing = columns - row.cells.sumOf { it.gridSpan }
                if (missing > 0) row.copy(cells = row.cells + List(missing) { TableCell() }) else row
            }
            val width = TableWidth / columns
            blocks.add(Table(List(columns) { width }, rows))
        }

        private fun closeCell(t: TableBuilder) {
            val content = t.cellBlocks ?: return
            flush(force = false)
            t.cellBlocks = null
            t.cells.add(
                TableCell(
                    blocks = content.ifEmpty { listOf(Paragraph()) },
                    gridSpan = t.span,
                    verticalMerge = if (t.rowSpan > 1) VerticalMerge.RESTART else VerticalMerge.NONE,
                ),
            )
            t.rowSpans.add(t.rowSpan)
        }

        private fun closeRow(t: TableBuilder) {
            closeCell(t)
            if (t.cells.isNotEmpty()) {
                // Las celdas de arriba con «rowspan» dejan una celda de continuación en cada fila que cubren.
                val result = ArrayList<TableCell>()
                var column = 0
                fun fillCarried() {
                    while (true) {
                        val carry = t.carried[column] ?: break
                        result.add(TableCell(gridSpan = carry[1], verticalMerge = VerticalMerge.CONTINUE))
                        carry[0]--
                        if (carry[0] <= 0) t.carried.remove(column)
                        column += carry[1]
                    }
                }
                t.cells.forEachIndexed { i, cell ->
                    fillCarried()
                    result.add(cell)
                    if (t.rowSpans[i] > 1) t.carried[column] = intArrayOf(t.rowSpans[i] - 1, cell.gridSpan)
                    column += cell.gridSpan
                }
                fillCarried()
                t.rows.add(TableRow(result.toList(), isHeader = t.header))
            }
            t.cells = ArrayList()
            t.rowSpans.clear()
            t.header = false
        }

        private fun tag(body: String) {
            val closing = body.startsWith("/")
            val raw = body.removePrefix("/").trimEnd('/').trim()
            val name = raw.takeWhile { !it.isWhitespace() }.lowercase()
            if (name.isEmpty() || name[0] == '!' || name[0] == '?') return
            val skip = skipUntil
            if (skip != null) {
                if (closing && name == skip) skipUntil = null
                return
            }
            val attributes = if (closing) "" else raw.substring(name.length)
            if (closing) close(name) else open(name, attributes, selfClosed = body.endsWith("/"))
        }

        private fun open(name: String, attributes: String, selfClosed: Boolean) {
            when (name) {
                "script", "style", "head", "title", "svg", "noscript" -> if (!selfClosed) skipUntil = name
                "body" -> inBody = true
                "img" -> image(attributes)
                "br" -> {
                    if (runs.isEmpty() && !inPre) runs = ArrayList()
                    addBreak()
                }
                "hr" -> {
                    flush(false)
                    if (table == null) emit(PageBreak)
                }
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    flush(false)
                    style = HeadingStyles[name[1] - '1']
                    alignment = align(attributes)
                    push(name, CharFormat(), null)
                }
                "p", "div", "section", "article", "header", "footer", "blockquote", "figure", "figcaption", "main", "nav" -> {
                    flush(false)
                    alignment = align(attributes)
                    if (name == "div" && PageBreakMark in attribute(attributes, "style").replace(" ", "").lowercase()) {
                        if (table == null) emit(PageBreak)
                    }
                    push(name, CharFormat(), null)
                }
                "pre" -> {
                    flush(false)
                    inPre = true
                    push(name, CharFormat(fontFamily = "Courier New"), null)
                }
                "b", "strong" -> push(name, CharFormat(bold = true), null)
                "i", "em", "cite", "dfn" -> push(name, CharFormat(italic = true), null)
                "u", "ins" -> push(name, CharFormat(underline = true), null)
                "s", "strike", "del" -> push(name, CharFormat(strikethrough = true), null)
                "sup" -> push(name, CharFormat(verticalPosition = VerticalPosition.SUPERSCRIPT), null)
                "sub" -> push(name, CharFormat(verticalPosition = VerticalPosition.SUBSCRIPT), null)
                "code", "kbd", "samp", "tt" -> push(name, CharFormat(fontFamily = "Courier New"), null)
                "mark" -> push(name, CharFormat(highlight = 0xFFFF00), null)
                "a" -> push(name, CharFormat(), safeLink(decode(attribute(attributes, "href"))))
                "span", "font" -> push(name, spanFormat(name, attributes), null)
                "ul", "ol" -> {
                    flush(false)
                    lists.add(OpenList(if (name == "ul") ListKind.BULLET else ListKind.DECIMAL))
                }
                "li" -> {
                    flush(false)
                    val list = lists.lastOrNull() ?: OpenList(ListKind.BULLET).also { lists.add(it) }
                    if (list.id == null) {
                        val (updated, id) = numbering.addList(list.kind, (lists.size - 1).coerceIn(0, 8))
                        numbering = updated
                        list.id = id
                    }
                    currentItem = NumberingRef(list.id!!, (lists.size - 1).coerceIn(0, 8))
                }
                "table" -> {
                    if (table == null) {
                        flush(false)
                        table = TableBuilder()
                    }
                    tableDepth++
                }
                "tr" -> table?.takeIf { tableDepth == 1 }?.let { closeRow(it) }
                "td", "th" -> table?.takeIf { tableDepth == 1 }?.let {
                    closeCell(it)
                    it.header = name == "th"
                    it.span = attribute(attributes, "colspan").toIntOrNull()?.coerceIn(1, 64) ?: 1
                    it.rowSpan = attribute(attributes, "rowspan").toIntOrNull()?.coerceIn(1, 64) ?: 1
                    it.cellBlocks = ArrayList()
                }
                else -> Unit
            }
        }

        /** Una imagen incrustada (`data:`); las que apuntan a internet no se descargan. */
        private fun image(attributes: String) {
            val src = decode(attribute(attributes, "src")).trim()
            val match = Regex("""^data:image/[a-zA-Z.+-]+;base64,(.*)$""", setOf(RegexOption.DOT_MATCHES_ALL)).find(src) ?: return
            if (match.groupValues[1].length > MaxImageBytes * 4 / 3) return
            val bytes = try {
                java.util.Base64.getMimeDecoder().decode(match.groupValues[1])
            } catch (_: IllegalArgumentException) {
                return
            }
            val info = ImageInfo.of(bytes) ?: return
            var width = attribute(attributes, "width").trim().removeSuffix("px").toDoubleOrNull()?.takeIf { it > 0 }
            var height = attribute(attributes, "height").trim().removeSuffix("px").toDoubleOrNull()?.takeIf { it > 0 }
            if (width != null && height == null) height = width * info.height / info.width
            if (height != null && width == null) width = height * info.width / info.height
            var w = ((width ?: info.width.toDouble()) * TwipsPerPixel).toInt().coerceAtLeast(1)
            var h = ((height ?: info.height.toDouble()) * TwipsPerPixel).toInt().coerceAtLeast(1)
            if (w > MaxPageImage) {
                h = (h.toLong() * MaxPageImage / w).toInt().coerceAtLeast(1)
                w = MaxPageImage
            }
            val id = "web-${media.size + 1}"
            media[id] = bytes
            flush(false)
            emit(Image(id, w, h, altText = decode(attribute(attributes, "alt")).take(MaxAlt)))
        }

        private fun addBreak() {
            val last = runs.lastOrNull()
            val format = currentFormat()
            if (last != null && last.format == format && last.field == null && last.annotations.link == null) {
                runs[runs.lastIndex] = last.copy(text = last.text + "\n")
            } else {
                runs.add(Run("\n", format))
            }
            pendingSpace = false
        }

        private fun close(name: String) {
            when (name) {
                "h1", "h2", "h3", "h4", "h5", "h6", "p", "div", "section", "article", "header", "footer", "blockquote",
                "figure", "figcaption", "main", "nav", "pre" -> {
                    flush(false)
                    pop(name)
                    style = StyleSheet.NORMAL
                    alignment = null
                    if (name == "pre") inPre = false
                }
                "li" -> {
                    flush(false)
                    currentItem = null
                }
                "ul", "ol" -> {
                    flush(false)
                    if (lists.isNotEmpty()) lists.removeAt(lists.lastIndex)
                    currentItem = null
                }
                "td", "th" -> table?.takeIf { tableDepth == 1 }?.let { closeCell(it) }
                "tr" -> table?.takeIf { tableDepth == 1 }?.let { closeRow(it) }
                "table" -> if (tableDepth > 0) {
                    tableDepth--
                    if (tableDepth == 0) closeTable()
                }
                "body" -> inBody = false
                else -> pop(name)
            }
        }

        private fun push(name: String, format: CharFormat, link: String?) {
            frames.add(Frame(name, format, link))
        }

        private fun pop(name: String) {
            val index = frames.indexOfLast { it.tag == name }
            if (index >= 0) while (frames.size > index) frames.removeAt(frames.lastIndex)
        }

        private fun align(attributes: String): Alignment? {
            val direct = attribute(attributes, "align").lowercase()
            val css = cssValue(attribute(attributes, "style"), "text-align")?.lowercase() ?: direct
            return when (css) {
                "center" -> Alignment.CENTER
                "right", "end" -> Alignment.END
                "justify" -> Alignment.JUSTIFY
                else -> null
            }
        }

        private fun spanFormat(name: String, attributes: String): CharFormat {
            val css = attribute(attributes, "style")
            var format = CharFormat()
            if (name == "font") {
                format = format.copy(color = colorOf(attribute(attributes, "color")), fontFamily = attribute(attributes, "face").ifEmpty { null })
            }
            cssValue(css, "color")?.let { format = format.copy(color = colorOf(it)) }
            (cssValue(css, "background-color") ?: cssValue(css, "background"))?.let { format = format.copy(highlight = colorOf(it)) }
            cssValue(css, "font-weight")?.let {
                if (it == "bold" || (it.toIntOrNull() ?: 0) >= 600) format = format.copy(bold = true)
            }
            cssValue(css, "font-style")?.let { if (it == "italic" || it == "oblique") format = format.copy(italic = true) }
            cssValue(css, "text-decoration")?.let {
                if ("underline" in it) format = format.copy(underline = true)
                if ("line-through" in it) format = format.copy(strikethrough = true)
            }
            cssValue(css, "text-transform")?.let { if (it == "uppercase") format = format.copy(allCaps = true) }
            cssValue(css, "font-family")?.let {
                val family = it.substringBefore(',').trim().trim('\'', '"')
                if (family.isNotEmpty()) format = format.copy(fontFamily = family)
            }
            cssValue(css, "font-size")?.let { value ->
                val number = value.takeWhile { c -> c.isDigit() || c == '.' }.toDoubleOrNull()
                val points = when {
                    number == null -> null
                    value.endsWith("pt") -> number
                    value.endsWith("px") -> number * 0.75
                    else -> null
                }
                if (points != null && points in 1.0..400.0) format = format.copy(fontSizeHalfPoints = (points * 2).toInt())
            }
            return format
        }

        private fun colorOf(value: String): Int? {
            val v = value.trim().lowercase()
            if (v.startsWith("#")) {
                val digits = v.substring(1)
                return when (digits.length) {
                    6 -> digits.toIntOrNull(16)
                    3 -> digits.toIntOrNull(16)?.let { n ->
                        val r = (n shr 8) and 0xF
                        val g = (n shr 4) and 0xF
                        val b = n and 0xF
                        (r * 17 shl 16) or (g * 17 shl 8) or (b * 17)
                    }
                    else -> null
                }
            }
            if (v.startsWith("rgb")) {
                val parts = v.substringAfter('(').substringBefore(')').split(',', ' ').filter { it.isNotBlank() }
                    .mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, 255) }
                if (parts.size >= 3) return (parts[0] shl 16) or (parts[1] shl 8) or parts[2]
            }
            return NamedColors[v]
        }

        private fun safeLink(href: String): String? {
            val value = href.trim()
            return value.takeIf {
                val lower = it.lowercase()
                lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:") || lower.startsWith("tel:")
            }
        }

        private fun attribute(attributes: String, name: String): String {
            val match = Regex("""(?:^|\s)$name\s*=\s*("([^"]*)"|'([^']*)'|([^\s"'>]+))""", RegexOption.IGNORE_CASE).find(attributes)
                ?: return ""
            return match.groupValues[2].ifEmpty { match.groupValues[3].ifEmpty { match.groupValues[4] } }
        }

        private fun cssValue(css: String, property: String): String? {
            if (css.isEmpty()) return null
            for (declaration in css.split(';')) {
                val key = declaration.substringBefore(':', "").trim().lowercase()
                if (key == property) return declaration.substringAfter(':').trim().lowercase()
            }
            return null
        }
    }

    private const val TableWidth = 9000
    private const val TwipsPerPixel = 15
    private const val MaxAlt = 500
    private const val MaxPageImage = 9000
    private const val MaxImageBytes = 20 * 1024 * 1024

    private val NamedColors = mapOf(
        "black" to 0x000000, "white" to 0xFFFFFF, "red" to 0xFF0000, "green" to 0x008000, "blue" to 0x0000FF,
        "yellow" to 0xFFFF00, "orange" to 0xFFA500, "purple" to 0x800080, "gray" to 0x808080, "grey" to 0x808080,
    )
}
