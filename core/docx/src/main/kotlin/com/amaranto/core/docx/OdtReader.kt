package com.amaranto.core.docx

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
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.io.ImageInfo
import com.amaranto.core.model.list.AbstractNumbering
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.ListLevel
import com.amaranto.core.model.list.NumberFormat
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.list.NumberingInstance
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.references.Footnotes
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.VerticalPosition

/** Un documento de OpenDocument ya leído. [media] son los bytes de las imágenes por su `mediaId`. */
class OdtImport(val document: Document, val media: Map<String, ByteArray>, val losses: List<String>, val title: String?)

/** Lee archivos `.odt` (OpenDocument Texto). El contenido del archivo se trata como no fiable. */
object OdtReader {

    /** El tamaño más grande de archivo que se intenta abrir. */
    const val MaxFileBytes: Int = DocxPackage.MaxFileBytes

    /** Si [file] empieza como un zip, que es como empieza todo `.odt`. */
    fun looksLikeZip(file: ByteArray): Boolean = file.size > 3 && file[0] == 0x50.toByte() && file[1] == 0x4B.toByte()

    /** @throws DocxException si el archivo no es un documento de texto de OpenDocument legible. */
    fun read(file: ByteArray): OdtImport = try {
        if (!looksLikeZip(file)) throw DocxException("No es un archivo de OpenDocument (.odt)")
        val pkg = DocxPackage.open(file)
        val type = pkg.bytes("mimetype")?.let { String(it, Charsets.US_ASCII).trim() }
        if (type != null && type != OdtWriter.MimeType && type != "application/vnd.oasis.opendocument.text-template") {
            throw DocxException("Es un archivo de OpenDocument, pero no un documento de texto")
        }
        val content = pkg.xmlMixed("content.xml") ?: throw DocxException("No es un archivo de OpenDocument (.odt)")
        Reader(pkg, content, pkg.xmlMixed("styles.xml"), pkg.xml("meta.xml")).read()
    } catch (error: IllegalArgumentException) {
        throw DocxException("El documento tiene una estructura que no se puede leer", error)
    } catch (error: IndexOutOfBoundsException) {
        throw DocxException("El documento tiene una estructura que no se puede leer", error)
    } catch (error: OutOfMemoryError) {
        throw DocxException("El documento es demasiado grande para este teléfono", error)
    }

    private const val MaxDepth = 40
    private const val MaxRepeat = 64
    private const val MaxImageBytes = 40 * 1024 * 1024
    private const val MaxPageImage = 9000
    private const val DefaultColumn = 1500

    private class OStyle(val name: String, val family: String, val parent: String?, val node: XmlNode)

    private class Pending(var runs: ArrayList<Run> = ArrayList(), var lastSpace: Boolean = true)

    private class Reader(
        val pkg: DocxPackage,
        val content: XmlNode,
        val styles: XmlNode?,
        val meta: XmlNode?,
    ) {
        private val named = HashMap<String, OStyle>()
        private val listStyles = HashMap<String, XmlNode>()
        private var numbering = Numbering()
        private val media = LinkedHashMap<String, ByteArray>()
        private val mediaByPath = HashMap<String, String>()
        private val losses = LinkedHashSet<String>()
        private var sawNote = false
        private val continued = HashMap<String, Int>()

        fun read(): OdtImport {
            for (root in listOfNotNull(styles, content)) {
                for (container in listOf("office:styles", "office:automatic-styles")) {
                    root.child(container)?.children?.forEach { node ->
                        when (node.name) {
                            "style:style" -> node["style:name"]?.let { named["${node["style:family"]}/$it"] = OStyle(it, node["style:family"].orEmpty(), node["style:parent-style-name"], node) }
                            "text:list-style" -> node["style:name"]?.let { listStyles[it] = node }
                        }
                    }
                }
            }
            val blocks = ArrayList<Block>()
            val body = content.child("office:body")?.child("office:text")
                ?: throw DocxException("No es un documento de texto de OpenDocument")
            readBlocks(body, blocks, 0, inCell = false)
            if (blocks.isEmpty()) blocks.add(Paragraph())
            var document = Document(sections = listOf(Section(blocks, pageSetup())), numbering = numbering)
            if (sawNote) document = Footnotes.renumber(document)
            val title = meta?.find("dc:title")?.text?.trim()?.takeIf { it.isNotEmpty() }
            return OdtImport(document, media, losses.toList(), title)
        }

        // ───────────── Hoja ─────────────

        private fun pageSetup(): PageSetup {
            val root = styles ?: return PageSetup()
            val layoutName = root.child("office:master-styles")?.children?.firstOrNull { it.name == "style:master-page" }?.get("style:page-layout-name")
            val layout = (root.child("office:automatic-styles")?.children.orEmpty())
                .firstOrNull { it.name == "style:page-layout" && (layoutName == null || it["style:name"] == layoutName) }
                ?.child("style:page-layout-properties") ?: return PageSetup()
            val width = Odf.twips(layout["fo:page-width"])
            val height = Odf.twips(layout["fo:page-height"])
            fun margin(side: String): Int? = Odf.twips(layout["fo:margin-$side"] ?: layout["fo:margin"])?.coerceAtLeast(0)
            return try {
                if (width == null || height == null) return PageSetup()
                val landscape = width > height
                PageSetup(
                    size = PageSize(minOf(width, height), maxOf(width, height)),
                    orientation = if (landscape) Orientation.LANDSCAPE else Orientation.PORTRAIT,
                    margins = Margins(margin("top") ?: 1440, margin("bottom") ?: 1440, margin("left") ?: 1440, margin("right") ?: 1440),
                )
            } catch (_: IllegalArgumentException) {
                PageSetup()
            }
        }

        // ───────────── Bloques ─────────────

        private fun readBlocks(parent: XmlNode, out: MutableList<Block>, depth: Int, inCell: Boolean) {
            if (depth > MaxDepth) return
            for (node in parent.children) {
                when (node.name) {
                    "text:p", "text:h" -> paragraph(node, out, null, inCell)
                    "text:list" -> list(node, out, 0, null, depth, inCell)
                    "table:table" -> if (inCell) flattenTable(node, out, depth) else table(node, out, depth)
                    "text:section", "text:table-of-content", "text:index-body", "text:alphabetical-index", "text:illustration-index",
                    "text:table-index", "text:user-index", "text:bibliography", "text:object-index",
                    -> readBlocks(node, out, depth + 1, inCell)
                    "text:index-title" -> readBlocks(node, out, depth + 1, inCell)
                    "text:tracked-changes", "office:forms", "text:sequence-decls", "text:variable-decls" -> Unit
                    "draw:frame" -> {
                        val pending = Pending()
                        frame(node, pending, out, inCell)
                    }
                }
            }
        }

        private fun flattenTable(node: XmlNode, out: MutableList<Block>, depth: Int) {
            losses.add("Las tablas dentro de tablas se aplanaron a párrafos.")
            for (row in node.children.flatMap { if (it.name == "table:table-row") listOf(it) else it.children.filter { c -> c.name == "table:table-row" } }) {
                for (cell in row.children.filter { it.name == "table:table-cell" }) readBlocks(cell, out, depth + 1, inCell = true)
            }
        }

        // ───────────── Estilos ─────────────

        private fun chain(family: String, name: String?): List<OStyle> {
            val result = ArrayList<OStyle>()
            var current = name
            var guard = 0
            while (current != null && guard++ < 12) {
                val style = named["$family/$current"] ?: break
                result.add(0, style)
                current = style.parent
            }
            return result
        }

        private fun properties(chain: List<OStyle>, kind: String, skipBase: Boolean = false): Map<String, String> {
            val merged = HashMap<String, String>()
            for (style in chain) {
                if (skipBase && (style.name == "Standard" || style.name == "Title" || style.name.startsWith("Heading"))) continue
                style.node.child(kind)?.attributes?.let { merged.putAll(it) }
            }
            return merged
        }

        private fun charFormat(p: Map<String, String>): CharFormat {
            val weight = p["fo:font-weight"]
            val position = p["style:text-position"]?.trim()?.substringBefore(' ')
            val size = Odf.twips(p["fo:font-size"])?.div(10)?.takeIf { it in 2..800 }
            return CharFormat(
                bold = if (weight == "bold" || (weight?.toIntOrNull() ?: 0) >= 600) true else null,
                italic = if (p["fo:font-style"] == "italic" || p["fo:font-style"] == "oblique") true else null,
                underline = p["style:text-underline-style"]?.let { it != "none" }?.takeIf { it },
                strikethrough = p["style:text-line-through-style"]?.let { it != "none" }?.takeIf { it },
                verticalPosition = when {
                    position == null -> null
                    position.startsWith("super") -> VerticalPosition.SUPERSCRIPT
                    position.startsWith("sub") -> VerticalPosition.SUBSCRIPT
                    position.removeSuffix("%").toIntOrNull()?.let { it > 0 } == true -> VerticalPosition.SUPERSCRIPT
                    position.removeSuffix("%").toIntOrNull()?.let { it < 0 } == true -> VerticalPosition.SUBSCRIPT
                    else -> null
                },
                fontFamily = (p["fo:font-family"] ?: p["style:font-name"])?.trim()?.trim('\'', '"')?.takeIf { it.isNotEmpty() && it.length <= 80 },
                fontSizeHalfPoints = size,
                color = colorOf(p["fo:color"]),
                highlight = colorOf(p["fo:background-color"]),
                allCaps = if (p["fo:text-transform"] == "uppercase") true else null,
            )
        }

        private fun colorOf(value: String?): Int? {
            val v = value?.trim() ?: return null
            if (v.length != 7 || v[0] != '#') return null
            return v.substring(1).toIntOrNull(16)
        }

        // ───────────── Párrafos ─────────────

        private class Origin(val properties: ParagraphProperties, val styleId: String, val base: CharFormat, val breakBefore: Boolean, val breakAfter: Boolean)

        private fun origin(node: XmlNode, numbered: NumberingRef?): Origin {
            val styleName = node["text:style-name"]
            val chain = chain("paragraph", styleName)
            val names = chain.map { it.name }
            val level = node["text:outline-level"]?.toIntOrNull()
            val heading = when {
                node.name == "text:h" -> (level ?: 1).coerceIn(1, 6)
                else -> names.firstNotNullOfOrNull { n -> Regex("Heading_20_([1-6])").matchEntire(n)?.groupValues?.get(1)?.toInt() }
            }
            val styleId = when {
                heading != null -> "Heading$heading"
                names.contains("Title") -> "Title"
                else -> "Normal"
            }
            val p = properties(chain, "style:paragraph-properties")
            fun twips(key: String) = Odf.twips(p[key])
            val align = when (p["fo:text-align"]) {
                "center" -> Alignment.CENTER
                "end", "right" -> Alignment.END
                "justify" -> Alignment.JUSTIFY
                "start", "left" -> Alignment.START
                else -> null
            }
            val inList = numbered != null
            val isHeading = styleId != "Normal"
            val props = ParagraphProperties(
                alignment = align,
                indentStart = if (inList || isHeading) null else twips("fo:margin-left")?.takeIf { it > 0 },
                indentEnd = if (isHeading) null else twips("fo:margin-right")?.takeIf { it > 0 },
                firstLineIndent = if (inList || isHeading) null else twips("fo:text-indent")?.takeIf { it != 0 },
                spaceBefore = if (isHeading) null else twips("fo:margin-top")?.takeIf { it > 0 },
                spaceAfter = if (isHeading) null else twips("fo:margin-bottom")?.takeIf { it > 0 },
                numbering = numbered,
            )
            val base = charFormat(properties(chain, "style:text-properties", skipBase = true))
            return Origin(props, styleId, base, p["fo:break-before"] == "page", p["fo:break-after"] == "page")
        }

        private fun paragraph(node: XmlNode, out: MutableList<Block>, numbered: NumberingRef?, inCell: Boolean) {
            val origin = origin(node, numbered)
            val pending = Pending()
            if (origin.breakBefore && !inCell) out.add(PageBreak)
            var first = true
            var sawImage = false
            fun flush(force: Boolean) {
                val runs = pending.runs
                if (runs.isEmpty() && !force) return
                val properties = if (first) origin.properties else origin.properties.copy(numbering = null)
                out.add(Paragraph(runs.toList(), styleId = origin.styleId, properties = properties))
                first = false
                pending.runs = ArrayList()
                pending.lastSpace = true
            }
            inline(node, origin.base, null, pending, 0) { frameNode ->
                flush(false)
                if (frame(frameNode, pending, out, inCell)) sawImage = true
            }
            val empty = pending.runs.isEmpty()
            // Un párrafo vacío que solo existe para el salto de página o para llevar una imagen no se conserva.
            if (!(empty && (sawImage || origin.breakAfter || origin.breakBefore))) flush(force = true)
            if (origin.breakAfter && !inCell) out.add(PageBreak)
        }

        private fun inline(node: XmlNode, format: CharFormat, link: String?, pending: Pending, depth: Int, onFrame: (XmlNode) -> Unit) {
            if (depth > MaxDepth) return
            for (child in node.children) {
                when (child.name) {
                    "#text" -> text(collapse(child.text, pending), format, link, pending)
                    "text:s" -> {
                        val count = (child["text:c"]?.toIntOrNull() ?: 1).coerceIn(1, 1000)
                        text(" ".repeat(count), format, link, pending)
                        pending.lastSpace = false
                    }
                    "text:tab" -> text("\t", format, link, pending).also { pending.lastSpace = false }
                    "text:line-break" -> text("\n", format, link, pending).also { pending.lastSpace = false }
                    "text:span" -> {
                        val own = charFormat(properties(chain("text", child["text:style-name"]), "style:text-properties"))
                        inline(child, own.over(format), link, pending, depth + 1, onFrame)
                    }
                    "text:a" -> {
                        val href = child["xlink:href"]?.trim()?.takeIf { safe(it) }
                        inline(child, format, href ?: link, pending, depth + 1, onFrame)
                    }
                    "text:note" -> note(child, pending)
                    "draw:frame" -> onFrame(child)
                    "office:annotation", "office:annotation-end", "text:tracked-changes", "text:change", "text:change-start", "text:change-end" -> {
                        if (child.name == "office:annotation") losses.add("Los comentarios del archivo no se importaron.")
                    }
                    else -> inline(child, format, link, pending, depth + 1, onFrame)
                }
            }
        }

        private fun safe(href: String): Boolean {
            val lower = href.lowercase()
            return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:") || lower.startsWith("tel:")
        }

        /** El espacio en blanco del XML vale como uno solo, y no cuenta al principio del párrafo. */
        private fun collapse(raw: String, pending: Pending): String {
            val out = StringBuilder()
            var space = pending.lastSpace
            for (c in raw) {
                if (c == ' ' || c == '\n' || c == '\t' || c == '\r') {
                    if (!space) out.append(' ')
                    space = true
                } else {
                    out.append(c)
                    space = false
                }
            }
            pending.lastSpace = space
            return out.toString()
        }

        private fun text(value: String, format: CharFormat, link: String?, pending: Pending) {
            if (value.isEmpty()) return
            val annotations = link?.let { RunAnnotations(link = it) } ?: RunAnnotations.NONE
            val last = pending.runs.lastOrNull()
            if (last != null && last.format == format && last.annotations == annotations && last.field == null) {
                pending.runs[pending.runs.lastIndex] = last.copy(text = last.text + value)
            } else {
                pending.runs.add(Run(value, format, annotations = annotations))
            }
        }

        private fun note(node: XmlNode, pending: Pending) {
            sawNote = true
            val body = node.child("text:note-body")
            val paragraphs = body?.children?.filter { it.name == "text:p" || it.name == "text:h" }.orEmpty()
            val text = paragraphs.joinToString(" ") { plain(it) }.trim().replace(Regex("\\s+"), " ")
            pending.runs.add(Run("1", CharFormat(), field = FieldType.FOOTNOTE, note = text.take(MaxNoteLength)))
            pending.lastSpace = false
        }

        private fun plain(node: XmlNode): String = buildString {
            for (child in node.children) {
                when (child.name) {
                    "#text" -> append(child.text)
                    "text:s" -> append(' ')
                    else -> append(plain(child))
                }
            }
        }

        // ───────────── Imágenes ─────────────

        /** Agrega la imagen del marco [frame]; devuelve si hubo una. */
        private fun frame(frame: XmlNode, pending: Pending, out: MutableList<Block>, inCell: Boolean): Boolean {
            val image = frame.child("draw:image")
            if (image == null) {
                if (frame.find("draw:text-box") != null) losses.add("Los cuadros de texto se importaron sin su forma.")
                return false
            }
            val path = image["xlink:href"]?.removePrefix("./") ?: return false
            if (path.contains("..") || path.startsWith("/") || path.contains(":")) return false
            val id = mediaByPath[path] ?: run {
                val bytes = pkg.bytes(path)?.takeIf { it.size <= MaxImageBytes } ?: return false
                ImageInfo.of(bytes) ?: return false
                val newId = "odt-${media.size + 1}"
                media[newId] = bytes
                mediaByPath[path] = newId
                newId
            }
            val info = ImageInfo.of(media.getValue(id)) ?: return false
            var width = Odf.twips(frame["svg:width"])?.takeIf { it > 0 } ?: (info.width * 15)
            var height = Odf.twips(frame["svg:height"])?.takeIf { it > 0 } ?: (info.height * 15)
            if (width > MaxPageImage) {
                height = (height.toLong() * MaxPageImage / width).toInt().coerceAtLeast(1)
                width = MaxPageImage
            }
            val alt = (frame.child("svg:desc") ?: frame.child("svg:title"))?.let(::plain).orEmpty().trim().take(500)
            out.add(Image(id, width, height, altText = alt))
            return true
        }

        // ───────────── Listas ─────────────

        private fun list(node: XmlNode, out: MutableList<Block>, level: Int, numId: Int?, depth: Int, inCell: Boolean) {
            if (depth > MaxDepth) return
            val id = numId ?: numberingFor(node)
            for (item in node.children) {
                if (item.name != "text:list-item" && item.name != "text:list-header") continue
                for (child in item.children) {
                    when (child.name) {
                        "text:p", "text:h" -> paragraph(child, out, NumberingRef(id, level.coerceIn(0, 8)), inCell)
                        "text:list" -> list(child, out, level + 1, id, depth + 1, inCell)
                        "table:table" -> if (!inCell) table(child, out, depth)
                    }
                }
            }
        }

        private fun numberingFor(node: XmlNode): Int {
            val styleName = node["text:style-name"]
            if (styleName != null && node["text:continue-numbering"] == "true") continued[styleName]?.let { return it }
            val style = styleName?.let { listStyles[it] }
            val levels = MutableList(9) { defaultLevel(it) }
            style?.children?.forEach { levelNode ->
                val index = (levelNode["text:level"]?.toIntOrNull() ?: return@forEach) - 1
                if (index !in 0..8) return@forEach
                levels[index] = listLevel(levelNode, index) ?: return@forEach
            }
            val abstractId = (numbering.abstracts.keys.maxOrNull() ?: 0) + 1
            val numId = (numbering.instances.keys.maxOrNull() ?: 0) + 1
            numbering = Numbering(
                numbering.abstracts + (abstractId to AbstractNumbering(abstractId, levels)),
                numbering.instances + (numId to NumberingInstance(numId, abstractId)),
            )
            if (styleName != null) continued[styleName] = numId
            return numId
        }

        private fun defaultLevel(index: Int) = ListLevel(NumberFormat.BULLET, "•", 1, 720 * (index + 1), 360)

        private fun listLevel(node: XmlNode, index: Int): ListLevel? {
            val alignment = node.find("style:list-level-label-alignment")
            val indent = Odf.twips(alignment?.get("fo:margin-left"))?.coerceIn(0, 20000) ?: (720 * (index + 1))
            val hanging = Odf.twips(alignment?.get("fo:text-indent"))?.let { -it }?.coerceIn(0, 20000) ?: 360
            return when (node.name) {
                "text:list-level-style-bullet" -> ListLevel(
                    NumberFormat.BULLET,
                    node["text:bullet-char"]?.takeIf { it.isNotEmpty() }?.take(2) ?: "•",
                    1,
                    indent,
                    hanging,
                )
                "text:list-level-style-number" -> {
                    val format = when (node["style:num-format"]) {
                        "a" -> NumberFormat.LOWER_LETTER
                        "A" -> NumberFormat.UPPER_LETTER
                        "i" -> NumberFormat.LOWER_ROMAN
                        "I" -> NumberFormat.UPPER_ROMAN
                        "1" -> NumberFormat.DECIMAL
                        else -> return ListLevel(NumberFormat.BULLET, "•", 1, indent, hanging)
                    }
                    val shown = (node["text:display-levels"]?.toIntOrNull() ?: 1).coerceIn(1, index + 1)
                    val counters = ((index + 2 - shown)..(index + 1)).joinToString(".") { "%$it" }
                    val text = (node["style:num-prefix"].orEmpty() + counters + node["style:num-suffix"].orEmpty()).take(MaxLabel)
                    ListLevel(format, text, (node["text:start-value"]?.toIntOrNull() ?: 1).coerceIn(0, 9999), indent, hanging)
                }
                else -> null
            }
        }

        // ───────────── Tablas ─────────────

        private fun table(node: XmlNode, out: MutableList<Block>, depth: Int) {
            val widths = ArrayList<Int>()
            val rows = ArrayList<TableRow>()
            val carried = HashMap<Int, IntArray>() // columna → [filas que faltan, ancho]
            fun columns(parent: XmlNode) {
                for (child in parent.children) {
                    when (child.name) {
                        "table:table-column" -> {
                            val width = Odf.twips(properties(chain("table-column", child["table:style-name"]), "style:table-column-properties")["style:column-width"])
                                ?.takeIf { it > 0 } ?: DefaultColumn
                            repeat((child["table:number-columns-repeated"]?.toIntOrNull() ?: 1).coerceIn(1, MaxRepeat)) { if (widths.size < MaxColumns) widths.add(width) }
                        }
                        "table:table-columns", "table:table-header-columns" -> columns(child)
                    }
                }
            }
            fun rowsOf(parent: XmlNode, header: Boolean, level: Int) {
                if (level > 4) return
                for (child in parent.children) {
                    when (child.name) {
                        "table:table-row" -> {
                            val times = (child["table:number-rows-repeated"]?.toIntOrNull() ?: 1).coerceIn(1, MaxRepeat)
                            repeat(times) { if (rows.size < MaxRows) rows.add(row(child, header, carried, depth)) }
                        }
                        "table:table-header-rows" -> rowsOf(child, true, level + 1)
                        "table:table-rows", "table:table-row-group" -> rowsOf(child, header, level + 1)
                    }
                }
            }
            columns(node)
            rowsOf(node, false, 0)
            if (rows.isEmpty()) return
            val count = maxOf(widths.size, rows.maxOf { r -> r.cells.sumOf { it.gridSpan } })
            while (widths.size < count) widths.add(widths.lastOrNull() ?: DefaultColumn)
            val padded = rows.map { r ->
                val missing = count - r.cells.sumOf { it.gridSpan }
                if (missing > 0) r.copy(cells = r.cells + List(missing) { TableCell() }) else r
            }
            out.add(Table(widths.toList(), padded))
        }

        private fun row(node: XmlNode, header: Boolean, carried: HashMap<Int, IntArray>, depth: Int): TableRow {
            val cells = ArrayList<TableCell>()
            var column = 0
            var covered = 0 // nodos cubiertos por la celda anterior en esta fila
            for (child in node.children) {
                when (child.name) {
                    "table:table-cell" -> {
                        val span = (child["table:number-columns-spanned"]?.toIntOrNull() ?: 1).coerceIn(1, 64)
                        val rowSpan = (child["table:number-rows-spanned"]?.toIntOrNull() ?: 1).coerceIn(1, 1000)
                        val repeat = if (span == 1 && rowSpan == 1) (child["table:number-columns-repeated"]?.toIntOrNull() ?: 1).coerceIn(1, MaxRepeat) else 1
                        repeat(repeat) {
                            if (cells.size < MaxColumns) {
                                cells.add(cell(child, span, if (rowSpan > 1) VerticalMerge.RESTART else VerticalMerge.NONE, depth))
                                if (rowSpan > 1) carried[column] = intArrayOf(rowSpan - 1, span)
                            }
                            column += span
                        }
                        covered = span - 1
                    }
                    "table:covered-table-cell" -> {
                        if (covered > 0) {
                            covered--
                        } else {
                            val carry = carried[column]
                            if (carry != null) {
                                cells.add(TableCell(gridSpan = carry[1], verticalMerge = VerticalMerge.CONTINUE))
                                carry[0]--
                                if (carry[0] <= 0) carried.remove(column)
                                column += carry[1]
                                covered = carry[1] - 1
                            }
                        }
                    }
                }
            }
            return TableRow(cells.toList().ifEmpty { listOf(TableCell()) }, isHeader = header)
        }

        private fun cell(node: XmlNode, span: Int, merge: VerticalMerge, depth: Int): TableCell {
            val p = properties(chain("table-cell", node["table:style-name"]), "style:table-cell-properties")
            fun side(vararg keys: String): Border? = keys.firstNotNullOfOrNull { p[it] }?.let(::border)
            val all = side("fo:border")
            val top = side("fo:border-top") ?: all
            val bottom = side("fo:border-bottom") ?: all
            val start = side("fo:border-left") ?: all
            val end = side("fo:border-right") ?: all
            val blocks = ArrayList<Block>()
            readBlocks(node, blocks, depth + 1, inCell = true)
            val safe = blocks.filter { it !is Table && it !is PageBreak }.ifEmpty { listOf(Paragraph()) }
            val borders = if (all == null && top == null && bottom == null && start == null && end == null) {
                CellBorders.all(Border(BorderStyle.NONE))
            } else {
                CellBorders(top ?: Border(BorderStyle.NONE), bottom ?: Border(BorderStyle.NONE), start ?: Border(BorderStyle.NONE), end ?: Border(BorderStyle.NONE))
            }
            return TableCell(
                blocks = safe,
                gridSpan = span,
                verticalMerge = merge,
                borders = borders,
                shading = colorOf(p["fo:background-color"]),
                verticalAlign = when (p["style:vertical-align"]) {
                    "middle" -> VerticalAlign.CENTER
                    "bottom" -> VerticalAlign.BOTTOM
                    else -> VerticalAlign.TOP
                },
            )
        }

        /** «0.5pt solid #000000», «none»… */
        private fun border(value: String): Border {
            val parts = value.trim().split(' ').filter { it.isNotEmpty() }
            if (parts.isEmpty() || parts[0] == "none" || parts[0] == "hidden") return Border(BorderStyle.NONE)
            val width = Odf.twips(parts[0])?.let { (it * 8 / 20).coerceIn(1, 96) } ?: 4
            val style = when (parts.getOrNull(1)) {
                "double" -> BorderStyle.DOUBLE
                "dashed", "dotted" -> BorderStyle.DASHED
                else -> BorderStyle.SINGLE
            }
            return Border(style, width, colorOf(parts.getOrNull(2)))
        }
    }

    private const val MaxColumns = 64
    private const val MaxRows = 20_000
    private const val MaxNoteLength = 2_000
    private const val MaxLabel = 24
}
