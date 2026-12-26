package com.amaranto.core.docx

import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePoint
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.block.normalizeRuns
import com.amaranto.core.model.review.FormatChange
import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.references.Bookmarks
import com.amaranto.core.model.references.SubjectIndex
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.VerticalPosition
import kotlin.math.roundToInt

/** Lo que comparten todas las partes de un mismo archivo. */
internal class ReadContext(
    val styles: StylesResult,
    val properties: PropertyReader,
    val losses: LossReport,
    val media: MediaCollector,
    /** Comentarios principales del archivo (las respuestas cuelgan de ellos). */
    val commentIds: Set<Int>,
    /** Texto de las notas al pie del archivo, por su número en Word. */
    val footnotes: Map<Int, String> = emptyMap(),
    /** Colores del tema, para el relleno de las formas. */
    val palette: ThemePalette = ThemePalette(),
) {
    /** Comentarios que de verdad aparecen en el texto. */
    val usedComments = LinkedHashSet<Int>()

    /** Dibujos cuya posición horizontal venía medida desde la hoja. */
    val fromSheetLeft: MutableSet<Image> = java.util.Collections.newSetFromMap(java.util.IdentityHashMap())
}

/** Dónde está el contenido: cada sitio admite cosas distintas. */
internal enum class Place { BODY, CELL, SIDE }

/** Lee párrafos, tablas e imágenes de una parte: el cuerpo, un encabezado o un pie. */
internal class BodyReader(private val context: ReadContext, relationships: List<Relationship>) {

    private val relationships = relationships.associateBy { it.id }

    /** La hoja a la que pertenece lo que se lee, si es un encabezado o un pie: sus formas se colocan sobre ella. */
    var sheet: Sheet? = null

    /** El margen izquierdo de la hoja del cuerpo, en EMU; se calcula solo si una forma se mide desde el borde de la hoja. */
    var pageMargin: () -> Double = { 0.0 }
    private val openComments = LinkedHashSet<Int>()

    /** Marcadores abiertos: número de Word y nombre. El texto toma el primero que siga abierto. */
    private val openBookmarks = LinkedHashMap<String, String>()

    /** Campos abiertos. Un campo largo, como un índice, ocupa varios párrafos. */
    private val fields = ArrayList<Field>()

    private class Field(val side: Boolean = false) {
        val instruction = StringBuilder()
        var separated = false
        var look: Run? = null

        val keyword: String
            get() = instruction.trim().split(' ', '\\').first().uppercase()
        /** Campos que se reconocen y se dibujan solos: el número de página y, en encabezados y pies, el total y la fecha. */
        val isPage: Boolean get() = type != null

        val type: FieldType?
            get() = when {
                keyword == "PAGE" -> FieldType.PAGE_NUMBER
                side && keyword == "NUMPAGES" -> FieldType.TOTAL_PAGES
                side && keyword == "DATE" -> FieldType.TODAY
                else -> null
            }
    }

    /** Un cuadro de texto de Word: su contenido y el aspecto que declara (null = sin dato). */
    private class TextBoxSource(val content: XmlNode, val width: Int?, val fill: Int?, val line: Border?)

    private data class Marks(val insertion: Revision? = null, val deletion: Revision? = null, val link: String? = null)

    /** Lo que sale de un párrafo de Word: una imagen o un salto de página lo parten en varios. */
    private inner class Pieces(
        val place: Place,
        val styleId: String,
        var properties: ParagraphProperties,
        val markFormat: CharFormat,
    ) {
        val blocks = ArrayList<Block>()

        /** Lo que ya ocupan, en EMU, los grupos en línea anteriores de este párrafo: el siguiente empieza donde acaban. */
        var inlineAdvance = 0.0
        val runs = ArrayList<Run>()
        val textBoxes = ArrayList<TextBoxSource>()

        /** Si el párrafo trae un grupo de formas de Word (Amaranto nunca guarda grupos). */
        var hasGroup = false

        fun add(block: Block) {
            // Los espacios entre dibujos sueltos no parten el párrafo: seguirían en la misma línea.
            val spacing = block is Image && block.wrap.isFree() && runs.all { it.text.isBlank() && it.field == null }
            if (runs.isNotEmpty() && !spacing) flush(null, null)
            blocks.add(block)
        }

        fun flush(insertion: Revision?, deletion: Revision?) {
            blocks.add(Paragraph(normalizeRuns(runs), styleId, properties, markFormat, insertion, deletion))
            runs.clear()
        }
    }

    fun readContainer(container: XmlNode, place: Place): List<Block> {
        val nodes = Nodes.blocks(container)
        val result = ArrayList<Block>()
        for (index in nodes.indices) readNode(nodes, index, place, result)
        return result
    }

    fun readNode(nodes: List<XmlNode>, index: Int, place: Place, output: MutableList<Block>) {
        val node = nodes[index]
        when (node.name) {
            "w:p" -> if (!Nodes.isTablePadding(nodes, index)) paragraph(node, place, output)
            "w:tbl" -> when (place) {
                Place.BODY -> table(node)?.let(output::add)
                Place.CELL -> flatten(node, place, Loss.NESTED_TABLES, output)
                Place.SIDE -> flatten(node, place, Loss.HEADER_CONTENT, output)
            }
            "w:commentRangeStart" -> openComment(node)
            "w:commentRangeEnd" -> closeComment(node)
            "w:bookmarkStart" -> openBookmark(node)
            "w:bookmarkEnd" -> node["w:id"]?.let(openBookmarks::remove)
            "m:oMathPara", "m:oMath" -> {
                val pieces = Pieces(place, StyleSheet.NORMAL, ParagraphProperties(), CharFormat())
                equation(node, pieces, Marks())
                pieces.flush(null, null)
                output.addAll(pieces.blocks)
            }
        }
    }

    // --- Párrafos y texto ---

    /** Letra capital leída: el párrafo siguiente la recibe como su primera letra. */
    private class PendingDropCap(val lines: Int, val runs: List<Run>)

    private var pendingDropCap: PendingDropCap? = null

    private fun paragraph(node: XmlNode, place: Place, output: MutableList<Block>) {
        val properties = node.child("w:pPr")
        val cap = pendingDropCap.also { pendingDropCap = null }
        val frame = properties?.child("w:framePr")
        val capLines = frame?.takeIf { it["w:dropCap"] == "drop" || it["w:dropCap"] == "margin" }
            ?.let { (it["w:lines"]?.toIntOrNull() ?: DefaultDropCapLines).coerceIn(MinDropCapLines, MaxDropCapLines) }
        val styleId = properties?.value("w:pStyle")?.let { context.styles.paragraphIds[it] } ?: StyleSheet.NORMAL
        var direct = context.properties.paragraphProperties(properties)
        if (cap != null) direct = direct.copy(dropCap = cap.lines)
        // Un párrafo puede cambiar solo el nivel de la lista que le da su estilo.
        val numbering = properties?.child("w:numPr")
        val level = numbering?.value("w:ilvl")?.toIntOrNull()
        if (level != null && numbering.child("w:numId") == null) {
            context.styles.sheet.chain(styleId).firstNotNullOfOrNull { it.paragraphProperties.numbering }
                ?.let { direct = direct.copy(numbering = NumberingRef(it.numId, level.coerceIn(0, 8))) }
        }
        val mark = properties?.child("w:rPr")
        val pieces = Pieces(place, styleId, direct, context.properties.charFormat(mark))
        inline(node, pieces, Marks())
        if (capLines != null && pieces.runs.isNotEmpty()) {
            // Es la letra capital: no es un párrafo, pasa al principio del siguiente.
            pendingDropCap = PendingDropCap(capLines, pieces.runs.toList())
            return
        }
        if (cap != null) pieces.runs.addAll(0, cap.runs)
        // El número de página nunca pasa de un párrafo: si quedó abierto, se cierra aquí.
        if (fields.lastOrNull()?.isPage == true) endField(pieces, Run(""))
        if (pieces.runs.isNotEmpty() || pieces.blocks.isEmpty()) {
            pieces.flush(
                (mark?.child("w:ins") ?: mark?.child("w:moveTo"))?.let(::revision),
                (mark?.child("w:del") ?: mark?.child("w:moveFrom"))?.let(::revision),
            )
        }
        // Un párrafo que solo sostiene un grupo de formas sigue ocupando su línea en Word: se conserva vacío.
        val onlyFloating = place == Place.BODY && pieces.hasGroup && pieces.blocks.isNotEmpty() &&
            pieces.blocks.all { it is Image && it.wrap.isFree() }
        if (onlyFloating) pieces.flush(null, null)
        // Si el párrafo lleva texto, el dibujo en línea comparte renglón con él y no se le reserva otro.
        if (pieces.blocks.any { it is Paragraph && it.text.isNotBlank() }) {
            pieces.blocks.replaceAll { if (it is Image && it.reserve == TextReserve.LINE) it.copy(reserve = TextReserve.NONE) else it }
        }
        val carrier = pieces.blocks.singleOrNull() as? Paragraph
        val onlyBox = place == Place.BODY && pieces.textBoxes.isNotEmpty() && carrier != null && carrier.runs.isEmpty()
        if (!onlyBox) output.addAll(pieces.blocks)
        for (box in pieces.textBoxes) textBox(box, place, output)
    }

    private fun inline(node: XmlNode, pieces: Pieces, marks: Marks) {
        for (child in node.children) {
            when (child.name) {
                "w:r" -> run(child, pieces, marks)
                "w:hyperlink" -> {
                    // Solo se conservan los enlaces a direcciones externas y seguras; los vínculos
                    // a marcadores internos se leen como texto y se avisa.
                    val anchor = child["w:anchor"]?.takeIf { it.startsWith(Bookmarks.AutoPrefix) && it.length <= Bookmarks.MaxNameLength }
                    val target = anchor?.let { Hyperlinks.internal(it) } ?: child["r:id"]?.let { relationships[it] }?.takeIf { it.external }
                        ?.let { Hyperlinks.normalize(it.target) }
                    if (target == null) context.losses.add(Loss.LINKS)
                    inline(child, pieces, if (target != null) marks.copy(link = target) else marks)
                }
                "w:ins", "w:moveTo" -> inline(child, pieces, marks.copy(insertion = revision(child)))
                "w:del", "w:moveFrom" -> inline(child, pieces, marks.copy(deletion = revision(child)))
                "w:smartTag", "w:customXml", "w:dir", "w:bdo" -> inline(child, pieces, marks)
                "w:sdt" -> child.child("w:sdtContent")?.let { inline(it, pieces, marks) }
                "w:fldSimple" -> simpleField(child, pieces, marks)
                "w:commentRangeStart" -> openComment(child)
                "w:commentRangeEnd" -> closeComment(child)
                "w:bookmarkStart" -> openBookmark(child)
                "w:bookmarkEnd" -> child["w:id"]?.let(openBookmarks::remove)
                "m:oMath", "m:oMathPara" -> equation(child, pieces, marks)
                "mc:AlternateContent" -> Nodes.preferred(child)?.let { inline(it, pieces, marks) }
            }
        }
    }

    private fun run(node: XmlNode, pieces: Pieces, marks: Marks) {
        val properties = node.child("w:rPr")
        val format = context.properties.charFormat(properties)
        val styleId = properties?.value("w:rStyle")?.let { context.styles.characterIds[it] }
        val change = properties?.child("w:rPrChange")?.let {
            FormatChange(revision(it), context.properties.charFormat(it.child("w:rPr")))
        }
        val annotations = annotationsFor(marks, change)
        val look = Run("", format, styleId, annotations)
        val text = StringBuilder()

        fun flush() {
            if (text.isEmpty()) return
            if (!hidden()) {
                pieces.runs.add(look.copy(text = text.toString()))
            } else {
                // El número de página toma el formato de lo que Word había escrito en su lugar.
                fields.lastOrNull()?.takeIf { it.separated && it.isPage && it.look == null }?.look = look
            }
            text.setLength(0)
        }

        for (child in Nodes.runContent(node)) {
            when (child.name) {
                "w:t", "w:delText" -> text.append(child.text.replace('\n', ' ').replace('\r', ' '))
                "w:tab", "w:ptab" -> text.append('\t')
                "w:br" -> if (child["w:type"] == "page") {
                    flush()
                    if (pieces.place == Place.BODY && !hidden()) pieces.add(PageBreak)
                } else if (child["w:type"] == "column" && pieces.place == Place.BODY && text.isEmpty() && pieces.runs.isEmpty()) {
                    pieces.properties = pieces.properties.copy(columnBreakBefore = true)
                } else {
                    text.append('\n')
                }
                "w:cr" -> text.append('\n')
                "w:noBreakHyphen" -> text.append('‑')
                "w:softHyphen" -> text.append('­')
                "w:sym" -> text.append(symbol(child))
                "w:fldChar" -> {
                    flush()
                    when (child["w:fldCharType"]) {
                        "begin" -> if (fields.size < MaxOpenFields) fields.add(Field(pieces.place == Place.SIDE))
                        "separate" -> fields.lastOrNull()?.separated = true
                        "end" -> endField(pieces, look)
                    }
                }
                "w:instrText", "w:delInstrText" ->
                    fields.lastOrNull()?.takeIf { !it.separated }?.instruction?.append(child.text)
                "w:drawing" -> {
                    flush()
                    if (!hidden()) reservingDrawing(child, pieces)
                }
                "w:pict", "w:object" -> {
                    flush()
                    if (!hidden()) legacyPicture(child, pieces)
                }
                "w:footnoteReference" -> {
                    flush()
                    val note = context.footnotes[child["w:id"]?.toIntOrNull()]
                    // Solo en el cuerpo: las celdas, encabezados y pies no reservan sitio para notas.
                    if (note != null && pieces.place == Place.BODY && !hidden()) {
                        pieces.runs.add(
                            look.copy(
                                text = "0",
                                format = look.format.copy(verticalPosition = VerticalPosition.SUPERSCRIPT),
                                field = FieldType.FOOTNOTE,
                                note = note,
                            ),
                        )
                    } else {
                        context.losses.add(Loss.FOOTNOTES)
                    }
                }
                "w:endnoteReference" -> context.losses.add(Loss.FOOTNOTES)
                "w:commentReference" -> {
                    flush()
                    referenceComment(child, pieces)
                }
                "w:pgNum" -> {
                    flush()
                    if (!hidden()) pieces.runs.add(pageNumber(look))
                }
            }
        }
        flush()
    }

    private fun symbol(node: XmlNode): String {
        val code = node["w:char"]?.toIntOrNull(16) ?: return ""
        val font = node["w:font"].orEmpty()
        val symbolFont = font.startsWith("Symbol") || font.startsWith("Wingdings") || font.startsWith("Webdings")
        val shifted = if (symbolFont && code < 0x100) code + 0xF000 else code
        if (Symbols.isKnown(shifted)) return Symbols.of(shifted.toChar()).orEmpty()
        if (shifted in 0x20..0xD7FF) return shifted.toChar().toString()
        context.losses.add(Loss.FORMATTING)
        return "□"
    }

    // --- Campos ---

    /** El texto no se ve mientras se lee la instrucción de un campo o el resultado de un PAGE. */
    private fun hidden(): Boolean = fields.any { !it.separated || it.isPage }

    private fun endField(pieces: Pieces, look: Run) {
        val field = fields.removeLastOrNull() ?: return
        if (field.isPage) {
            if (!hidden()) pieces.runs.add(pageNumber(field.look ?: look, field.type))
        } else if (field.keyword == "XE") {
            indexEntry(field.instruction.toString(), pieces)
        } else {
            reportField(field.keyword)
        }
    }

    /** Un campo XE de Word marca el texto que le precede como entrada del índice analítico. */
    private fun indexEntry(instruction: String, pieces: Pieces) {
        val term = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").find(instruction)?.groupValues?.get(1)
            ?.replace(Regex("\\\\(.)"), "$1")?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
        val last = pieces.runs.lastOrNull()
        if (term.isEmpty() || term.length > SubjectIndex.MaxTerm || last == null || last.annotations.indexTerm != null) {
            context.losses.add(Loss.FIELDS)
            return
        }
        pieces.runs[pieces.runs.lastIndex] = last.copy(annotations = last.annotations.copy(indexTerm = term))
    }

    private fun simpleField(node: XmlNode, pieces: Pieces, marks: Marks) {
        val field = Field(pieces.place == Place.SIDE).apply { instruction.append(node["w:instr"].orEmpty()) }
        if (field.keyword == "XE") {
            indexEntry(field.instruction.toString(), pieces)
            return
        }
        if (!field.isPage) {
            reportField(field.keyword)
            inline(node, pieces, marks)
            return
        }
        if (hidden()) return
        val properties = node.find("w:r")?.child("w:rPr")
        val look = Run(
            text = "",
            format = context.properties.charFormat(properties),
            styleId = properties?.value("w:rStyle")?.let { context.styles.characterIds[it] },
            annotations = annotationsFor(marks, null),
        )
        pieces.runs.add(pageNumber(look, field.type))
    }

    private fun reportField(keyword: String) {
        when (keyword) {
            "" -> Unit
            "HYPERLINK" -> context.losses.add(Loss.LINKS)
            else -> context.losses.add(Loss.FIELDS)
        }
    }

    private fun pageNumber(look: Run, type: FieldType? = FieldType.PAGE_NUMBER) =
        look.copy(text = "1", field = type ?: FieldType.PAGE_NUMBER)

    private fun equation(node: XmlNode, pieces: Pieces, marks: Marks) {
        context.losses.add(Loss.EQUATIONS)
        val text = OmmlText.of(node)
        if (text.isNotEmpty()) {
            val annotations = annotationsFor(marks, null)
            pieces.runs.add(Run(text, annotations = annotations))
        }
    }

    // --- Comentarios y revisiones ---

    private fun annotationsFor(marks: Marks, change: FormatChange?) =
        RunAnnotations(marks.insertion, marks.deletion, change, openComments.toSet(), marks.link, openBookmarks.values.firstOrNull())

    /** Los marcadores ocultos de Word (su nombre empieza por «_») no se importan. */
    private fun openBookmark(node: XmlNode) {
        val id = node["w:id"] ?: return
        // Los marcadores ocultos de Word se descartan, salvo los de títulos del índice (_Toc…).
        val name = Bookmarks.cleanAny(node["w:name"].orEmpty())
            ?.takeIf { !Bookmarks.isHidden(it) || it.startsWith(Bookmarks.AutoPrefix) } ?: return
        if (openBookmarks.size < MaxOpenBookmarks) openBookmarks[id] = name
    }

    private fun openComment(node: XmlNode) {
        val id = node["w:id"]?.toIntOrNull() ?: return
        if (id !in context.commentIds) return
        openComments.add(id)
        context.usedComments.add(id)
    }

    private fun closeComment(node: XmlNode) {
        node["w:id"]?.toIntOrNull()?.let { openComments.remove(it) }
    }

    /** Un comentario sin tramo marcado se ancla al texto anterior. */
    private fun referenceComment(node: XmlNode, pieces: Pieces) {
        val id = node["w:id"]?.toIntOrNull() ?: return
        if (id !in context.commentIds || id in context.usedComments) return
        val last = pieces.runs.lastOrNull() ?: return
        val annotations = last.annotations.copy(commentIds = last.annotations.commentIds + id)
        pieces.runs[pieces.runs.lastIndex] = last.copy(annotations = annotations)
        context.usedComments.add(id)
    }

    private fun revision(node: XmlNode) = Revision(
        id = node["w:id"]?.toIntOrNull() ?: 0,
        author = node["w:author"].orEmpty(),
        dateMillis = Ooxml.millis(node["w:date"]),
    )

    // --- Cuadros de texto ---

    private fun boxFill(shape: XmlNode?): Int? =
        Ooxml.color(shape?.child("a:solidFill")?.child("a:srgbClr")?.get("val"))

    private fun boxLine(shape: XmlNode?): Border? {
        val line = shape?.child("a:ln") ?: return null
        if (line.child("a:noFill") != null) return Border(BorderStyle.NONE)
        val color = Ooxml.color(line.child("a:solidFill")?.child("a:srgbClr")?.get("val"))
        val width = line["w"]?.toLongOrNull()?.let { ((it + 794) / 1588).toInt().coerceIn(2, 96) } ?: 6
        return Border(BorderStyle.SINGLE, width, color)
    }

    /**
     * Un cuadro de texto en el cuerpo pasa a ser una tabla de una celda, que es como Amaranto los
     * dibuja y edita. En celdas y encabezados no cabe una tabla dentro: queda su texto.
     */
    private fun textBox(source: TextBoxSource, place: Place, output: MutableList<Block>) {
        if (place != Place.BODY) {
            context.losses.add(Loss.TEXT_BOXES)
            output.addAll(readContainer(source.content, place))
            return
        }
        val inside = readContainer(source.content, Place.CELL).ifEmpty { listOf(Paragraph()) }
        val line = source.line ?: Border(BorderStyle.SINGLE, 6)
        val cell = TableCell(blocks = inside, borders = CellBorders.all(line), shading = source.fill)
        val width = (source.width ?: DefaultBoxWidth).coerceIn(MinBoxWidth, MaxBoxWidth)
        output.add(
            Table(
                columnWidths = listOf(width),
                rows = listOf(TableRow(listOf(cell), minHeight = 0)),
                alignment = TableAlignment.CENTER,
            ),
        )
    }

    // --- Imágenes ---

    /** Lee un dibujo y marca los objetos sueltos que en Word apartan el texto. */
    private fun reservingDrawing(node: XmlNode, pieces: Pieces) {
        val before = pieces.blocks.size
        drawing(node, pieces)
        if (pieces.place != Place.BODY) return
        val frame = node.child("wp:inline") ?: node.child("wp:anchor") ?: return
        markReserve(frame, pieces, before)
        // Lo medido desde la hoja hay que recordarlo: en una sección con columnas cambia su origen.
        if (frame.child("wp:positionH")?.get("relativeFrom") == "page") {
            for (index in before until pieces.blocks.size) (pieces.blocks[index] as? Image)?.let(context.fromSheetLeft::add)
        }
    }

    private fun markReserve(frame: XmlNode, pieces: Pieces, before: Int) {
        val reserve = reserveOf(frame)
        if (reserve == TextReserve.NONE) return
        for (index in before until pieces.blocks.size) {
            val image = pieces.blocks[index] as? Image ?: continue
            if (image.wrap.isFree() && !image.fromPageTop) {
                pieces.blocks[index] = image.copy(reserve = reserve)
                pieces.hasGroup = true
            }
        }
    }

    private fun reserveOf(frame: XmlNode): TextReserve {
        reserveMark(frame)?.let { return it }
        if (frame.name == "wp:inline") {
            if (frame.find("wpg:wgp") != null) return TextReserve.LINE
            val preset = frame.find("wps:wsp")?.child("wps:spPr")?.child("a:prstGeom")?.get("prst")
            val isLine = preset in Connectors.Presets
            return if (frame.find("wps:wsp") != null && !isLine) TextReserve.LINE else TextReserve.NONE
        }
        val relative = frame.child("wp:positionV")?.get("relativeFrom")
        return if (frame.child("wp:wrapTopAndBottom") != null && (relative == null || relative == "paragraph" || relative == "line")) {
            TextReserve.BAND
        } else {
            TextReserve.NONE
        }
    }

    /** La marca que Amaranto deja en el nombre del dibujo, para volver a leerlo tal como estaba. */
    private fun reserveMark(frame: XmlNode): TextReserve? {
        val name = frame.child("wp:docPr")?.get("name") ?: return null
        return when {
            name.endsWith(" aparta:banda") -> TextReserve.BAND
            name.endsWith(" aparta:linea") -> TextReserve.LINE
            else -> null
        }
    }

    private fun drawing(node: XmlNode, pieces: Pieces) {
        val frame = node.child("wp:inline") ?: node.child("wp:anchor")
        if (frame == null) {
            context.losses.add(Loss.SHAPES)
            return
        }
        val group = frame.find("wpg:wgp")
        // El texto de un grupo va dentro de su forma (ver groupShapes), no en una tabla aparte.
        val box = if (group != null) null else frame.find("w:txbxContent")
        // Una forma libre con rótulo (una píldora): su texto es la etiqueta de la forma, no una tabla.
        val labelled = if (box != null && frame.name == "wp:anchor") frame.find("wps:wsp") else null
        // En un encabezado o pie, todo cuadro de texto anclado a la hoja (rótulos, títulos sobre una banda)
        // pasa a ser una forma con su texto; en el cuerpo solo las siluetas libres (píldoras).
        val onSheet = pieces.place == Place.SIDE && sheet != null
        if (labelled != null && (onSheet || labelled.child("wps:spPr")?.child("a:custGeom") != null)) {
            val extent = frame.child("wp:extent")
            val vertical = frame.child("wp:positionV")
            val (originX, originY) = origin(frame)
            val width = emu(extent?.get("cx"))?.toDouble()?.times(Ooxml.EmuPerTwip)
            val height = emu(extent?.get("cy"))?.toDouble()?.times(Ooxml.EmuPerTwip)
            val axisX = Axis(originX, 1.0)
            val axisY = Axis(originY, 1.0)
            val text = groupText(labelled, axisX, axisY, emptyList(), width, height)
            val made = groupShape(
                labelled, axisX, axisY, pieces, sheet != null || vertical?.get("relativeFrom") == "page",
                groupOf(frame.child("wp:docPr")?.get("name")), 0, anchor = frame, texts = listOfNotNull(text),
            )
            if (made != null) {
                pieces.hasGroup = true
                return
            }
            // Sin relleno ni borde: solo queda el texto, sobre la hoja y en su sitio.
            // En el cuerpo pasa lo mismo con una silueta libre: así vuelve igual tras guardar en .docx.
            if (text != null) {
                val outline = ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f))))
                if (outline != null) {
                    val image = Image(
                        mediaId = ShapeOutline.MediaId,
                        width = twips(text.box.width).coerceIn(1, MaxImageTwips),
                        height = twips(text.box.height).coerceIn(1, MaxImageTwips),
                        shape = ShapeSpec(ShapeOutline.Kind, Ooxml.opaque(0), null, 0, label = text.text, labelColor = text.color, outline = outline, labelSize = text.size, lineSizes = text.lineSizes, labelStart = text.start),
                    )
                    pieces.add(placed(text.box, image, sheet != null || vertical?.get("relativeFrom") == "page", groupOf(frame.child("wp:docPr")?.get("name")), 0, 0, TextWrap.IN_FRONT))
                    pieces.hasGroup = true
                    return
                }
            }
        }
        if (box != null) {
            val shape = frame.find("wps:spPr")
            val extent = frame.child("wp:extent")
            pieces.textBoxes.add(TextBoxSource(box, emu(extent?.get("cx")), boxFill(shape), boxLine(shape)))
        }
        // Un grupo de formas (banners, píldoras, iconos de una plantilla de currículum): cada pieza se
        // importa por separado. Su `a:blip` es de una pieza pequeña, nunca de todo el grupo.
        if (group != null) {
            pieces.hasGroup = true
            groupShapes(frame, group, pieces)
            return
        }
        val blip = frame.find("a:blip")
        if (blip == null) {
            if (box == null) looseShape(frame, pieces)
            return
        }
        if (pieces.place == Place.SIDE) {
            sidePicture(frame, blip, pieces)
            return
        }
        val extent = frame.child("wp:extent")
        val rotation = frame.find("a:xfrm")?.get("rot")?.toLongOrNull() ?: 0
        val degrees = (rotation.toDouble() / Ooxml.AngleUnit).roundToInt()
        image(
            relationId = blip["r:embed"],
            width = emu(extent?.get("cx")),
            height = emu(extent?.get("cy")),
            pieces = pieces,
        )?.let {
            if (frame.name == "wp:anchor") context.losses.add(Loss.IMAGE_POSITION)
            pieces.add(
                it.copy(
                    rotationDegrees = ((degrees % 360) + 360) % 360,
                    crop = crop(frame.find("a:srcRect")),
                    oval = frame.find("pic:spPr")?.child("a:prstGeom")?.get("prst") == "ellipse",
                    wrap = wrap(frame),
                    offsetX = if (wrap(frame).isFree()) offset(frame.child("wp:positionH")) - pageEdge(frame.child("wp:positionH")) else 0,
                    offsetY = if (wrap(frame).isFree()) offset(frame.child("wp:positionV")) else 0,
                    align = when (pieces.properties.alignment) {
                        Alignment.CENTER -> Alignment.CENTER
                        Alignment.END -> Alignment.END
                        else -> Alignment.START
                    },
                    altText = frame.child("wp:docPr")?.get("descr").orEmpty(),
                    group = groupOf(frame.child("wp:docPr")?.get("name")),
                    brightness = percent(blip.child("a:lum")?.get("bright")),
                    contrast = percent(blip.child("a:lum")?.get("contrast")),
                    tone = if (blip.child("a:grayscl") != null) ImageTone.GRAYSCALE else ImageTone.NORMAL,
                ),
            )
        }
    }

    // --- Grupos de formas ---

    /** Una forma de Word que está sola, sin grupo ni texto: se coloca como una pieza suelta de un grupo de una pieza. */
    private fun looseShape(frame: XmlNode, pieces: Pieces) {
        val shape = frame.find("wps:wsp")
        if (shape != null && frame.name == "wp:inline" && pieces.place != Place.SIDE && inlineLine(frame, shape, pieces)) return
        if (shape != null && frame.name == "wp:inline" && pieces.place == Place.BODY) {
            // Una forma en la línea del texto (un círculo, un marco) se coloca suelta donde empieza su párrafo.
            val made = groupShape(shape, Axis(0.0, 1.0), Axis(0.0, 1.0), pieces, false, groupOf(frame.child("wp:docPr")?.get("name")), 0, anchor = frame)
            if (made != null) {
                pieces.hasGroup = true
                return
            }
        }
        if (shape == null || frame.name != "wp:anchor" || (pieces.place == Place.SIDE && sheet == null)) {
            context.losses.add(Loss.SHAPES)
            return
        }
        val vertical = frame.child("wp:positionV")
        val (originX, originY) = origin(frame)
        val made = groupShape(
            shape, Axis(originX, 1.0), Axis(originY, 1.0), pieces,
            sheet != null || vertical?.get("relativeFrom") == "page", groupOf(frame.child("wp:docPr")?.get("name")), 0, anchor = frame,
        )
        if (made == null) context.losses.add(Loss.SHAPES)
    }

    /**
     * Una línea o conector dibujado en la línea del texto (las rayas que separan las secciones de una plantilla).
     * Se importa como una barra del grosor de la línea, suelta dentro de su párrafo, que se conserva con su altura.
     * Devuelve false si no es una línea.
     */
    private fun inlineLine(frame: XmlNode, shape: XmlNode, pieces: Pieces): Boolean {
        val properties = shape.child("wps:spPr") ?: return false
        val preset = properties.child("a:prstGeom")?.get("prst")
        if (preset != "line" && preset != "straightConnector1") return false
        // Con punta de flecha se traza como conector, no como una barra.
        if (Connectors.hasHeads(properties.child("a:ln"))) return false
        val line = properties.child("a:ln") ?: return false
        if (line.child("a:noFill") != null) return false
        val color = context.palette.colorOf(line.child("a:solidFill")) ?: Ooxml.opaque(0)
        val extent = frame.child("wp:extent")
        val length = emu(extent?.get("cx")) ?: return false
        // El grosor es `w` en EMU; una línea de cero se dibuja como una raya fina.
        val thickness = (line["w"]?.toDoubleOrNull()?.let { twips(it) } ?: MinLineThickness).coerceAtLeast(MinLineThickness)
        val bar = ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f)))) ?: return false
        pieces.hasGroup = true
        pieces.add(
            Image(
                mediaId = ShapeOutline.MediaId,
                width = length.coerceIn(1, MaxImageTwips),
                height = thickness,
                wrap = TextWrap.BEHIND,
                shape = ShapeSpec(ShapeOutline.Kind, color, color, 0, outline = bar),
                offsetX = 0,
                offsetY = InlineLineTop,
                group = groupOf(frame.child("wp:docPr")?.get("name")),
            ),
        )
        return true
    }

    /**
     * Donde queda la esquina de arriba a la izquierda de un dibujo anclado, en EMU. En el cuerpo es el
     * desplazamiento que pide; en un encabezado o pie, la posición sobre la hoja (alineada o con desplazamiento).
     */
    private fun origin(frame: XmlNode): Pair<Double, Double> {
        val horizontal = frame.child("wp:positionH")
        val vertical = frame.child("wp:positionV")
        fun offset(position: XmlNode?) = position?.child("wp:posOffset")?.text?.trim()?.toDoubleOrNull()
        val page = sheet ?: run {
            // En el cuerpo el desplazamiento cuenta desde el margen; si Word lo midió desde el borde de la hoja, se resta el margen.
            val fromEdge = if (horizontal?.get("relativeFrom") == "page") pageMargin() else 0.0
            return ((offset(horizontal) ?: 0.0) - fromEdge) to (offset(vertical) ?: 0.0)
        }
        val extent = frame.child("wp:extent")
        val width = extent?.get("cx")?.toDoubleOrNull() ?: 0.0
        val height = extent?.get("cy")?.toDoubleOrNull() ?: 0.0
        return Anchoring.start(
            horizontal?.get("relativeFrom"), horizontal?.child("wp:align")?.text?.trim(), offset(horizontal), width,
            page.width, page.left, page.right,
        ) to Anchoring.start(
            vertical?.get("relativeFrom"), vertical?.child("wp:align")?.text?.trim(), offset(vertical), height,
            // Lo que se mide desde el párrafo del encabezado o pie parte de donde ese párrafo empieza en la hoja.
            page.height, if (vertical?.get("relativeFrom") in ParagraphRelative) page.paragraphTop else page.top, page.bottom,
        )
    }

    private fun groupShapes(frame: XmlNode, group: XmlNode, pieces: Pieces) {
        if (pieces.place == Place.SIDE && sheet == null) {
            context.losses.add(Loss.HEADER_CONTENT)
            return
        }
        val vertical = frame.child("wp:positionV")
        val fromPage = sheet != null || vertical?.get("relativeFrom") == "page"
        val groupId = groupOf(frame.child("wp:docPr")?.get("name"))
        var (originX, originY) = origin(frame)
        // Un grupo en la línea del texto empieza donde empieza su párrafo, con la sangría que tenga.
        if (frame.name == "wp:inline") {
            originX += (pieces.properties.indentStart ?: 0).toDouble() * Ooxml.EmuPerTwip + pieces.inlineAdvance
            pieces.inlineAdvance += frame.child("wp:extent")?.get("cx")?.toDoubleOrNull() ?: 0.0
        }
        var index = 0
        // Los cuadros de texto del grupo: su texto se pone como rótulo de la forma que los contiene.
        val texts = ArrayList<GroupText>()
        var collecting = true

        fun walk(node: XmlNode, parentX: Axis, parentY: Axis, turns: List<GroupTurn>) {
            val transform = node.child("wpg:grpSpPr")?.child("a:xfrm")
            fun number(parent: String, attribute: String) =
                transform?.child(parent)?.get(attribute)?.toDoubleOrNull() ?: 0.0
            // Un grupo girado entero gira cada pieza sobre el centro del grupo.
            val turn = OutlineTracer.rotationOf(transform)
            val inner = if (turn == 0) turns else turns + GroupTurn(
                parentX.at(number("a:off", "x")) + parentX.length(number("a:ext", "cx")) / 2,
                parentY.at(number("a:off", "y")) + parentY.length(number("a:ext", "cy")) / 2,
                turn,
            )
            val x = parentX.inside(number("a:off", "x"), number("a:chOff", "x"), number("a:ext", "cx"), number("a:chExt", "cx"))
            val y = parentY.inside(number("a:off", "y"), number("a:chOff", "y"), number("a:ext", "cy"), number("a:chExt", "cy"))
            for (child in node.children) {
                if (collecting) {
                    when (child.name) {
                        "wpg:grpSp" -> walk(child, x, y, inner)
                        "wps:wsp" -> groupText(child, x, y, inner)?.also(texts::add)
                    }
                    continue
                }
                when (child.name) {
                    "wpg:grpSp" -> walk(child, x, y, inner)
                    "wps:wsp" -> groupShape(child, x, y, pieces, fromPage, groupId, index, turns = inner, texts = texts)?.also { index++ }
                    "pic:pic" -> groupPicture(child, x, y, pieces, fromPage, groupId, index, inner)?.also { index++ }
                }
            }
        }
        walk(group, Axis(originX, 1.0), Axis(originY, 1.0), emptyList())
        collecting = false
        walk(group, Axis(originX, 1.0), Axis(originY, 1.0), emptyList())
        // El texto que ninguna forma contiene queda en su sitio como una forma sin relleno ni borde.
        for (text in texts.filter { !it.used }) {
            val rect = ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f)))) ?: continue
            val image = Image(
                mediaId = ShapeOutline.MediaId,
                width = twips(text.box.width).coerceIn(1, MaxImageTwips),
                height = twips(text.box.height).coerceIn(1, MaxImageTwips),
                shape = ShapeSpec(ShapeOutline.Kind, Ooxml.opaque(0), null, 0, label = text.text, labelColor = text.color, outline = rect, labelSize = text.size, lineSizes = text.lineSizes, labelStart = text.start),
            )
            val (box, degrees) = GroupTurn.apply(text.box, 0, text.turns)
            pieces.add(placed(box, image, fromPage, groupId, index, degrees, TextWrap.IN_FRONT))
            index++
        }
    }

    /** El texto de un cuadro de texto de un grupo, con la caja que ocupa en la hoja. */
    private class GroupText(val box: Box, val text: String, val color: Int?, val turns: List<GroupTurn>, val size: Int?, val lineSizes: List<Int>, val start: Boolean) {
        var used = false
    }

    private fun groupText(shape: XmlNode, x: Axis, y: Axis, turns: List<GroupTurn>, width: Double? = null, height: Double? = null): GroupText? {
        val content = shape.child("wps:txbx")?.child("w:txbxContent") ?: return null
        val paragraphs = content.all("w:p").map { p -> p.all("w:r").joinToString("") { r -> r.all("w:t").joinToString("") { it.text.orEmpty() } } }
        val text = paragraphs.filter { it.isNotBlank() }.joinToString("\n") { it.trim() }.take(ShapeSpec.MaxLabel)
        if (text.isEmpty()) return null
        val color = content.find("w:color")?.get("w:val")?.let { Ooxml.color(it) }
        val box = Box.of(shape.child("wps:spPr")?.child("a:xfrm"), x, y, width, height) ?: return null
        val size = content.find("w:sz")?.get("w:val")?.toIntOrNull()?.coerceIn(2, 400)
        val written = content.all("w:p")
        val sizes = written.filter { paragraph -> paragraph.find("w:t") != null }
            .map { it.find("w:r")?.find("w:sz")?.get("w:val")?.toIntOrNull()?.coerceIn(2, 400) ?: size ?: 22 }
        val lineSizes = if (sizes.size == text.count { it == '\n' } + 1 && sizes.distinct().size > 1) sizes else emptyList()
        val start = written.firstOrNull { it.find("w:t") != null }?.child("w:pPr")?.child("w:jc")?.get("w:val") in listOf("left", "start")
        return GroupText(box, text, color, turns, size, lineSizes, start)
    }

    private fun twips(emus: Double): Int = (emus / Ooxml.EmuPerTwip).roundToInt()

    /** Coloca una pieza de un dibujo; ver [placeShape]. */
    private fun placed(box: Box, base: Image, fromPage: Boolean, groupId: Int, index: Int, degrees: Int = 0, wrap: TextWrap = TextWrap.BEHIND): Image =
        placeShape(box, base, fromPage, groupId, index, degrees, wrap)

    private fun groupShape(
        shape: XmlNode, x: Axis, y: Axis, pieces: Pieces, fromPage: Boolean, groupId: Int, index: Int,
        anchor: XmlNode? = null, turns: List<GroupTurn> = emptyList(), texts: List<GroupText> = emptyList(),
    ): Image? {
        val properties = shape.child("wps:spPr") ?: return null
        val transform = properties.child("a:xfrm")
        val size = anchor?.child("wp:extent")
        val preset = properties.child("a:prstGeom")?.get("prst")
        if (preset in Connectors.Presets) {
            val line = properties.child("a:ln")
            if (line?.child("a:noFill") != null) return null
            val color = context.palette.colorOf(line?.child("a:solidFill"))
                ?: context.palette.colorOf(shape.child("wps:style")?.child("a:lnRef")) ?: Ooxml.opaque(0)
            val (area, outline) = Connectors.trace(
                properties, x, y, size?.get("cx")?.toDoubleOrNull(), size?.get("cy")?.toDoubleOrNull(), turns,
            ) ?: return null
            val image = Image(
                mediaId = ShapeOutline.MediaId,
                width = twips(area.width).coerceIn(1, MaxImageTwips),
                height = twips(area.height).coerceIn(1, MaxImageTwips),
                shape = ShapeSpec(ShapeOutline.Kind, color, color, 0, outline = outline),
            )
            val wrap = if (anchor == null || anchor["behindDoc"] in listOf("1", "true")) TextWrap.BEHIND else TextWrap.IN_FRONT
            return placed(area, image, fromPage, groupId, index, 0, wrap).also { pieces.add(it) }
        }
        val box = Box.of(transform, x, y, size?.get("cx")?.toDoubleOrNull(), size?.get("cy")?.toDoubleOrNull()) ?: return null
        val (placedBox, degrees) = GroupTurn.apply(box, OutlineTracer.rotationOf(transform), turns)
        val flipH = transform?.get("flipH") in listOf("1", "true")
        val flipV = transform?.get("flipV") in listOf("1", "true")

        val fill = when {
            properties.child("a:noFill") != null -> null
            properties.child("a:solidFill") != null -> context.palette.colorOf(properties.child("a:solidFill"))
            properties.child("a:gradFill") != null -> context.palette.colorOf(properties.child("a:gradFill")?.find("a:gs"))
            else -> context.palette.colorOf(shape.child("wps:style")?.child("a:fillRef"))
        }
        val line = properties.child("a:ln")
        val stroke = if (line == null || line.child("a:noFill") != null) null else context.palette.colorOf(line.child("a:solidFill"))
        if (fill == null && stroke == null) return null

        val custom = properties.child("a:custGeom")
        val outline = when {
            custom != null -> OutlineTracer.outline(custom, box.width, box.height, flipH, flipV) { context.losses.add(Loss.SHAPES) }
            preset == "rect" -> ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f))))
            else -> null
        }
        val kind = when {
            outline != null -> ShapeOutline.Kind
            preset == "ellipse" -> "OVAL"
            preset == "roundRect" -> "ROUNDED"
            preset == "triangle" -> "TRIANGLE"
            preset == "frame" -> "FRAME"
            preset in WordPresets.Extra -> WordPresets.kind(preset!!, flipH, flipV)
            else -> {
                context.losses.add(Loss.SHAPES)
                return null
            }
        }
        // El primer texto del grupo cuyo centro cae dentro de esta forma con relleno se escribe en ella.
        val owned = if (fill == null) null else texts.firstOrNull {
            !it.used && it.box.left + it.box.width / 2 in box.left..(box.left + box.width) &&
                it.box.top + it.box.height / 2 in box.top..(box.top + box.height)
        }?.also { it.used = true }
        val spec = ShapeSpec(
            kind = kind,
            label = owned?.text.orEmpty(),
            labelColor = owned?.color,
            labelSize = owned?.size,
            lineSizes = owned?.lineSizes.orEmpty(),
            // El nombre que se mete en una forma con relleno va centrado, como se ve en Word.
            stroke = stroke ?: fill ?: Ooxml.opaque(0),
            fill = fill,
            strokeWidth = if (stroke == null) 0 else {
                val emu = line?.get("w")?.toDoubleOrNull() ?: WordLineEmu
                (emu / DecorationWriter.StrokeEmu).roundToInt().coerceIn(1, ShapeSpec.MaxStroke)
            },
            outline = outline,
            // El grosor de un marco (`adj1`) son cienmilésimas del lado corto.
            adjust = if (kind == "FRAME") frameThickness(properties.child("a:prstGeom")) else null,
        )
        val image = Image(
            mediaId = ShapeOutline.MediaId,
            width = twips(box.width).coerceIn(1, MaxImageTwips),
            height = twips(box.height).coerceIn(1, MaxImageTwips),
            shape = spec,
        )
        val wrap = if (anchor == null || anchor["behindDoc"] in listOf("1", "true")) TextWrap.BEHIND else TextWrap.IN_FRONT
        return placed(placedBox, image, fromPage, groupId, index, degrees, wrap).also { pieces.add(it) }
    }

    private fun frameThickness(geometry: XmlNode?): Float? {
        val guide = geometry?.child("a:avLst")?.all("a:gd")?.firstOrNull { it["name"] == "adj1" } ?: return null
        val value = guide["fmla"]?.removePrefix("val")?.trim()?.toFloatOrNull() ?: return null
        return (value / 100_000f).coerceIn(0f, 1f)
    }

    /**
     * Un logotipo o imagen de un encabezado o pie. Se coloca sobre la hoja como un adorno de página: si está
     * anclado, donde lo puso Word; si va en la línea del texto, arriba y según la alineación del párrafo.
     */
    private fun sidePicture(frame: XmlNode, blip: XmlNode, pieces: Pieces) {
        val page = sheet
        val image = image(
            relationId = blip["r:embed"],
            width = emu(frame.child("wp:extent")?.get("cx")),
            height = emu(frame.child("wp:extent")?.get("cy")),
            pieces = pieces,
            onSheet = true,
        )
        if (page == null || image == null) {
            if (page == null) context.losses.add(Loss.HEADER_CONTENT)
            return
        }
        val anchored = frame.name == "wp:anchor"
        val (left, top) = if (anchored) {
            val (x, y) = origin(frame)
            twips(x) to twips(y)
        } else {
            val sheetWidth = twips(page.width)
            when (pieces.properties.alignment) {
                Alignment.CENTER -> (sheetWidth - image.width) / 2
                Alignment.END -> sheetWidth - twips(page.right) - image.width
                else -> twips(page.left)
            } to twips(page.paragraphTop)
        }
        val rotation = ((frame.find("a:xfrm")?.get("rot")?.toLongOrNull() ?: 0) / Ooxml.AngleUnit.toDouble()).roundToInt()
        pieces.add(
            image.copy(
                rotationDegrees = ((rotation % 360) + 360) % 360,
                crop = crop(frame.find("a:srcRect")),
                oval = frame.find("pic:spPr")?.child("a:prstGeom")?.get("prst") == "ellipse",
                wrap = if (anchored && frame["behindDoc"] !in listOf("1", "true")) TextWrap.IN_FRONT else TextWrap.BEHIND,
                altText = frame.child("wp:docPr")?.get("descr").orEmpty(),
                offsetX = left.coerceIn(-20000, 20000),
                offsetY = top.coerceIn(-20000, 20000),
                fromPageTop = true,
                brightness = percent(blip.child("a:lum")?.get("bright")),
                contrast = percent(blip.child("a:lum")?.get("contrast")),
                tone = if (blip.child("a:grayscl") != null) ImageTone.GRAYSCALE else ImageTone.NORMAL,
            ),
        )
    }

    /** Un icono o imagen suelta dentro de un grupo. */
    private fun groupPicture(picture: XmlNode, x: Axis, y: Axis, pieces: Pieces, fromPage: Boolean, groupId: Int, index: Int, turns: List<GroupTurn> = emptyList()): Image? {
        val transform = picture.child("pic:spPr")?.child("a:xfrm")
        val box = Box.of(transform, x, y) ?: return null
        val blip = picture.find("a:blip") ?: return null
        val image = image(
            relationId = blip["r:embed"],
            width = twips(box.width).coerceIn(1, MaxImageTwips),
            height = twips(box.height).coerceIn(1, MaxImageTwips),
            pieces = pieces,
            onSheet = true,
        ) ?: return null
        val oval = picture.child("pic:spPr")?.child("a:prstGeom")?.get("prst") == "ellipse"
        val (placedBox, degrees) = GroupTurn.apply(box, OutlineTracer.rotationOf(transform), turns)
        return placed(placedBox, image.copy(oval = oval), fromPage, groupId, index, degrees).also { pieces.add(it) }
    }

    /** Imágenes de documentos antiguos (VML) y la vista previa de objetos incrustados. */
    private fun legacyPicture(node: XmlNode, pieces: Pieces) {
        // Texto en diagonal (marca de agua): se lee aparte, desde el encabezado.
        if (node.find("v:textpath") != null) return
        // En encabezados y pies, las formas VML (marcos, pestañas, bandas) se importan como adornos de página.
        val page = sheet
        if (page != null && pieces.place == Place.SIDE && node.find("v:imagedata") == null) {
            val drawn = VmlShapes(page) { context.losses.add(Loss.SHAPES) }.read(node)
            drawn.forEach(pieces::add)
        }
        val box = node.find("w:txbxContent")?.takeIf(::hasText)
        if (box != null) pieces.textBoxes.add(TextBoxSource(box, null, null, null))
        val data = node.find("v:imagedata")
        if (data == null) {
            if (box == null && !(page != null && pieces.place == Place.SIDE)) context.losses.add(Loss.SHAPES)
            return
        }
        if (node.name == "w:object") context.losses.add(Loss.SHAPES)
        val style = (node.find("v:shape") ?: node.find("v:rect"))?.get("style").orEmpty()
        val sizes = style.split(';').associate {
            it.substringBefore(':').trim() to it.substringAfter(':', "").trim()
        }
        image(
            relationId = data["r:id"],
            width = Ooxml.twips(sizes["width"]?.takeIf { it.endsWith("t") || it.endsWith("n") || it.endsWith("m") }),
            height = Ooxml.twips(sizes["height"]?.takeIf { it.endsWith("t") || it.endsWith("n") || it.endsWith("m") }),
            pieces = pieces,
        )?.let(pieces::add)
    }

    private fun image(relationId: String?, width: Int?, height: Int?, pieces: Pieces, onSheet: Boolean = false): Image? {
        // En un encabezado o pie solo caben las imágenes que se colocan sobre la hoja (logotipos y adornos).
        if (pieces.place == Place.SIDE && !(onSheet && sheet != null)) {
            context.losses.add(Loss.HEADER_CONTENT)
            return null
        }
        val relation = relationships[relationId]?.takeIf { !it.external }
        val mediaId = relation?.let { context.media.add(it.target) }
        if (mediaId == null) {
            context.losses.add(Loss.SHAPES)
            return null
        }
        return Image(
            mediaId = mediaId,
            width = (width ?: 2880).coerceIn(1, MaxImageTwips),
            height = (height ?: 2160).coerceIn(1, MaxImageTwips),
        )
    }


    private fun emu(word: String?): Int? = word?.toLongOrNull()
        ?.let { ((it + Ooxml.EmuPerTwip / 2) / Ooxml.EmuPerTwip).coerceIn(1L, MaxImageTwips.toLong()).toInt() }

    /** Si un cuadro de texto trae alguna letra (los de los adornos suelen venir vacíos). */
    private fun hasText(box: XmlNode): Boolean {
        fun walk(node: XmlNode): Boolean = (node.name == "w:t" && node.text.isNotBlank()) || node.children.any(::walk)
        return walk(box)
    }

    private fun TextWrap.isFree() = this == TextWrap.BEHIND || this == TextWrap.IN_FRONT

    /** Desplazamiento (`wp:posOffset`, en EMU) de una posición, en twips; 0 si no hay. */
    /** Lo que hay que restar a un desplazamiento horizontal medido desde el borde de la hoja para contarlo desde el margen (en el cuerpo). */
    private fun pageEdge(position: XmlNode?): Int =
        if (sheet == null && position?.get("relativeFrom") == "page") twips(pageMargin()) else 0

    private fun offset(position: XmlNode?): Int {
        val emus = position?.child("wp:posOffset")?.text?.trim()?.toLongOrNull() ?: return 0
        return (emus / Ooxml.EmuPerTwip).coerceIn(-20000L, 20000L).toInt()
    }

    /** Porcentaje de DrawingML (milésimas de por ciento) a -100..100. */
    private fun percent(value: String?): Int = ((value?.toLongOrNull() ?: 0L) / 1000).toInt().coerceIn(-100, 100)

    private fun crop(node: XmlNode?): Crop {
        if (node == null) return Crop()
        fun side(name: String) = ((node[name]?.toIntOrNull() ?: 0) / Ooxml.CropUnit).coerceAtLeast(0f)
        val left = side("l")
        val top = side("t")
        val right = side("r")
        val bottom = side("b")
        return if (left + right < 1f && top + bottom < 1f) Crop(left, top, right, bottom) else Crop()
    }

    private fun wrap(frame: XmlNode): TextWrap = when {
        frame.name == "wp:inline" -> TextWrap.INLINE
        // Un objeto de Amaranto que aparta el texto sigue siendo suelto.
        reserveMark(frame) != null -> if (frame["behindDoc"] in listOf("1", "true")) TextWrap.BEHIND else TextWrap.IN_FRONT
        frame.child("wp:wrapSquare") != null -> TextWrap.SQUARE
        frame.child("wp:wrapTight") != null || frame.child("wp:wrapThrough") != null -> TextWrap.TIGHT
        frame.child("wp:wrapTopAndBottom") != null -> TextWrap.TOP_AND_BOTTOM
        frame["behindDoc"] in listOf("1", "true") -> TextWrap.BEHIND
        else -> TextWrap.IN_FRONT
    }

    // --- Tablas ---

    /** El texto de una tabla que no puede existir aquí, párrafo a párrafo. */
    private fun flatten(table: XmlNode, place: Place, loss: Loss, output: MutableList<Block>) {
        context.losses.add(loss)
        for (row in Nodes.blocks(table).filter { it.name == "w:tr" }) {
            val cells = Nodes.blocks(row).filter { it.name == "w:tc" }.map { readContainer(it, place) }
            if (loss == Loss.NESTED_TABLES) {
                // Cada fila queda como una línea, con las celdas separadas por «|».
                val line = cells.map { blocks -> blocks.filterIsInstance<Paragraph>().joinToString(" ") { it.text }.trim() }
                    .filter { it.isNotEmpty() }.joinToString(" | ")
                if (line.isNotEmpty()) output.add(Paragraph(listOf(Run(line))))
                cells.forEach { blocks -> output.addAll(blocks.filter { it !is Paragraph }) }
            } else {
                cells.forEach(output::addAll)
            }
        }
    }

    private class RawCell(val node: XmlNode, var span: Int, val merge: VerticalMerge)

    private fun groupOf(name: String?): Int =
        name?.let { Regex(""" grupo:(\d{1,6})(?: aparta:\w+)?$""").find(it) }?.groupValues?.get(1)?.toIntOrNull() ?: 0

    private fun table(node: XmlNode): Table? {
        val properties = node.child("w:tblPr")
        val chain = context.styles.tableChain(properties?.value("w:tblStyle"))
        val borders = HashMap<String, XmlNode>()
        chain.asReversed().forEach { borders.putAll(it.borders) }
        properties?.child("w:tblBorders")?.children?.forEach { borders[it.name] = it }
        val styleParagraph = chain.fold(ParagraphProperties()) { result, style -> result.over(style.paragraph) }

        val rows = Nodes.blocks(node).filter { it.name == "w:tr" }
        if (rows.isEmpty()) return null
        val cells = rows.map(::rawCells)
        val skips = rows.map { row ->
            val settings = row.child("w:trPr")
            val before = settings?.value("w:gridBefore")?.toIntOrNull() ?: 0
            val after = settings?.value("w:gridAfter")?.toIntOrNull() ?: 0
            before.coerceIn(0, MaxColumns) to after.coerceIn(0, MaxColumns)
        }
        val columns = rows.indices.maxOf { skips[it].first + cells[it].sumOf { cell -> cell.span } + skips[it].second }
        if (columns > MaxColumns) throw DocxException("Una tabla tiene demasiadas columnas")
        if (columns == 0) return null
        val grid = node.child("w:tblGrid")?.all("w:gridCol").orEmpty().map { Ooxml.twips(it["w:w"]) }
        val widths = List(columns) { column -> grid.getOrNull(column)?.takeIf { it > 0 } ?: 1440 }

        val result = ArrayList<TableRow>(rows.size)
        rows.forEachIndexed { r, row ->
            val line = ArrayList<TableCell>()
            var column = 0
            fun skip(span: Int) {
                if (span <= 0) return
                line.add(TableCell(gridSpan = span, borders = CellBorders.all(Border(BorderStyle.NONE))))
                column += span
            }
            skip(skips[r].first)
            for (raw in cells[r]) {
                val settings = raw.node.child("w:tcPr")
                val own = settings?.child("w:tcBorders")
                fun edge(names: List<String>, outer: Boolean, inner: String): Border {
                    val direct = names.firstNotNullOfOrNull { own?.child("w:$it") }
                    val inherited = if (outer) names.firstNotNullOfOrNull { borders["w:$it"] } else borders["w:$inner"]
                    return border(direct ?: inherited)
                }
                var merge = raw.merge
                // Una continuación sin celda de origen empieza su propia combinación.
                if (merge == VerticalMerge.CONTINUE) {
                    val above = result.lastOrNull()?.cellMatching(column, raw.span)
                    if (above == null || above.verticalMerge == VerticalMerge.NONE) merge = VerticalMerge.RESTART
                }
                val content = readContainer(raw.node, Place.CELL)
                    .filter { it != PageBreak && it !is Table }
                    .map { if (it is Paragraph) withTableDefaults(it, styleParagraph) else it }
                line.add(
                    TableCell(
                        blocks = content.ifEmpty { listOf(Paragraph()) },
                        gridSpan = raw.span,
                        verticalMerge = merge,
                        borders = CellBorders(
                            top = edge(listOf("top"), r == 0, "insideH"),
                            bottom = edge(listOf("bottom"), r == rows.lastIndex, "insideH"),
                            start = edge(listOf("start", "left"), column == 0, "insideV"),
                            end = edge(listOf("end", "right"), column + raw.span == columns, "insideV"),
                        ),
                        shading = Ooxml.color(settings?.child("w:shd")?.get("w:fill")),
                        verticalAlign = when (settings?.value("w:vAlign")) {
                            "center" -> VerticalAlign.CENTER
                            "bottom" -> VerticalAlign.BOTTOM
                            else -> VerticalAlign.TOP
                        },
                    ),
                )
                column += raw.span
            }
            skip(columns - column)
            val settings = row.child("w:trPr")
            result.add(
                TableRow(
                    cells = line,
                    isHeader = Ooxml.toggle(settings?.child("w:tblHeader")) == true,
                    minHeight = Ooxml.twips(settings?.value("w:trHeight"))?.coerceIn(0, MaxImageTwips) ?: 0,
                ),
            )
        }
        val floating = properties?.child("w:tblpPr")
        val side = floating?.get("w:tblpXSpec")
        val alignment = when (properties?.value("w:jc") ?: side) {
            "center" -> TableAlignment.CENTER
            "right", "end" -> TableAlignment.END
            else -> TableAlignment.START
        }
        val wraps = floating != null && alignment != TableAlignment.CENTER
        val margins = properties?.child("w:tblCellMar")
        val margin = (margins?.child("w:left") ?: margins?.child("w:start"))
            ?.let { Ooxml.twips(it["w:w"]) }
            ?.coerceIn(0, Table.MaxCellMargin) ?: Table.DefaultCellMargin
        return Table(
            widths, result, alignment,
            wrapAround = wraps,
            altText = properties?.value("w:tblDescription").orEmpty(),
            cellMargin = margin,
        )
    }

    private fun rawCells(row: XmlNode): List<RawCell> {
        val result = ArrayList<RawCell>()
        for (cell in Nodes.blocks(row).filter { it.name == "w:tc" }) {
            val settings = cell.child("w:tcPr")
            val span = (settings?.value("w:gridSpan")?.toIntOrNull() ?: 1).coerceIn(1, MaxColumns)
            val horizontal = settings?.child("w:hMerge")
            val previous = result.lastOrNull()
            // La combinación horizontal antigua equivale a una celda que ocupa varias columnas.
            if (horizontal != null && horizontal["w:val"] != "restart" && previous != null) {
                previous.span = (previous.span + span).coerceAtMost(MaxColumns)
                continue
            }
            val vertical = settings?.child("w:vMerge")
            val merge = when {
                vertical == null -> VerticalMerge.NONE
                vertical["w:val"] == "restart" -> VerticalMerge.RESTART
                else -> VerticalMerge.CONTINUE
            }
            result.add(RawCell(cell, span, merge))
        }
        return result
    }

    private fun border(node: XmlNode?): Border {
        if (node == null) return Border(BorderStyle.NONE)
        return Border(
            style = Ooxml.borderStyle(node["w:val"]),
            widthEighthPoints = node["w:sz"]?.toIntOrNull()?.coerceIn(0, 96) ?: 4,
            color = Ooxml.color(node["w:color"]),
        )
    }

    /** El estilo de la tabla cede ante el estilo del párrafo, pero gana a los valores generales. */
    private fun withTableDefaults(paragraph: Paragraph, table: ParagraphProperties): Paragraph {
        val style = context.styles.sheet.chain(paragraph.styleId)
            .fold(ParagraphProperties()) { result, item -> result.over(item.paragraphProperties) }
        val own = paragraph.properties
        val result = own.copy(
            alignment = own.alignment ?: table.alignment.takeIf { style.alignment == null },
            lineSpacing = own.lineSpacing ?: table.lineSpacing.takeIf { style.lineSpacing == null },
            spaceBefore = own.spaceBefore ?: table.spaceBefore.takeIf { style.spaceBefore == null },
            spaceAfter = own.spaceAfter ?: table.spaceAfter.takeIf { style.spaceAfter == null },
        )
        return if (result == own) paragraph else paragraph.copy(properties = result)
    }

    private companion object {
        /** Cuánto baja, dentro de su párrafo, una línea dibujada que Word pone en la línea del texto: 4 puntos. */
        const val InlineLineTop = 80
        const val MinLineThickness = 15
        val ParagraphRelative = setOf("paragraph", "para", "line")
        const val DefaultDropCapLines = 3
        const val MinDropCapLines = 2
        const val MaxDropCapLines = 6

        const val MaxColumns = 500
        const val MaxOpenFields = 40
        const val MaxOpenBookmarks = 40
        const val DefaultBoxWidth = 5000
        const val MinBoxWidth = 720
        const val MaxBoxWidth = 12000

        /** El grosor de línea de Word cuando no se indica: 0,75 puntos. */
        const val WordLineEmu = 9525.0
        const val MaxImageTwips = 100_000
    }
}
