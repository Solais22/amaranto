package com.amaranto.core.docx

import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge

/** Un comentario o una respuesta tal como se numera en el archivo. */
internal typealias CommentIds = Map<Int, List<Int>>

/**
 * Los tramos comentados del cuerpo: para cada comentario, el primer y el último tramo de texto
 * que lo llevan, contados en orden de escritura.
 */
internal class CommentRanges(blocks: List<Block>, ids: CommentIds) {
    private val starts = HashMap<Int, MutableList<Int>>()
    private val ends = HashMap<Int, MutableList<Int>>()

    init {
        val first = LinkedHashMap<Int, Int>()
        val last = HashMap<Int, Int>()
        var position = 0
        fun visit(block: Block) {
            when (block) {
                is Paragraph -> block.runs.forEach { run ->
                    for (id in run.annotations.commentIds) {
                        if (id !in ids) continue
                        first.getOrPut(id) { position }
                        last[id] = position
                    }
                    position++
                }
                is Table -> block.rows.forEach { row -> row.cells.forEach { cell -> cell.blocks.forEach(::visit) } }
                else -> Unit
            }
        }
        blocks.forEach(::visit)
        first.forEach { (id, at) -> starts.getOrPut(at) { ArrayList() }.addAll(ids.getValue(id)) }
        last.forEach { (id, at) -> ends.getOrPut(at) { ArrayList() }.addAll(ids.getValue(id)) }
    }

    fun startingAt(position: Int): List<Int> = starts[position].orEmpty()

    fun endingAt(position: Int): List<Int> = ends[position].orEmpty()
}

/** Escribe bloques en una parte. [images] devuelve la relación de una imagen, o null si no está. */
internal class BodyWriter(
    private val comments: CommentRanges?,
    private val images: (String) -> String?,
    private val nextDrawingId: () -> Int,
    /** Devuelve la relación de un enlace externo, o null si esta parte no admite enlaces. */
    private val hyperlinks: (String) -> String? = { null },
    /** Da el número de Word de una nota al pie con ese texto; null si esta parte no admite notas. */
    private val footnote: ((String) -> Int)? = null,
) {
    /** Marcador abierto en el párrafo que se escribe y números que Word pide únicos en el archivo. */
    private var openBookmark: String? = null

    /** Término de índice de los runs que se están escribiendo; su campo XE sale al terminar el tramo. */
    private var openIndexTerm: String? = null
    private var bookmarkId = 0

    /** Número del siguiente tramo de texto, en el mismo orden que [CommentRanges]. */
    private var position = 0

    /** Objetos que apartan el texto y esperan al párrafo que los sostiene. */
    private val waiting = ArrayList<Image>()

    private fun pending(): List<Image> = waiting.toList()

    /** Escribe en un párrafo propio los objetos que esperaban y no tienen párrafo detrás. */
    fun flushAnchors(xml: XmlWriter) {
        if (waiting.isEmpty()) return
        val images = pending()
        waiting.clear()
        xml.element("w:p") { images.forEach { anchored(this, it) } }
    }

    fun block(xml: XmlWriter, block: Block, sectionEnd: (XmlWriter.() -> Unit)? = null) {
        if (block is Image && block.reserve != TextReserve.NONE && canAnchor(block)) {
            waiting.add(block)
            return
        }
        if (block !is Paragraph) flushAnchors(xml)
        when (block) {
            is Paragraph -> paragraph(xml, block, sectionEnd, pending().also { waiting.clear() })
            is Table -> table(xml, block)
            is Image -> image(xml, block)
            PageBreak -> xml.element("w:p") {
                element("w:r") { element("w:br", "w:type" to "page") }
            }
        }
    }

    fun paragraph(
        xml: XmlWriter,
        paragraph: Paragraph,
        sectionEnd: (XmlWriter.() -> Unit)? = null,
        anchors: List<Image> = emptyList(),
    ) {
        val lines = paragraph.properties.dropCap
        val first = paragraph.runs.firstOrNull()
        if (lines != null && first != null && first.field == null && first.annotations == RunAnnotations() &&
            first.text.isNotEmpty() && Character.isLetterOrDigit(first.text.codePointAt(0))
        ) {
            if (anchors.isNotEmpty()) xml.element("w:p") { anchors.forEach { anchored(this, it) } }
            dropCap(xml, lines, first)
            // El resto del párrafo sigue después, ya sin la primera letra.
            val rest = first.text.substring(Character.charCount(first.text.codePointAt(0)))
            val runs = (if (rest.isEmpty()) emptyList() else listOf(first.copy(text = rest))) + paragraph.runs.drop(1)
            paragraph(xml, paragraph.copy(runs = runs, properties = paragraph.properties.copy(dropCap = null)), sectionEnd)
            return
        }
        xml.element("w:p") {
            element("w:pPr") {
                element("w:pStyle", "w:val" to paragraph.styleId)
                paragraphElements(paragraph.properties)
                val insertion = paragraph.markInsertion
                val deletion = paragraph.markDeletion
                if (insertion != null || deletion != null || paragraph.markFormat != Paragraph().markFormat) {
                    element("w:rPr") {
                        insertion?.let { revisionElement("w:ins", it) }
                        deletion?.let { revisionElement("w:del", it) }
                        charElements(paragraph.markFormat)
                    }
                }
                sectionEnd?.invoke(this)
            }
            anchors.forEach { anchored(this, it) }
            if (paragraph.properties.columnBreakBefore == true) {
                element("w:r") { element("w:br", "w:type" to "column") }
            }
            runs(this, paragraph.runs)
        }
    }

    /**
     * La letra capital de Word es un párrafo propio, con un marco de «capitular», que lleva solo la
     * primera letra; el resto del texto va en el párrafo siguiente.
     */
    private fun dropCap(xml: XmlWriter, lines: Int, first: Run) {
        val letter = first.text.substring(0, Character.charCount(first.text.codePointAt(0)))
        val body = first.format.fontSizeHalfPoints ?: DefaultHalfPoints
        // Misma proporción que usa la hoja: la mayúscula llena las líneas pedidas.
        val lineTwips = (lines * body * LineHeightRatio * 10).toInt()
        val size = (((lines - 1) * LineHeightRatio + CapHeight) / CapHeight * body).toInt()
        xml.element("w:p") {
            element("w:pPr") {
                element("w:framePr", "w:dropCap" to "drop", "w:lines" to lines, "w:wrap" to "around",
                    "w:vAnchor" to "text", "w:hAnchor" to "text")
                element("w:spacing", "w:after" to 0, "w:line" to lineTwips, "w:lineRule" to "exact")
                element("w:textAlignment", "w:val" to "baseline")
            }
            runs(this, listOf(first.copy(text = letter, format = first.format.copy(fontSizeHalfPoints = size))))
        }
    }

    /** Los tramos de un párrafo, agrupados por revisión y rodeados por sus comentarios. */
    private fun runs(xml: XmlWriter, runs: List<Run>) {
        var index = 0
        while (index < runs.size) {
            val starting = comments?.startingAt(position).orEmpty()
            starting.forEach { xml.element("w:commentRangeStart", "w:id" to it) }
            // Se agrupan los tramos seguidos de la misma revisión sin comentarios por medio.
            var end = index + 1
            var at = position
            val first = runs[index].annotations
            while (end < runs.size &&
                runs[end].annotations.insertion == first.insertion &&
                runs[end].annotations.deletion == first.deletion &&
                runs[end].annotations.link == first.link &&
                comments?.endingAt(at).orEmpty().isEmpty() &&
                comments?.startingAt(at + 1).orEmpty().isEmpty()
            ) {
                end++
                at++
            }
            val group = runs.subList(index, end)
            val deleted = first.deletion != null
            val content: XmlWriter.() -> Unit = { group.forEach { run(this, it, deleted) } }
            val inner: XmlWriter.() -> Unit = first.deletion
                ?.let { revision -> { revisionElement("w:del", revision, content) } }
                ?: content
            val insertion = first.insertion
            val wrapped: XmlWriter.() -> Unit =
                if (insertion != null) ({ revisionElement("w:ins", insertion, inner) }) else inner
            val anchor = Hyperlinks.internalTarget(first.link)
            val relation = if (anchor == null) first.link?.let(hyperlinks) else null
            when {
                anchor != null -> xml.element("w:hyperlink", "w:anchor" to bookmarkName(anchor), "w:history" to 1, content = wrapped)
                relation != null -> xml.element("w:hyperlink", "r:id" to relation, "w:history" to 1, content = wrapped)
                else -> xml.wrapped()
            }
            val ending = comments?.endingAt(at).orEmpty()
            ending.forEach { xml.element("w:commentRangeEnd", "w:id" to it) }
            ending.forEach {
                xml.element("w:r") { element("w:commentReference", "w:id" to it) }
            }
            position = at + 1
            index = end
        }
        closeIndexTerm(xml, false)
        closeBookmark(xml)
    }

    /** Escribe el campo XE del tramo que acaba de terminar: así Word lo reconoce como entrada de índice. */
    private fun closeIndexTerm(xml: XmlWriter, deleted: Boolean) {
        val term = openIndexTerm ?: return
        openIndexTerm = null
        val instruction = " XE \"${term.replace("\"", "'")}\" "
        fun piece(content: XmlWriter.() -> Unit) = xml.element("w:r", content = content)
        piece { element("w:fldChar", "w:fldCharType" to "begin") }
        piece { element(if (deleted) "w:delInstrText" else "w:instrText", "xml:space" to "preserve") { text(instruction) } }
        piece { element("w:fldChar", "w:fldCharType" to "end") }
    }

    /** Word solo admite letras, cifras y guion bajo, sin empezar por cifra, y hasta 40 caracteres. */
    private fun bookmarkName(name: String): String {
        val safe = name.map { if (it.isLetterOrDigit() || it == '_') it else '_' }.joinToString("")
        return (if (safe.firstOrNull()?.isDigit() != false) "m$safe" else safe).take(40)
    }

    private fun closeBookmark(xml: XmlWriter) {
        if (openBookmark == null) return
        xml.element("w:bookmarkEnd", "w:id" to bookmarkId)
        openBookmark = null
    }

    private fun trackBookmark(xml: XmlWriter, name: String?) {
        if (name == openBookmark) return
        closeBookmark(xml)
        if (name != null) {
            bookmarkId++
            xml.element("w:bookmarkStart", "w:id" to bookmarkId, "w:name" to bookmarkName(name))
            openBookmark = name
        }
    }

    private fun run(xml: XmlWriter, run: Run, deleted: Boolean) {
        if (run.annotations.indexTerm != openIndexTerm) {
            closeIndexTerm(xml, deleted)
            openIndexTerm = run.annotations.indexTerm
        }
        trackBookmark(xml, run.annotations.bookmark)
        val change = run.annotations.formatChange
        fun piece(content: XmlWriter.() -> Unit) {
            xml.element("w:r") {
                if (run.styleId != null || change != null || run.format != Paragraph().markFormat) {
                    element("w:rPr") {
                        charElements(run.format, run.styleId)
                        if (change != null) {
                            revisionElement("w:rPrChange", change.revision) {
                                element("w:rPr") { charElements(change.previousFormat) }
                            }
                        }
                    }
                }
                content()
            }
        }
        val noteId = if (run.field == FieldType.FOOTNOTE) run.note?.let { footnote?.invoke(it) } else null
        if (noteId != null) {
            piece { element("w:footnoteReference", "w:id" to noteId) }
        } else if (run.field == FieldType.PAGE_NUMBER || run.field == FieldType.TOTAL_PAGES || run.field == FieldType.TODAY) {
            val instruction = when (run.field) {
                FieldType.TOTAL_PAGES -> " NUMPAGES "
                FieldType.TODAY -> " DATE \\@ \"d 'de' MMMM 'de' yyyy\" "
                else -> " PAGE "
            }
            // Campo largo: a diferencia del corto, puede ir dentro de un cambio controlado.
            piece { element("w:fldChar", "w:fldCharType" to "begin") }
            piece {
                element(if (deleted) "w:delInstrText" else "w:instrText", "xml:space" to "preserve") { text(instruction) }
            }
            piece { element("w:fldChar", "w:fldCharType" to "separate") }
            piece { textContent(this, run.text, deleted) }
            piece { element("w:fldChar", "w:fldCharType" to "end") }
        } else {
            piece { textContent(this, run.text, deleted) }
        }
    }

    private fun image(xml: XmlWriter, image: Image) {
        // Una forma libre importada de Word no tiene imagen detrás: no se escribe como «[Imagen: …]».
        if (image.shape?.outline != null) {
            val id = nextDrawingId()
            xml.element("w:p") { DecorationWriter.body(this, image, id) }
            return
        }
        val relation = images(image.mediaId)
        if (relation == null) {
            // Sin los bytes de la imagen queda al menos su descripción.
            paragraph(xml, Paragraph(listOf(Run("[Imagen: ${image.altText.ifBlank { image.mediaId }}]"))))
            return
        }
        val id = nextDrawingId()
        val width = image.width.toLong() * Ooxml.EmuPerTwip
        val height = image.height.toLong() * Ooxml.EmuPerTwip
        xml.element("w:p") {
            when (image.align) {
                Alignment.CENTER -> element("w:pPr") { element("w:jc", "w:val" to "center") }
                Alignment.END -> element("w:pPr") { element("w:jc", "w:val" to "right") }
                else -> Unit
            }
            element("w:r") {
                element("w:drawing") {
                    if (image.wrap == TextWrap.INLINE) {
                        element("wp:inline", "distT" to 0, "distB" to 0, "distL" to 0, "distR" to 0) {
                            element("wp:extent", "cx" to width, "cy" to height)
                            element("wp:docPr", "id" to id, "name" to drawingName("Imagen $id", image), "descr" to image.altText)
                            graphic(this, image, relation, id, width, height)
                        }
                    } else {
                        anchor(this, image, relation, id, width, height)
                    }
                }
            }
        }
    }

    private fun canAnchor(image: Image): Boolean =
        (image.wrap == TextWrap.BEHIND || image.wrap == TextWrap.IN_FRONT) &&
            if (image.shape?.outline != null) DecorationWriter.canWriteBody(image) else images(image.mediaId) != null

    /** El dibujo anclado de un objeto que aparta el texto, como un run del párrafo abierto. */
    private fun anchored(xml: XmlWriter, image: Image) {
        val id = nextDrawingId()
        if (image.shape?.outline != null) {
            DecorationWriter.body(xml, image, id)
            return
        }
        val relation = images(image.mediaId) ?: return
        val width = image.width.toLong() * Ooxml.EmuPerTwip
        val height = image.height.toLong() * Ooxml.EmuPerTwip
        xml.element("w:r") {
            element("w:drawing") { anchor(this, image, relation, id, width, height) }
        }
    }

    private fun anchor(xml: XmlWriter, image: Image, relation: String, id: Int, width: Long, height: Long) {
        xml.element(
            "wp:anchor",
            "distT" to 0, "distB" to 0, "distL" to 114300, "distR" to 114300,
            "simplePos" to 0, "relativeHeight" to id + (image.layer + Image.MaxLayer) * LayerStep,
            "behindDoc" to if (image.wrap == TextWrap.BEHIND) 1 else 0,
            "locked" to 0, "layoutInCell" to 1, "allowOverlap" to 1,
        ) {
            element("wp:simplePos", "x" to 0, "y" to 0)
            val free = image.wrap == TextWrap.BEHIND || image.wrap == TextWrap.IN_FRONT
            val offsetX = if (free) image.offsetX.toLong() * Ooxml.EmuPerTwip else 0L
            val offsetY = if (free) image.offsetY.toLong() * Ooxml.EmuPerTwip else 0L
            element("wp:positionH", "relativeFrom" to "column") { element("wp:posOffset") { text(offsetX.toString()) } }
            element("wp:positionV", "relativeFrom" to if (image.fromPageTop) "page" else "paragraph") { element("wp:posOffset") { text(offsetY.toString()) } }
            element("wp:extent", "cx" to width, "cy" to height)
            val kind = if (image.reserve != TextReserve.NONE) TextWrap.TOP_AND_BOTTOM else image.wrap
            val wrap = "wp:" + Ooxml.Wraps.getValue(kind)
            when (kind) {
                TextWrap.SQUARE -> element(wrap, "wrapText" to "bothSides")
                TextWrap.TIGHT -> element(wrap, "wrapText" to "bothSides") {
                    element("wp:wrapPolygon", "edited" to 0) {
                        element("wp:start", "x" to 0, "y" to 0)
                        for ((x, y) in listOf(0 to 21600, 21600 to 21600, 21600 to 0, 0 to 0)) {
                            element("wp:lineTo", "x" to x, "y" to y)
                        }
                    }
                }
                else -> element(wrap)
            }
            element("wp:docPr", "id" to id, "name" to drawingName("Imagen $id", image), "descr" to image.altText)
            graphic(this, image, relation, id, width, height)
        }
    }

    private fun graphic(xml: XmlWriter, image: Image, relation: String, id: Int, width: Long, height: Long) {
        val picture = "http://schemas.openxmlformats.org/drawingml/2006/picture"
        xml.element("a:graphic") {
            element("a:graphicData", "uri" to picture) {
                element("pic:pic") {
                    element("pic:nvPicPr") {
                        element("pic:cNvPr", "id" to id, "name" to image.mediaId)
                        element("pic:cNvPicPr")
                    }
                    element("pic:blipFill") {
                        element("a:blip", "r:embed" to relation) {
                            if (image.brightness != 0 || image.contrast != 0) {
                                element("a:lum", "bright" to (image.brightness * 1000).takeIf { it != 0 }, "contrast" to (image.contrast * 1000).takeIf { it != 0 })
                            }
                            if (image.tone == ImageTone.GRAYSCALE) element("a:grayscl")
                        }
                        val crop = if (image.shape != null) Crop() else image.crop
                        element(
                            "a:srcRect",
                            "l" to cropValue(crop.left), "t" to cropValue(crop.top),
                            "r" to cropValue(crop.right), "b" to cropValue(crop.bottom),
                        )
                        element("a:stretch") { element("a:fillRect") }
                    }
                    element("pic:spPr") {
                        val rotation = image.rotationDegrees * Ooxml.AngleUnit
                        element("a:xfrm", "rot" to rotation.takeIf { it != 0 }) {
                            element("a:off", "x" to 0, "y" to 0)
                            element("a:ext", "cx" to width, "cy" to height)
                        }
                        element("a:prstGeom", "prst" to if (image.oval) "ellipse" else "rect") { element("a:avLst") }
                    }
                }
            }
        }
    }

    private fun cropValue(fraction: Float): Int? =
        Math.round(fraction * Ooxml.CropUnit).takeIf { it != 0 }

    private fun table(xml: XmlWriter, table: Table) {
        xml.element("w:tbl") {
            element("w:tblPr") {
                if (table.wrapAround && table.alignment != TableAlignment.CENTER) {
                    // Tabla flotante: Word coloca el texto a su lado.
                    element(
                        "w:tblpPr",
                        "w:leftFromText" to 180,
                        "w:rightFromText" to 180,
                        "w:vertAnchor" to "text",
                        "w:horzAnchor" to "margin",
                        "w:tblpXSpec" to if (table.alignment == TableAlignment.END) "right" else "left",
                        "w:tblpY" to 1,
                    )
                }
                element("w:tblW", "w:w" to 0, "w:type" to "auto")
                when (table.alignment) {
                    TableAlignment.START -> Unit
                    TableAlignment.CENTER -> element("w:jc", "w:val" to "center")
                    TableAlignment.END -> element("w:jc", "w:val" to "right")
                }
                element("w:tblLayout", "w:type" to "fixed")
                element("w:tblCellMar") {
                    element("w:left", "w:w" to table.cellMargin, "w:type" to "dxa")
                    element("w:right", "w:w" to table.cellMargin, "w:type" to "dxa")
                }
                if (table.altText.isNotEmpty()) element("w:tblDescription", "w:val" to table.altText)
            }
            element("w:tblGrid") {
                table.columnWidths.forEach { element("w:gridCol", "w:w" to it) }
            }
            for (row in table.rows) {
                element("w:tr") {
                    if (row.minHeight > 0 || row.isHeader) {
                        element("w:trPr") {
                            if (row.minHeight > 0) element("w:trHeight", "w:val" to row.minHeight)
                            if (row.isHeader) element("w:tblHeader")
                        }
                    }
                    row.cells.forEachIndexed { index, cell ->
                        val start = row.gridStart(index)
                        val width = table.columnWidths.subList(start, start + cell.gridSpan).sum()
                        cell(this, cell, width)
                    }
                }
            }
        }
    }

    private fun cell(xml: XmlWriter, cell: TableCell, width: Int) {
        xml.element("w:tc") {
            element("w:tcPr") {
                element("w:tcW", "w:w" to width, "w:type" to "dxa")
                if (cell.gridSpan > 1) element("w:gridSpan", "w:val" to cell.gridSpan)
                when (cell.verticalMerge) {
                    VerticalMerge.NONE -> Unit
                    VerticalMerge.RESTART -> element("w:vMerge", "w:val" to "restart")
                    VerticalMerge.CONTINUE -> element("w:vMerge")
                }
                element("w:tcBorders") {
                    border(this, "w:top", cell.borders.top)
                    border(this, "w:left", cell.borders.start)
                    border(this, "w:bottom", cell.borders.bottom)
                    border(this, "w:right", cell.borders.end)
                }
                cell.shading?.let { shading(it) }
                when (cell.verticalAlign) {
                    VerticalAlign.TOP -> Unit
                    VerticalAlign.CENTER -> element("w:vAlign", "w:val" to "center")
                    VerticalAlign.BOTTOM -> element("w:vAlign", "w:val" to "bottom")
                }
            }
            cell.blocks.forEach { block(this, it) }
        }
    }

    private fun border(xml: XmlWriter, name: String, border: Border) {
        xml.element(
            name,
            "w:val" to Ooxml.BorderStyles.getValue(border.style),
            "w:sz" to border.widthEighthPoints,
            "w:space" to 0,
            "w:color" to (border.color?.let(Ooxml::hex) ?: "auto"),
        )
    }
}

/** Texto de un tramo: las tabulaciones y los saltos de línea tienen elemento propio. */
internal fun textContent(xml: XmlWriter, text: String, deleted: Boolean = false) {
    val name = if (deleted) "w:delText" else "w:t"
    var start = 0
    fun plain(end: Int) {
        if (end > start) {
            xml.element(name, "xml:space" to "preserve") { text(text.substring(start, end)) }
        }
    }
    text.forEachIndexed { index, char ->
        if (char == '\t' || char == '\n') {
            plain(index)
            xml.element(if (char == '\t') "w:tab" else "w:br")
            start = index + 1
        }
    }
    plain(text.length)
}

/** Separación entre capas al exportar la altura relativa de un objeto suelto. */
private const val LayerStep = 1000
private const val DefaultHalfPoints = 22
private const val LineHeightRatio = 1.22f
private const val CapHeight = 0.7f
