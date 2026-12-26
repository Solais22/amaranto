package com.amaranto.core.model.io

import com.amaranto.core.model.Document
import com.amaranto.core.model.ModelPool
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.model.block.ShapeDash
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableLook
import com.amaranto.core.model.block.TablePattern
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.list.AbstractNumbering
import com.amaranto.core.model.list.ListLevel
import com.amaranto.core.model.list.NumberFormat
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.list.NumberingInstance
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageColumn
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.references.SubjectIndex
import com.amaranto.core.model.review.Comment
import com.amaranto.core.model.review.CommentReply
import com.amaranto.core.model.review.FormatChange
import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.StyleType
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import com.amaranto.core.model.style.VerticalPosition
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** El archivo guardado no se puede leer: está dañado o lo escribió una versión más nueva. */
class UnreadableDocumentException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Formato con el que la app guarda sus documentos en el teléfono. Conserva todo el modelo, sin
 * pérdidas. No es un formato de intercambio: para eso está el .docx.
 *
 * Al cambiar el modelo hay que subir [Version] y seguir leyendo las versiones anteriores.
 */
object DocumentCodec {

    /** "AMRD". */
    private const val Magic = 0x414D5244
    private const val Version = 40

    /** Desde esta versión el contenido va comprimido: un documento enorme ocupaba cientos de MB. */
    private const val FirstCompressed = 14

    /** Versión del archivo que se está leyendo; cada lectura corre en un solo hilo. */
    private val reading = ThreadLocal.withInitial { Version }

    /** Comparte los valores iguales de los bloques que se van leyendo (ver [ModelPool]). */
    private val pool = ThreadLocal<ModelPool>()

    private fun pooled(): ModelPool = pool.get() ?: ModelPool()

    /** Ningún texto ni lista de un documento real se acerca a este tamaño. */
    private const val MaxCount = 8_000_000

    fun encode(document: Document): ByteArray {
        // El contenido se comprime al escribirse: nunca existe entero sin comprimir en memoria.
        val packed = ByteArrayOutputStream()
        DataOutputStream(BufferedOutputStream(GZIPOutputStream(packed), 64 * 1024)).use { out ->
            out.document(document)
        }
        val bytes = ByteArrayOutputStream(packed.size() + 12)
        DataOutputStream(bytes).use { head ->
            head.writeInt(Magic)
            head.writeInt(Version)
            head.writeInt(packed.size())
            packed.writeTo(head)
        }
        return bytes.toByteArray()
    }

    /** @throws UnreadableDocumentException si [bytes] no es un documento entero y conocido. */
    fun decode(bytes: ByteArray): Document = try {
        val head = DataInputStream(ByteArrayInputStream(bytes))
        if (head.readInt() != Magic) throw UnreadableDocumentException("No es un documento de Amaranto")
        val version = head.readInt()
        if (version !in 1..Version) {
            throw UnreadableDocumentException("El documento es de una versión más nueva de la app")
        }
        val stream = if (version >= FirstCompressed) {
            // La longitud del bloque comprimido permite notar lo que sobra o falta al final.
            val size = head.readInt()
            if (size != head.available()) throw UnreadableDocumentException("El documento está incompleto o le sobran datos")
            DataInputStream(BufferedInputStream(GZIPInputStream(head), 64 * 1024))
        } else {
            head
        }
        reading.set(version)
        pool.set(ModelPool())
        val document = try {
            stream.document()
        } finally {
            reading.remove()
            pool.remove()
        }
        if (stream.read() != -1) throw UnreadableDocumentException("Sobran datos al final del documento")
        // Hasta la versión 22 las entradas del índice analítico eran marcadores ocultos.
        if (version < 23) SubjectIndex.migrateLegacy(document) else document
    } catch (error: UnreadableDocumentException) {
        throw error
    } catch (error: IOException) {
        throw UnreadableDocumentException("El documento está incompleto", error)
    } catch (error: IllegalArgumentException) {
        // Las comprobaciones del modelo rechazan valores imposibles.
        throw UnreadableDocumentException("El documento tiene datos no válidos", error)
    }

    // --- Piezas comunes ---

    private fun DataOutputStream.text(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.text(): String {
        val size = count()
        val bytes = ByteArray(size)
        readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    /** Tamaño de un texto o una lista; nunca mayor que lo que queda por leer. */
    private fun DataInputStream.count(): Int {
        val value = readInt()
        // Sin comprimir se sabe cuánto queda por leer; comprimido, solo se acota por el máximo.
        if (value < 0 || value > MaxCount || (reading.get() < FirstCompressed && value > available())) {
            throw UnreadableDocumentException("Tamaño no válido: $value")
        }
        return value
    }

    private fun <T> DataOutputStream.optional(value: T?, item: DataOutputStream.(T) -> Unit) {
        writeBoolean(value != null)
        if (value != null) item(value)
    }

    private fun <T> DataInputStream.optional(item: DataInputStream.() -> T): T? =
        if (readBoolean()) item() else null

    private fun <T> DataOutputStream.list(values: Collection<T>, item: DataOutputStream.(T) -> Unit) {
        writeInt(values.size)
        values.forEach { item(it) }
    }

    private fun <T> DataInputStream.list(item: DataInputStream.() -> T): List<T> {
        val size = count()
        val result = ArrayList<T>(minOf(size, 1024))
        repeat(size) { result.add(item()) }
        return result
    }

    private fun DataOutputStream.int(value: Int?) = optional(value) { writeInt(it) }
    private fun DataInputStream.intOrNull(): Int? = optional { readInt() }
    private fun DataOutputStream.flag(value: Boolean?) = optional(value) { writeBoolean(it) }
    private fun DataInputStream.flagOrNull(): Boolean? = optional { readBoolean() }
    private fun DataOutputStream.textOrNull(value: String?) = optional(value) { text(it) }
    private fun DataInputStream.textOrNull(): String? = optional { text() }

    // Los enumerados van por nombre: reordenarlos no estropea lo guardado.
    private fun DataOutputStream.enum(value: Enum<*>) = text(value.name)
    private inline fun <reified T : Enum<T>> DataInputStream.enum(): T = enumValueOf<T>(text())

    // --- Documento ---

    private fun DataOutputStream.document(value: Document) {
        list(value.sections) { section(it) }
        styleSheet(value.styles)
        numbering(value.numbering)
        list(value.comments.entries) {
            writeInt(it.key)
            comment(it.value)
        }
        optional(value.protection) { protection ->
            textOrNull(protection.salt)
            textOrNull(protection.hash)
        }
    }

    private fun DataInputStream.document(): Document = Document(
        sections = list { section() },
        styles = styleSheet(),
        numbering = numbering(),
        comments = list { readInt() to comment() }.toMap(),
        protection = if (reading.get() >= 22) {
            optional { com.amaranto.core.model.review.EditProtection(textOrNull(), textOrNull()) }
        } else {
            null
        },
    )

    /** Un encabezado o pie: párrafos y, desde la versión 34, los adornos de página. */
    private fun DataOutputStream.headerFooter(value: HeaderFooter) {
        list(value.paragraphs) { paragraph(it) }
        list(value.shapes) { image(it) }
    }

    private fun DataInputStream.headerFooter(): HeaderFooter {
        val paragraphs = list { paragraph() }
        val shapes = if (reading.get() >= 34) list { image() } else emptyList()
        return HeaderFooter(paragraphs, shapes)
    }

    private fun DataOutputStream.section(value: Section) {
        list(value.blocks) { block(it) }
        pageSetup(value.pageSetup)
        optional(value.header) { headerFooter(it) }
        optional(value.footer) { headerFooter(it) }
        writeBoolean(value.differentFirstPage)
        optional(value.firstHeader) { headerFooter(it) }
        optional(value.firstFooter) { headerFooter(it) }
        writeBoolean(value.differentOddEven)
        optional(value.evenHeader) { headerFooter(it) }
        optional(value.evenFooter) { headerFooter(it) }
        writeBoolean(value.continuous)
    }

    private fun DataInputStream.section(): Section = Section(
        blocks = list { block() },
        pageSetup = pageSetup(),
        header = optional { headerFooter() },
        footer = optional { headerFooter() },
        differentFirstPage = reading.get() >= 12 && readBoolean(),
        firstHeader = if (reading.get() >= 12) optional { headerFooter() } else null,
        firstFooter = if (reading.get() >= 12) optional { headerFooter() } else null,
        differentOddEven = reading.get() >= 12 && readBoolean(),
        evenHeader = if (reading.get() >= 12) optional { headerFooter() } else null,
        evenFooter = if (reading.get() >= 12) optional { headerFooter() } else null,
        continuous = reading.get() >= 36 && readBoolean(),
    )

    private fun DataOutputStream.pageSetup(value: PageSetup) {
        writeInt(value.size.width)
        writeInt(value.size.height)
        enum(value.orientation)
        writeInt(value.margins.top)
        writeInt(value.margins.bottom)
        writeInt(value.margins.start)
        writeInt(value.margins.end)
        int(value.color)
        writeInt(value.columns)
        writeInt(value.columnGap)
        textOrNull(value.watermark)
        optional(value.pageBorder) { border ->
            enum(border.style)
            writeInt(border.widthEighthPoints)
            int(border.color)
        }
        writeBoolean(value.lineNumbers)
        enum(value.verticalAlign)
        writeBoolean(value.hyphenation)
        writeBoolean(value.mirrorMargins)
        enum(value.paperStyle)
        list(value.unevenColumns) { writeInt(it.width); writeInt(it.space) }
    }

    private fun DataInputStream.pageSetup(): PageSetup = PageSetup(
        size = PageSize(readInt(), readInt()),
        orientation = enum<Orientation>(),
        margins = Margins(readInt(), readInt(), readInt(), readInt()),
        color = intOrNull(),
        columns = if (reading.get() >= 5) readInt() else 1,
        columnGap = if (reading.get() >= 5) readInt() else PageSetup.DefaultColumnGap,
        watermark = if (reading.get() >= 17) textOrNull() else null,
        pageBorder = if (reading.get() >= 17) {
            optional { Border(enum<BorderStyle>(), readInt(), intOrNull()) }
        } else {
            null
        },
        lineNumbers = reading.get() >= 18 && readBoolean(),
        verticalAlign = if (reading.get() >= 19) enum<VerticalAlign>() else VerticalAlign.TOP,
        hyphenation = reading.get() >= 20 && readBoolean(),
        mirrorMargins = reading.get() >= 26 && readBoolean(),
        paperStyle = if (reading.get() >= 27) enum<PaperStyle>() else PaperStyle.PLAIN,
        // Desde la versión 39: columnas de ancho propio.
        unevenColumns = if (reading.get() >= 39) list { PageColumn(readInt(), readInt()) } else emptyList(),
    )

    // --- Bloques ---

    private const val ParagraphTag = 1
    private const val TableTag = 2
    private const val ImageTag = 3
    private const val PageBreakTag = 4

    private fun DataOutputStream.block(value: Block) {
        when (value) {
            is Paragraph -> {
                writeByte(ParagraphTag)
                paragraph(value)
            }
            is Table -> {
                writeByte(TableTag)
                table(value)
            }
            is Image -> {
                writeByte(ImageTag)
                image(value)
            }
            PageBreak -> writeByte(PageBreakTag)
        }
    }

    private fun DataInputStream.block(): Block = when (val tag = readByte().toInt()) {
        ParagraphTag -> pooled().block(paragraph())
        TableTag -> pooled().block(table())
        ImageTag -> image()
        PageBreakTag -> PageBreak
        else -> throw UnreadableDocumentException("Bloque desconocido: $tag")
    }

    private fun DataOutputStream.paragraph(value: Paragraph) {
        list(value.runs) { run(it) }
        text(value.styleId)
        paragraphProperties(value.properties)
        charFormat(value.markFormat)
        optional(value.markInsertion) { revision(it) }
        optional(value.markDeletion) { revision(it) }
    }

    private fun DataInputStream.paragraph(): Paragraph = Paragraph(
        runs = list { run() },
        styleId = text(),
        properties = paragraphProperties(),
        markFormat = charFormat(),
        markInsertion = optional { revision() },
        markDeletion = optional { revision() },
    )

    private fun DataOutputStream.run(value: Run) {
        text(value.text)
        charFormat(value.format)
        textOrNull(value.styleId)
        annotations(value.annotations)
        optional(value.field) { enum(it) }
        textOrNull(value.note)
    }

    private fun DataInputStream.run(): Run = Run(
        text = text(),
        format = charFormat(),
        styleId = textOrNull(),
        annotations = annotations(),
        field = optional { enum<FieldType>() },
        note = if (reading.get() >= 15) textOrNull() else null,
    )

    private fun DataOutputStream.table(value: Table) {
        list(value.columnWidths) { writeInt(it) }
        list(value.rows) { row ->
            list(row.cells) { cell(it) }
            writeBoolean(row.isHeader)
            writeInt(row.minHeight)
        }
        enum(value.alignment)
        optional(value.look) { look ->
            enum(look.pattern)
            writeInt(look.accent)
            writeBoolean(look.header)
            writeBoolean(look.total)
            writeBoolean(look.firstColumn)
            writeBoolean(look.lastColumn)
            writeBoolean(look.bandedRows)
            writeBoolean(look.bandedColumns)
        }
        writeBoolean(value.wrapAround)
        text(value.altText)
        writeInt(value.cellMargin)
        writeInt(value.cornerRadius)
    }

    private fun DataInputStream.table(): Table = Table(
        columnWidths = list { readInt() },
        rows = list { TableRow(cells = list { cell() }, isHeader = readBoolean(), minHeight = readInt()) },
        alignment = if (reading.get() >= 2) enum<TableAlignment>() else TableAlignment.START,
        look = if (reading.get() >= 8) {
            optional {
                TableLook(
                    pattern = enum<TablePattern>(),
                    accent = readInt(),
                    header = readBoolean(),
                    total = readBoolean(),
                    firstColumn = readBoolean(),
                    lastColumn = readBoolean(),
                    bandedRows = readBoolean(),
                    bandedColumns = readBoolean(),
                )
            }
        } else {
            null
        },
        wrapAround = reading.get() >= 9 && readBoolean(),
        altText = if (reading.get() >= 25) text() else "",
        cellMargin = if (reading.get() >= 25) readInt() else Table.DefaultCellMargin,
        cornerRadius = if (reading.get() >= 30) readInt() else 0,
    )

    private fun DataOutputStream.cell(value: TableCell) {
        list(value.blocks) { block(it) }
        writeInt(value.gridSpan)
        enum(value.verticalMerge)
        border(value.borders.top)
        border(value.borders.bottom)
        border(value.borders.start)
        border(value.borders.end)
        int(value.shading)
        enum(value.verticalAlign)
    }

    private fun DataInputStream.cell(): TableCell = TableCell(
        blocks = list { cellBlock() },
        gridSpan = readInt(),
        verticalMerge = enum<VerticalMerge>(),
        borders = CellBorders(border(), border(), border(), border()),
        shading = intOrNull(),
        verticalAlign = if (reading.get() >= 2) enum<VerticalAlign>() else VerticalAlign.TOP,
    )

    /** Una celda no admite tablas: así un archivo dañado no puede anidar sin fin. */
    private fun DataInputStream.cellBlock(): Block = when (val tag = readByte().toInt()) {
        ParagraphTag -> paragraph()
        ImageTag -> image()
        else -> throw UnreadableDocumentException("Bloque no admitido en una celda: $tag")
    }

    private fun DataOutputStream.border(value: Border) {
        enum(value.style)
        writeInt(value.widthEighthPoints)
        int(value.color)
    }

    private fun DataInputStream.border(): Border =
        Border(style = enum<BorderStyle>(), widthEighthPoints = readInt(), color = intOrNull())

    private fun DataOutputStream.image(value: Image) {
        text(value.mediaId)
        writeInt(value.width)
        writeInt(value.height)
        writeInt(value.rotationDegrees)
        writeFloat(value.crop.left)
        writeFloat(value.crop.top)
        writeFloat(value.crop.right)
        writeFloat(value.crop.bottom)
        enum(value.wrap)
        text(value.altText)
        enum(value.align)
        optional(value.shape) { spec ->
            text(spec.kind)
            writeInt(spec.stroke)
            int(spec.fill)
            writeInt(spec.strokeWidth)
            int(spec.fillEnd)
            writeInt(spec.gradientAngle)
            enum(spec.dash)
            writeBoolean(spec.shadow)
            text(spec.label)
            int(spec.labelColor)
            list(spec.middle) { writeInt(it) }
            writeBoolean(spec.radial)
            optional(spec.adjust) { writeFloat(it) }
            textOrNull(spec.outline)
            int(spec.labelSize)
            list(spec.lineSizes) { writeInt(it) }
            flag(spec.labelStart)
        }
        writeInt(value.brightness)
        writeInt(value.contrast)
        enum(value.tone)
        writeInt(value.offsetX)
        writeInt(value.offsetY)
        writeInt(value.layer)
        writeInt(value.group)
        writeBoolean(value.fromPageTop)
        writeBoolean(value.oval)
        enum(value.reserve)
    }

    private fun DataInputStream.shapeSpec(): ShapeSpec {
        val kind = text()
        val stroke = readInt()
        val fill = intOrNull()
        val width = readInt()
        if (reading.get() < 28) return ShapeSpec(kind, stroke, fill, width)
        val fillEnd = intOrNull()
        val angle = readInt()
        val dash = enum<ShapeDash>()
        val shadow = readBoolean()
        val label = text()
        val labelColor = intOrNull()
        // Desde la versión 29: colores intermedios del degradado, degradado radial y punto amarillo.
        val newer = reading.get() >= 29
        val middle = if (newer) list { readInt() } else emptyList()
        val radial = newer && readBoolean()
        val adjust = if (newer) optional { readFloat() } else null
        // Desde la versión 31: silueta libre de las formas importadas.
        val outline = if (reading.get() >= 31) textOrNull() else null
        // Desde la versión 39: tamaño de letra del texto de la forma.
        val labelSize = if (reading.get() >= 39) intOrNull() else null
        val lineSizes = if (reading.get() >= 39) list { readInt() } else emptyList()
        val labelStart = reading.get() >= 39 && flagOrNull() == true
        return ShapeSpec(
            kind, stroke, fill, width,
            fillEnd = fillEnd,
            gradientAngle = angle,
            dash = dash,
            shadow = shadow,
            label = label,
            labelColor = labelColor,
            middle = middle,
            radial = radial,
            adjust = adjust,
            outline = outline,
            labelSize = labelSize,
            lineSizes = lineSizes,
            labelStart = labelStart,
        )
    }

    private fun DataInputStream.image(): Image = Image(
        mediaId = text(),
        width = readInt(),
        height = readInt(),
        rotationDegrees = readInt(),
        crop = Crop(readFloat(), readFloat(), readFloat(), readFloat()),
        wrap = enum<TextWrap>(),
        altText = text(),
        align = if (reading.get() >= 3) enum<Alignment>() else Alignment.START,
        shape = if (reading.get() >= 6) optional { shapeSpec() } else null,
        brightness = if (reading.get() >= 7) readInt() else 0,
        contrast = if (reading.get() >= 7) readInt() else 0,
        tone = if (reading.get() >= 7) enum<ImageTone>() else ImageTone.NORMAL,
        offsetX = if (reading.get() >= 7) readInt() else 0,
        offsetY = if (reading.get() >= 7) readInt() else 0,
        layer = if (reading.get() >= 10) readInt() else 0,
        group = if (reading.get() >= 25) readInt() else 0,
        fromPageTop = reading.get() >= 31 && readBoolean(),
        // Desde la versión 33: foto recortada en óvalo.
        oval = reading.get() >= 33 && readBoolean(),
        // Desde la versión 38: objetos sueltos que apartan el texto.
        reserve = if (reading.get() >= 38) enum<TextReserve>() else TextReserve.NONE,
    )

    // --- Formato y estilos ---

    private fun DataOutputStream.charFormat(value: CharFormat) {
        flag(value.bold)
        flag(value.italic)
        flag(value.underline)
        flag(value.strikethrough)
        optional(value.verticalPosition) { enum(it) }
        textOrNull(value.fontFamily)
        int(value.fontSizeHalfPoints)
        int(value.color)
        int(value.highlight)
        flag(value.allCaps)
        flag(value.smallCaps)
        int(value.letterSpacing)
        flag(value.doubleUnderline)
    }

    private fun DataInputStream.charFormat(): CharFormat = CharFormat(
        bold = flagOrNull(),
        italic = flagOrNull(),
        underline = flagOrNull(),
        strikethrough = flagOrNull(),
        verticalPosition = optional { enum<VerticalPosition>() },
        fontFamily = textOrNull(),
        fontSizeHalfPoints = intOrNull(),
        color = intOrNull(),
        highlight = intOrNull(),
        allCaps = if (reading.get() >= 11) flagOrNull() else null,
        smallCaps = if (reading.get() >= 24) flagOrNull() else null,
        letterSpacing = if (reading.get() >= 24) intOrNull() else null,
        doubleUnderline = if (reading.get() >= 40) flagOrNull() else null,
    )

    private fun DataOutputStream.paragraphProperties(value: ParagraphProperties) {
        optional(value.alignment) { enum(it) }
        int(value.indentStart)
        int(value.indentEnd)
        int(value.firstLineIndent)
        int(value.lineSpacing)
        int(value.spaceBefore)
        int(value.spaceAfter)
        optional(value.numbering) {
            writeInt(it.numId)
            writeInt(it.level)
        }
        int(value.outlineLevel)
        list(value.tabStops) {
            writeInt(it.position)
            enum(it.align)
            enum(it.leader)
        }
        int(value.shading)
        optional(value.border) {
            border(it)
            writeByte(it.sides)
            optional(it.bottom) { bottom -> border(bottom) }
        }
        flag(value.keepWithNext)
        flag(value.keepLinesTogether)
        flag(value.pageBreakBefore)
        flag(value.widowControl)
        int(value.dropCap)
        flag(value.rightToLeft)
        flag(value.contextualSpacing)
        int(value.lineExact)
        flag(value.columnBreakBefore)
    }

    private fun DataInputStream.paragraphProperties(): ParagraphProperties = ParagraphProperties(
        alignment = optional { enum<Alignment>() },
        indentStart = intOrNull(),
        indentEnd = intOrNull(),
        firstLineIndent = intOrNull(),
        lineSpacing = intOrNull(),
        spaceBefore = intOrNull(),
        spaceAfter = intOrNull(),
        numbering = optional { NumberingRef(readInt(), readInt()) },
        outlineLevel = intOrNull(),
        tabStops = if (reading.get() >= 5) list { TabStop(readInt(), enum<TabAlign>(), enum<TabLeader>()) } else emptyList(),
        shading = if (reading.get() >= 11) intOrNull() else null,
        border = if (reading.get() >= 11) {
            // Desde la versión 32 el marco de un párrafo dice qué lados se dibujan.
            optional {
                border().let { frame ->
                    val sided = if (reading.get() >= 32) frame.copy(sides = readByte().toInt()) else frame
                    // Desde la versión 34 el lado de abajo puede dibujarse distinto.
                    if (reading.get() >= 34) sided.copy(bottom = optional { border() }) else sided
                }
            }
        } else {
            null
        },
        keepWithNext = if (reading.get() >= 13) flagOrNull() else null,
        keepLinesTogether = if (reading.get() >= 13) flagOrNull() else null,
        pageBreakBefore = if (reading.get() >= 13) flagOrNull() else null,
        widowControl = if (reading.get() >= 13) flagOrNull() else null,
        dropCap = if (reading.get() >= 21) intOrNull() else null,
        rightToLeft = if (reading.get() >= 26) flagOrNull() else null,
        contextualSpacing = if (reading.get() >= 35) flagOrNull() else null,
        lineExact = if (reading.get() >= 37) intOrNull() else null,
        columnBreakBefore = if (reading.get() >= 39) flagOrNull() else null,
    )

    private fun DataOutputStream.styleSheet(value: StyleSheet) {
        list(value.styles.entries) {
            text(it.key)
            style(it.value)
        }
        charFormat(value.defaultCharFormat)
        paragraphProperties(value.defaultParagraphProperties)
    }

    private fun DataInputStream.styleSheet(): StyleSheet = StyleSheet(
        styles = list { text() to style() }.toMap(),
        defaultCharFormat = charFormat(),
        defaultParagraphProperties = paragraphProperties(),
    )

    private fun DataOutputStream.style(value: Style) {
        text(value.id)
        text(value.name)
        enum(value.type)
        textOrNull(value.basedOn)
        textOrNull(value.nextStyleId)
        charFormat(value.charFormat)
        paragraphProperties(value.paragraphProperties)
    }

    private fun DataInputStream.style(): Style = Style(
        id = text(),
        name = text(),
        type = enum<StyleType>(),
        basedOn = textOrNull(),
        nextStyleId = textOrNull(),
        charFormat = charFormat(),
        paragraphProperties = paragraphProperties(),
    )

    // --- Listas ---

    private fun DataOutputStream.numbering(value: Numbering) {
        list(value.abstracts.entries) { entry ->
            writeInt(entry.key)
            writeInt(entry.value.id)
            list(entry.value.levels) {
                enum(it.format)
                text(it.text)
                writeInt(it.start)
                writeInt(it.indentStart)
                writeInt(it.hanging)
            }
        }
        list(value.instances.entries) { entry ->
            writeInt(entry.key)
            writeInt(entry.value.numId)
            writeInt(entry.value.abstractId)
            list(entry.value.startOverrides.entries) {
                writeInt(it.key)
                writeInt(it.value)
            }
        }
    }

    private fun DataInputStream.numbering(): Numbering = Numbering(
        abstracts = list {
            readInt() to AbstractNumbering(
                id = readInt(),
                levels = list {
                    ListLevel(enum<NumberFormat>(), text(), readInt(), readInt(), readInt())
                },
            )
        }.toMap(),
        instances = list {
            readInt() to NumberingInstance(
                numId = readInt(),
                abstractId = readInt(),
                startOverrides = list { readInt() to readInt() }.toMap(),
            )
        }.toMap(),
    )

    // --- Revisión ---

    private fun DataOutputStream.revision(value: Revision) {
        writeInt(value.id)
        text(value.author)
        writeLong(value.dateMillis)
    }

    private fun DataInputStream.revision(): Revision = Revision(readInt(), text(), readLong())

    private fun DataOutputStream.annotations(value: RunAnnotations) {
        optional(value.insertion) { revision(it) }
        optional(value.deletion) { revision(it) }
        optional(value.formatChange) {
            revision(it.revision)
            charFormat(it.previousFormat)
        }
        list(value.commentIds) { writeInt(it) }
        optional(value.link) { text(it) }
        optional(value.bookmark) { text(it) }
        optional(value.indexTerm) { text(it) }
    }

    private fun DataInputStream.annotations(): RunAnnotations {
        val value = RunAnnotations(
            insertion = optional { revision() },
            deletion = optional { revision() },
            formatChange = optional { FormatChange(revision(), charFormat()) },
            commentIds = list { readInt() }.toSet(),
            link = if (reading.get() >= 4) optional { text() } else null,
            bookmark = if (reading.get() >= 16) optional { text() } else null,
            indexTerm = if (reading.get() >= 23) optional { text() } else null,
        )
        return if (value == RunAnnotations.NONE) RunAnnotations.NONE else value
    }

    private fun DataOutputStream.comment(value: Comment) {
        writeInt(value.id)
        text(value.author)
        writeLong(value.dateMillis)
        text(value.text)
        list(value.replies) {
            text(it.author)
            writeLong(it.dateMillis)
            text(it.text)
        }
        writeBoolean(value.resolved)
    }

    private fun DataInputStream.comment(): Comment = Comment(
        id = readInt(),
        author = text(),
        dateMillis = readLong(),
        text = text(),
        replies = list { CommentReply(text(), readLong(), text()) },
        resolved = readBoolean(),
    )
}
