package com.amaranto.core.docx

import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.io.ImageInfo
import com.amaranto.core.model.list.ListLevel
import com.amaranto.core.model.list.NumberFormat
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.VerticalPosition
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Escribe documentos de OpenDocument Texto (.odt). Lleva párrafos con alineación, sangrías y
 * espacios, títulos, formato de letra, enlaces, notas al pie, listas de varios niveles, tablas con
 * celdas combinadas, imágenes PNG, JPEG y GIF, saltos de página y la hoja de la primera sección.
 * Encabezados, pies, comentarios y revisiones no se escriben.
 */
object OdtWriter {
    const val MimeType = "application/vnd.oasis.opendocument.text"

    fun write(document: Document, media: Map<String, ByteArray> = emptyMap(), title: String = ""): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip -> Export(document, media, title, zip).run() }
        return output.toByteArray()
    }

    private val Namespaces = arrayOf(
        "xmlns:office" to "urn:oasis:names:tc:opendocument:xmlns:office:1.0",
        "xmlns:style" to "urn:oasis:names:tc:opendocument:xmlns:style:1.0",
        "xmlns:text" to "urn:oasis:names:tc:opendocument:xmlns:text:1.0",
        "xmlns:table" to "urn:oasis:names:tc:opendocument:xmlns:table:1.0",
        "xmlns:draw" to "urn:oasis:names:tc:opendocument:xmlns:drawing:1.0",
        "xmlns:fo" to "urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0",
        "xmlns:svg" to "urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0",
        "xmlns:xlink" to "http://www.w3.org/1999/xlink",
        "xmlns:dc" to "http://purl.org/dc/elements/1.1/",
        "xmlns:meta" to "urn:oasis:names:tc:opendocument:xmlns:meta:1.0",
    )

    private class Export(
        val document: Document,
        val media: Map<String, ByteArray>,
        val title: String,
        val zip: ZipOutputStream,
    ) {
        /** Párrafo: lo que cambia su aspecto. */
        private data class ParaKey(
            val alignment: Alignment?,
            val indentStart: Int?,
            val indentEnd: Int?,
            val firstLine: Int?,
            val before: Int?,
            val after: Int?,
        )

        private data class CellKey(val borders: CellBorders, val shading: Int?, val vertical: VerticalAlign)

        private val paragraphStyles = LinkedHashMap<ParaKey, String>()
        private val textStyles = LinkedHashMap<CharFormat, String>()
        private val cellStyles = LinkedHashMap<CellKey, String>()
        private val columnStyles = LinkedHashMap<Int, String>()
        private val tableStyles = LinkedHashMap<Int, String>()
        private val listIds = LinkedHashSet<Int>()
        private val pictures = LinkedHashMap<String, Pair<String, String>>() // mediaId → ruta, tipo
        private var tableCount = 0
        private var frameCount = 0

        fun run() {
            val body = XmlWriter()
            writeBlocks(body, document.sections.flatMap { it.blocks })
            val content = XmlWriter.document("office:document-content", *Namespaces, "office:version" to "1.2") {
                element("office:automatic-styles") { raw(automaticStyles()) }
                element("office:body") { element("office:text") { raw(body.fragment()) } }
            }
            // El tipo de archivo va primero y sin comprimir: así lo reconocen los demás programas.
            val type = MimeType.toByteArray(Charsets.US_ASCII)
            val stored = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = type.size.toLong()
                compressedSize = type.size.toLong()
                crc = CRC32().apply { update(type) }.value
            }
            zip.putNextEntry(stored)
            zip.write(type)
            zip.closeEntry()
            put("content.xml", content)
            put("styles.xml", stylesPart())
            put("meta.xml", meta())
            put("META-INF/manifest.xml", manifest())
            for ((id, entry) in pictures) put(entry.first, media.getValue(id))
        }

        private fun put(path: String, bytes: ByteArray) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(bytes)
            zip.closeEntry()
        }

        // ───────────── Cuerpo ─────────────

        private fun writeBlocks(w: XmlWriter, blocks: List<Block>) {
            val open = ArrayList<Int>() // numId de cada profundidad de lista abierta
            fun closeLists(to: Int) {
                while (open.size > to) {
                    w.raw("</text:list-item></text:list>")
                    open.removeAt(open.lastIndex)
                }
            }
            for (block in blocks) {
                val ref = (block as? Paragraph)?.properties?.numbering?.takeIf { it.numId != 0 && it.numId in document.numbering.instances }
                if (ref == null) closeLists(0)
                when (block) {
                    is Paragraph -> if (ref != null) {
                        if (open.isNotEmpty() && open[0] != ref.numId) closeLists(0)
                        val depth = ref.level + 1
                        closeLists(depth.coerceAtMost(open.size))
                        if (open.size == depth) w.raw("</text:list-item><text:list-item>")
                        while (open.size < depth) {
                            if (open.isEmpty()) {
                                listIds.add(ref.numId)
                                w.raw("<text:list text:style-name=\"L${ref.numId}\"><text:list-item>")
                            } else {
                                w.raw("<text:list><text:list-item>")
                            }
                            open.add(ref.numId)
                        }
                        paragraph(w, block)
                    } else {
                        paragraph(w, block)
                    }
                    is Table -> table(w, block)
                    is PageBreak -> w.element("text:p", "text:style-name" to "SaltoDePagina")
                    is Image -> imageParagraph(w, block)
                    else -> Unit
                }
            }
            closeLists(0)
        }

        private fun paragraph(w: XmlWriter, paragraph: Paragraph) {
            val heading = when (paragraph.styleId) {
                "Heading1" -> 1
                "Heading2" -> 2
                "Heading3" -> 3
                "Heading4" -> 4
                "Heading5" -> 5
                "Heading6" -> 6
                else -> 0
            }
            val style = paragraphStyle(paragraph)
            val name = when {
                style != null -> style
                heading > 0 -> "Heading_20_$heading"
                paragraph.styleId == "Title" -> "Title"
                else -> null
            }
            if (heading > 0) {
                w.element("text:h", "text:style-name" to (style ?: "Heading_20_$heading"), "text:outline-level" to heading) { inline(w, paragraph.runs) }
            } else {
                w.element("text:p", "text:style-name" to name) { inline(w, paragraph.runs) }
            }
        }

        private fun paragraphStyle(paragraph: Paragraph): String? {
            val p = paragraph.properties
            val key = ParaKey(p.alignment, p.indentStart, p.indentEnd, p.firstLineIndent, p.spaceBefore, p.spaceAfter)
            if (key == ParaKey(null, null, null, null, null, null)) return null
            return paragraphStyles.getOrPut(key) { "P${paragraphStyles.size + 1}" }
        }

        private fun imageParagraph(w: XmlWriter, image: Image) {
            val key = ParaKey(image.align, null, null, null, null, null)
            val style = if (image.align == Alignment.START) null else paragraphStyles.getOrPut(key) { "P${paragraphStyles.size + 1}" }
            w.element("text:p", "text:style-name" to style) { frame(w, image) }
        }

        private fun frame(w: XmlWriter, image: Image) {
            val bytes = media[image.mediaId] ?: return
            val info = ImageInfo.of(bytes) ?: return
            val extension = when (info.mime) {
                "image/png" -> "png"
                "image/jpeg" -> "jpg"
                else -> "gif"
            }
            val entry = pictures.getOrPut(image.mediaId) { "Pictures/image${pictures.size + 1}.$extension" to info.mime }
            w.element(
                "draw:frame",
                "draw:name" to "Imagen${++frameCount}",
                "text:anchor-type" to "as-char",
                "svg:width" to points(image.width),
                "svg:height" to points(image.height),
            ) {
                element(
                    "draw:image",
                    "xlink:href" to entry.first,
                    "xlink:type" to "simple",
                    "xlink:show" to "embed",
                    "xlink:actuate" to "onLoad",
                )
                if (image.altText.isNotEmpty()) element("svg:desc") { text(image.altText) }
            }
        }

        private var previousSpace = true

        private fun inline(w: XmlWriter, runs: List<Run>) {
            previousSpace = true
            for (run in runs) {
                if (run.field == FieldType.FOOTNOTE && run.note != null) {
                    w.element("text:note", "text:note-class" to "footnote") {
                        element("text:note-citation") { text(run.text) }
                        element("text:note-body") { element("text:p") { text(run.note!!) } }
                    }
                    previousSpace = false
                    continue
                }
                if (run.text.isEmpty()) continue
                val link = run.annotations.link?.takeIf { Hyperlinks.internalTarget(it) == null }
                val style = run.format.takeIf { it != CharFormat() }?.let { textStyles.getOrPut(it) { "T${textStyles.size + 1}" } }
                val write: XmlWriter.() -> Unit = {
                    if (style != null) element("text:span", "text:style-name" to style) { characters(this, run.text) } else characters(this, run.text)
                }
                if (link != null) {
                    w.element("text:a", "xlink:type" to "simple", "xlink:href" to link) { write() }
                } else {
                    w.write()
                }
            }
        }

        /** Escribe texto cuidando los espacios: ODF junta los seguidos, así que los sobrantes van como `text:s`. */
        private fun characters(w: XmlWriter, text: String) {
            val buffer = StringBuilder()
            fun flush() {
                if (buffer.isNotEmpty()) {
                    w.text(buffer.toString())
                    buffer.clear()
                }
            }
            var i = 0
            while (i < text.length) {
                val c = text[i]
                when (c) {
                    '\n' -> {
                        flush()
                        w.element("text:line-break")
                        previousSpace = true
                        i++
                    }
                    '\t' -> {
                        flush()
                        w.element("text:tab")
                        previousSpace = true
                        i++
                    }
                    ' ' -> {
                        var count = 0
                        while (i < text.length && text[i] == ' ') {
                            count++
                            i++
                        }
                        var extra = count
                        if (!previousSpace) {
                            buffer.append(' ')
                            extra--
                        }
                        flush()
                        if (extra > 0) w.element("text:s", "text:c" to if (extra > 1) extra else null)
                        previousSpace = true
                    }
                    else -> {
                        buffer.append(c)
                        previousSpace = false
                        i++
                    }
                }
            }
            flush()
        }

        // ───────────── Tablas ─────────────

        private fun table(w: XmlWriter, table: Table) {
            val number = ++tableCount
            val total = table.columnWidths.sum()
            tableStyles[number] = "Tabla$number"
            w.element("table:table", "table:name" to "Tabla$number", "table:style-name" to "Tabla$number") {
                for (width in table.columnWidths) {
                    val style = columnStyles.getOrPut(width) { "Col${columnStyles.size + 1}" }
                    element("table:table-column", "table:style-name" to style)
                }
                var index = 0
                while (index < table.rows.size) {
                    val header = table.rows[index].isHeader
                    var end = index
                    while (end < table.rows.size && table.rows[end].isHeader == header) end++
                    val rows: XmlWriter.() -> Unit = {
                        for (r in index until end) {
                            element("table:table-row") {
                                var column = 0
                                for (cell in table.rows[r].cells) {
                                    val start = column
                                    column += cell.gridSpan
                                    cell(this, table, r, start, cell)
                                }
                            }
                        }
                    }
                    if (header) w.element("table:table-header-rows") { rows() } else w.rows()
                    index = end
                }
            }
            tableWidths[number] = total
        }

        private val tableWidths = HashMap<Int, Int>()

        private fun cell(w: XmlWriter, table: Table, row: Int, start: Int, cell: TableCell) {
            if (cell.verticalMerge == VerticalMerge.CONTINUE) {
                repeat(cell.gridSpan) { w.element("table:covered-table-cell") }
                return
            }
            var rows = 1
            if (cell.verticalMerge == VerticalMerge.RESTART) {
                while (row + rows < table.rows.size && continuesAt(table, row + rows, start)) rows++
            }
            val style = cellStyles.getOrPut(CellKey(cell.borders, cell.shading, cell.verticalAlign)) { "Celda${cellStyles.size + 1}" }
            w.element(
                "table:table-cell",
                "table:style-name" to style,
                "office:value-type" to "string",
                "table:number-columns-spanned" to if (cell.gridSpan > 1) cell.gridSpan else null,
                "table:number-rows-spanned" to if (rows > 1) rows else null,
            ) {
                val blocks = cell.blocks.filter { it is Paragraph || it is Image }.ifEmpty { listOf(Paragraph()) }
                for (block in blocks) {
                    if (block is Paragraph) paragraph(this, block) else if (block is Image) imageParagraph(this, block)
                }
            }
            repeat(cell.gridSpan - 1) { w.element("table:covered-table-cell") }
        }

        private fun continuesAt(table: Table, row: Int, column: Int): Boolean {
            var at = 0
            for (cell in table.rows[row].cells) {
                if (at == column) return cell.verticalMerge == VerticalMerge.CONTINUE
                at += cell.gridSpan
            }
            return false
        }

        // ───────────── Estilos ─────────────

        private fun automaticStyles(): String {
            val w = XmlWriter()
            for ((key, name) in paragraphStyles) {
                w.element("style:style", "style:name" to name, "style:family" to "paragraph", "style:parent-style-name" to "Standard") {
                    element(
                        "style:paragraph-properties",
                        "fo:text-align" to when (key.alignment) {
                            Alignment.CENTER -> "center"
                            Alignment.END -> "end"
                            Alignment.JUSTIFY -> "justify"
                            Alignment.START -> "start"
                            null -> null
                        },
                        "fo:margin-left" to key.indentStart?.let(::points),
                        "fo:margin-right" to key.indentEnd?.let(::points),
                        "fo:text-indent" to key.firstLine?.let(::points),
                        "fo:margin-top" to key.before?.let(::points),
                        "fo:margin-bottom" to key.after?.let(::points),
                    )
                }
            }
            w.element("style:style", "style:name" to "SaltoDePagina", "style:family" to "paragraph", "style:parent-style-name" to "Standard") {
                element("style:paragraph-properties", "fo:break-after" to "page")
            }
            for ((format, name) in textStyles) {
                w.element("style:style", "style:name" to name, "style:family" to "text") {
                    element(
                        "style:text-properties",
                        "fo:font-weight" to if (format.bold == true) "bold" else null,
                        "fo:font-style" to if (format.italic == true) "italic" else null,
                        "style:text-underline-style" to if (format.underline == true) "solid" else null,
                        "style:text-underline-width" to if (format.underline == true) "auto" else null,
                        "style:text-underline-color" to if (format.underline == true) "font-color" else null,
                        "style:text-line-through-style" to if (format.strikethrough == true) "solid" else null,
                        "fo:text-transform" to if (format.allCaps == true) "uppercase" else null,
                        "style:text-position" to when (format.verticalPosition) {
                            VerticalPosition.SUPERSCRIPT -> "super 58%"
                            VerticalPosition.SUBSCRIPT -> "sub 58%"
                            else -> null
                        },
                        "fo:font-family" to format.fontFamily?.let { "'" + it.replace("'", "").replace("\"", "") + "'" },
                        "fo:font-size" to format.fontSizeHalfPoints?.let { "${halfPoints(it)}pt" },
                        "fo:color" to format.color?.let(::hex),
                        "fo:background-color" to format.highlight?.let(::hex),
                    )
                }
            }
            for ((number, name) in tableStyles) {
                w.element("style:style", "style:name" to name, "style:family" to "table") {
                    element("style:table-properties", "style:width" to points(tableWidths[number] ?: 1), "table:align" to "left")
                }
            }
            for ((width, name) in columnStyles) {
                w.element("style:style", "style:name" to name, "style:family" to "table-column") {
                    element("style:table-column-properties", "style:column-width" to points(width))
                }
            }
            for ((key, name) in cellStyles) {
                w.element("style:style", "style:name" to name, "style:family" to "table-cell") {
                    element(
                        "style:table-cell-properties",
                        "fo:border-top" to border(key.borders.top),
                        "fo:border-bottom" to border(key.borders.bottom),
                        "fo:border-left" to border(key.borders.start),
                        "fo:border-right" to border(key.borders.end),
                        "fo:padding" to "2pt",
                        "fo:background-color" to key.shading?.let(::hex),
                        "style:vertical-align" to when (key.vertical) {
                            VerticalAlign.TOP -> "top"
                            VerticalAlign.CENTER -> "middle"
                            VerticalAlign.BOTTOM -> "bottom"
                        },
                    )
                }
            }
            for (numId in listIds) listStyle(w, numId)
            return w.fragment()
        }

        private fun listStyle(w: XmlWriter, numId: Int) {
            val numbering = document.numbering
            val levels = numbering.instances[numId]?.abstractId?.let { numbering.abstracts[it] }?.levels ?: return
            w.element("text:list-style", "style:name" to "L$numId") {
                levels.forEachIndexed { index, level -> listLevel(this, index + 1, level) }
            }
        }

        private fun listLevel(w: XmlWriter, number: Int, level: ListLevel) {
            val properties: XmlWriter.() -> Unit = {
                element("style:list-level-properties", "text:list-level-position-and-space-mode" to "label-alignment") {
                    element(
                        "style:list-level-label-alignment",
                        "text:label-followed-by" to "listtab",
                        "text:list-tab-stop-position" to points(level.indentStart),
                        "fo:text-indent" to points(-level.hanging),
                        "fo:margin-left" to points(level.indentStart),
                    )
                }
            }
            if (level.format == NumberFormat.BULLET) {
                w.element(
                    "text:list-level-style-bullet",
                    "text:level" to number,
                    "text:bullet-char" to (level.text.firstOrNull()?.toString() ?: "•"),
                ) { properties() }
                return
            }
            val tokens = Regex("%([1-9])").findAll(level.text).toList()
            val prefix = if (tokens.isEmpty()) "" else level.text.substring(0, tokens.first().range.first)
            val suffix = if (tokens.isEmpty()) "" else level.text.substring(tokens.last().range.last + 1)
            w.element(
                "text:list-level-style-number",
                "text:level" to number,
                "style:num-format" to when (level.format) {
                    NumberFormat.LOWER_LETTER -> "a"
                    NumberFormat.UPPER_LETTER -> "A"
                    NumberFormat.LOWER_ROMAN -> "i"
                    NumberFormat.UPPER_ROMAN -> "I"
                    else -> "1"
                },
                "style:num-prefix" to prefix.ifEmpty { null },
                "style:num-suffix" to suffix.ifEmpty { null },
                "text:display-levels" to tokens.size.coerceAtLeast(1),
                "text:start-value" to level.start,
            ) { properties() }
        }

        private fun stylesPart(): ByteArray {
            val setup = document.sections.first().pageSetup
            return XmlWriter.document("office:document-styles", *Namespaces, "office:version" to "1.2") {
                element("office:styles") {
                    element("style:default-style", "style:family" to "paragraph") {
                        element("style:paragraph-properties", "fo:margin-bottom" to "6pt")
                        element("style:text-properties", "fo:font-size" to "11pt", "fo:language" to "es")
                    }
                    element("style:style", "style:name" to "Standard", "style:family" to "paragraph", "style:class" to "text")
                    element("style:style", "style:name" to "Title", "style:family" to "paragraph", "style:parent-style-name" to "Standard") {
                        element("style:paragraph-properties", "fo:margin-bottom" to "12pt")
                        element("style:text-properties", "fo:font-size" to "28pt", "fo:font-weight" to "bold")
                    }
                    val sizes = listOf(20, 16, 14, 12, 11, 11)
                    for (level in 1..6) {
                        element(
                            "style:style",
                            "style:name" to "Heading_20_$level",
                            "style:display-name" to "Heading $level",
                            "style:family" to "paragraph",
                            "style:parent-style-name" to "Standard",
                            "style:default-outline-level" to level,
                        ) {
                            element("style:paragraph-properties", "fo:margin-top" to "12pt", "fo:margin-bottom" to "6pt", "fo:keep-with-next" to "always")
                            element("style:text-properties", "fo:font-size" to "${sizes[level - 1]}pt", "fo:font-weight" to "bold")
                        }
                    }
                }
                element("office:automatic-styles") {
                    element("style:page-layout", "style:name" to "pm1") {
                        element(
                            "style:page-layout-properties",
                            "fo:page-width" to points(setup.width),
                            "fo:page-height" to points(setup.height),
                            "style:print-orientation" to if (setup.orientation == Orientation.LANDSCAPE) "landscape" else "portrait",
                            "fo:margin-top" to points(setup.margins.top),
                            "fo:margin-bottom" to points(setup.margins.bottom),
                            "fo:margin-left" to points(setup.margins.start),
                            "fo:margin-right" to points(setup.margins.end),
                        )
                    }
                }
                element("office:master-styles") {
                    element("style:master-page", "style:name" to "Standard", "style:page-layout-name" to "pm1")
                }
            }
        }

        private fun meta(): ByteArray = XmlWriter.document("office:document-meta", *Namespaces, "office:version" to "1.2") {
            element("office:meta") {
                element("dc:title") { text(title) }
                element("meta:generator") { text("Amaranto") }
            }
        }

        private fun manifest(): ByteArray = XmlWriter.document(
            "manifest:manifest",
            "xmlns:manifest" to "urn:oasis:names:tc:opendocument:xmlns:manifest:1.0",
            "manifest:version" to "1.2",
        ) {
            fun entry(path: String, type: String) =
                element("manifest:file-entry", "manifest:full-path" to path, "manifest:media-type" to type)
            entry("/", MimeType)
            entry("content.xml", "text/xml")
            entry("styles.xml", "text/xml")
            entry("meta.xml", "text/xml")
            for ((_, entry) in pictures) entry(entry.first, entry.second)
        }

        // ───────────── Medidas y colores ─────────────

        private fun points(twips: Int): String = Odf.points(twips)

        private fun halfPoints(value: Int): String = if (value % 2 == 0) (value / 2).toString() else "${value / 2}.5"

        private fun hex(color: Int): String = "#" + (color and 0xFFFFFF).toString(16).padStart(6, '0')

        private fun border(border: Border): String {
            if (border.style == BorderStyle.NONE) return "none"
            val style = when (border.style) {
                BorderStyle.DOUBLE -> "double"
                BorderStyle.DASHED -> "dashed"
                else -> "solid"
            }
            val color = hex(border.color ?: 0x000000)
            return "${Odf.decimal(border.widthEighthPoints / 8.0)}pt $style $color"
        }
    }
}

/** Medidas de OpenDocument. */
internal object Odf {
    /** Twips como puntos, con hasta dos decimales: «36pt», «10.5pt». */
    fun points(twips: Int): String = decimal(twips / 20.0) + "pt"

    fun decimal(value: Double): String {
        val rounded = Math.round(value * 100) / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
    }

    /** Una longitud («2.5cm», «12pt», «1in», «10mm», «0.5pc», «96px») en twips; null si no se entiende. */
    fun twips(length: String?): Int? {
        val value = length?.trim()?.lowercase() ?: return null
        val number = value.takeWhile { it.isDigit() || it == '.' || it == '-' }.toDoubleOrNull() ?: return null
        val factor = when (value.dropWhile { it.isDigit() || it == '.' || it == '-' }) {
            "cm" -> 566.929
            "mm" -> 56.6929
            "in" -> 1440.0
            "pt" -> 20.0
            "pc" -> 240.0
            "px" -> 15.0
            else -> return null
        }
        val result = number * factor
        return if (result.isFinite() && kotlin.math.abs(result) < 1.0e8) Math.round(result).toInt() else null
    }
}
