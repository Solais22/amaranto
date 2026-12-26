package com.amaranto.core.model.io

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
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
import com.amaranto.core.model.style.VerticalPosition
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Documento que usa todos los campos del modelo con valores distintos de los iniciales. */
private fun richDocument(): Document {
    val format = CharFormat(
        bold = true, italic = false, underline = true, strikethrough = false,
        verticalPosition = VerticalPosition.SUPERSCRIPT, fontFamily = "Arimo",
        fontSizeHalfPoints = 31, color = -65536, highlight = -256,
    )
    val properties = ParagraphProperties(
        alignment = Alignment.JUSTIFY, indentStart = 100, indentEnd = 200, firstLineIndent = -300,
        lineSpacing = 360, spaceBefore = 40, spaceAfter = 50,
        numbering = NumberingRef(2, 3), outlineLevel = 1,
    )
    val revision = Revision(4, "Ana", 1_700_000_000_000)
    val run = Run(
        text = "Árbol 🌳 “raro”",
        format = format,
        styleId = "Fuerte",
        annotations = RunAnnotations(
            insertion = revision,
            deletion = revision.copy(id = 5),
            formatChange = FormatChange(revision.copy(id = 6), CharFormat(italic = true)),
            commentIds = setOf(7, 8),
            link = "https://ejemplo.com",
            bookmark = "Resultados",
        ),
        field = FieldType.PAGE_NUMBER,
    )
    val footnote = Run("1", field = FieldType.FOOTNOTE, note = "Texto de la nota")
    val paragraph = Paragraph(
        runs = listOf(run, Run("normal"), footnote),
        styleId = "Heading1",
        properties = properties,
        markFormat = format,
        markInsertion = revision,
        markDeletion = revision,
    )
    val image = Image("m1", 1000, 800, 90, Crop(0.1f, 0.2f, 0.3f, 0.4f), TextWrap.TIGHT, "Foto", Alignment.END, ShapeSpec("OVAL", -65536, -256, 20, fillEnd = -16711936, gradientAngle = 45, dash = com.amaranto.core.model.block.ShapeDash.DOTTED, shadow = true, label = "Hola\nmundo", labelColor = -1, middle = listOf(-256, 0x112233), radial = true, adjust = 0.35f, outline = "0.000,0.000 1.000,0.000 0.500,1.000|0.100,0.100 0.900,0.100 0.500,0.900"), 25, -40, com.amaranto.core.model.block.ImageTone.SEPIA, 300, -150, 7, fromPageTop = true, oval = true, reserve = com.amaranto.core.model.block.TextReserve.BAND)
    val dashed = Border(BorderStyle.DASHED, 12, -16776961)
    val table = Table(
        columnWidths = listOf(1000, 2000),
        rows = listOf(
            TableRow(
                cells = listOf(
                    TableCell(listOf(paragraph, image), 1, VerticalMerge.RESTART, CellBorders.all(dashed), -1, VerticalAlign.BOTTOM),
                    TableCell(borders = CellBorders(dashed, Border(), Border(BorderStyle.NONE), Border(BorderStyle.DOUBLE)), verticalAlign = VerticalAlign.CENTER),
                ),
                isHeader = true,
                minHeight = 440,
            ),
            TableRow(listOf(TableCell(verticalMerge = VerticalMerge.CONTINUE), TableCell())),
        ),
        alignment = TableAlignment.END,
        look = com.amaranto.core.model.block.TableLook(com.amaranto.core.model.block.TablePattern.LIST, -12345, header = false, total = true, firstColumn = true, bandedRows = false, bandedColumns = true),
        wrapAround = true,
        cornerRadius = 360,
    )
    val (numbering, numId) = Numbering().addList(ListKind.BULLET)
    val (restarted, _) = numbering.restart(numId, 0, 5)
    val setup = PageSetup(PageSize.A4, Orientation.LANDSCAPE, Margins(10, 20, 30, 40), -3355444)
    return Document(
        sections = listOf(
            Section(listOf(paragraph, PageBreak, table, image), setup, HeaderFooter(listOf(paragraph)), HeaderFooter(emptyList())),
            Section(),
        ),
        styles = StyleSheet(
            StyleSheet.builtIn().styles +
                ("Fuerte" to Style("Fuerte", "Énfasis", StyleType.CHARACTER, "Normal", "Normal", format, properties)),
            defaultCharFormat = format,
            defaultParagraphProperties = properties,
        ),
        numbering = restarted,
        comments = mapOf(7 to Comment(7, "Luis", 5L, "Revisar", listOf(CommentReply("Ana", 6L, "Hecho")), true)),
    )
}

class DocumentCodecTest {

    @Test
    fun laMarcaDeAguaYElBordeDePaginaSobreviven() {
        val setup = PageSetup(watermark = "BORRADOR", lineNumbers = true, hyphenation = true, verticalAlign = VerticalAlign.CENTER, paperStyle = com.amaranto.core.model.page.PaperStyle.DOTS, pageBorder = Border(BorderStyle.SINGLE, 12, 0xFF112233.toInt()))
        val document = Document(listOf(Section(listOf(Paragraph(listOf(Run("x")))), setup)))
        assertEquals(document, DocumentCodec.decode(DocumentCodec.encode(document)))
        val plain = Document(listOf(Section(listOf(Paragraph(listOf(Run("x")))), PageSetup())))
        assertEquals(plain, DocumentCodec.decode(DocumentCodec.encode(plain)))
    }

    @Test
    fun todoElModeloSobreviveIdaYVuelta() {
        val document = richDocument()
        assertEquals(document, DocumentCodec.decode(DocumentCodec.encode(document)))
    }

    @Test
    fun unaVersionPosteriorALaActualSeRechaza() {
        val bytes = DocumentCodec.encode(Document())
        bytes[7] = 99
        assertFailsWith<UnreadableDocumentException> { DocumentCodec.decode(bytes) }
    }

    @Test
    fun documentoEnBlancoSobreviveIdaYVuelta() {
        assertEquals(Document(), DocumentCodec.decode(DocumentCodec.encode(Document())))
    }

    @Test
    fun elMismoDocumentoDaLosMismosBytes() {
        val bytes = DocumentCodec.encode(richDocument())
        assertContentEquals(bytes, DocumentCodec.encode(DocumentCodec.decode(bytes)))
    }

    @Test
    fun unTextoLargoSeGuardaEntero() {
        val text = "ñ".repeat(100_000)
        val document = Document(listOf(Section(listOf(Paragraph(listOf(Run(text)))))))
        assertEquals(document, DocumentCodec.decode(DocumentCodec.encode(document)))
    }

    @Test
    fun cualquierRecorteSeDetectaComoIlegible() {
        val bytes = DocumentCodec.encode(richDocument())
        for (size in 0 until bytes.size step 7) {
            assertFailsWith<UnreadableDocumentException>("con $size bytes") {
                DocumentCodec.decode(bytes.copyOf(size))
            }
        }
    }

    @Test
    fun datosAjenosOSobrantesSeRechazan() {
        assertFailsWith<UnreadableDocumentException> { DocumentCodec.decode("hola mundo".toByteArray()) }
        assertFailsWith<UnreadableDocumentException> { DocumentCodec.decode(DocumentCodec.encode(Document()) + 0) }
    }

    @Test
    fun unaVersionMasNuevaSeRechaza() {
        val bytes = DocumentCodec.encode(Document())
        bytes[7] = 99
        assertFailsWith<UnreadableDocumentException> { DocumentCodec.decode(bytes) }
    }

    @Test
    fun bytesDanadosNuncaDanOtroError() {
        val bytes = DocumentCodec.encode(richDocument())
        for (position in 8 until bytes.size step 3) {
            val broken = bytes.copyOf()
            broken[position] = (broken[position] + 113).toByte()
            try {
                DocumentCodec.decode(broken)
            } catch (_: UnreadableDocumentException) {
                // Es el único error admitido.
            }
        }
    }

    @Test
    fun elMarcoDeUnParrafoConservaSusLados() {
        val frame = Border(BorderStyle.SINGLE, 24, 0xFFF05535.toInt(), sides = Border.BOTTOM or Border.START)
        val paragraph = Paragraph(listOf(Run("Título")), properties = com.amaranto.core.model.style.ParagraphProperties(border = frame))
        val document = Document(listOf(Section(listOf(paragraph))))
        val back = DocumentCodec.decode(DocumentCodec.encode(document))
        val read = back.sections.single().blocks.single() as Paragraph
        assertEquals(frame, read.properties.border)
    }

    @Test
    fun elMarcoDeTituloConservaUnLadoDeAbajoDistinto() {
        val fino = Border(BorderStyle.SINGLE, 4, 0xFF7F7F7F.toInt())
        val frame = Border(BorderStyle.SINGLE, 24, 0xFF262626.toInt(), sides = Border.TOP or Border.BOTTOM, bottom = fino)
        val paragraph = Paragraph(listOf(Run("Título")), properties = com.amaranto.core.model.style.ParagraphProperties(border = frame))
        val back = DocumentCodec.decode(DocumentCodec.encode(Document(listOf(Section(listOf(paragraph))))))
        assertEquals(frame, (back.sections.single().blocks.single() as Paragraph).properties.border)
    }

    @Test
    fun unEncabezadoConservaSusAdornosDePagina() {
        val marco = Image("forma-libre", 9000, 12000, wrap = TextWrap.BEHIND, offsetX = 600, offsetY = 300, fromPageTop = true)
        val header = com.amaranto.core.model.page.HeaderFooter(emptyList(), listOf(marco))
        val document = Document(listOf(Section(listOf(Paragraph()), firstHeader = header, differentFirstPage = true)))
        val back = DocumentCodec.decode(DocumentCodec.encode(document))
        assertEquals(listOf(marco), back.sections.single().firstHeader?.shapes)
    }

    @Test
    fun elEspaciadoContextualSeConserva() {
        val paragraph = Paragraph(listOf(Run("a")), properties = ParagraphProperties(contextualSpacing = true))
        val document = Document(listOf(Section(listOf(paragraph))))
        val back = DocumentCodec.decode(DocumentCodec.encode(document))
        assertEquals(true, (back.sections.single().blocks.single() as Paragraph).properties.contextualSpacing)
    }

    @Test
    fun unSaltoDeSeccionContinuoSeConserva() {
        val document = Document(listOf(Section(), Section(continuous = true)))
        val back = DocumentCodec.decode(DocumentCodec.encode(document))
        assertEquals(listOf(false, true), back.sections.map { it.continuous })
    }

    /** Si el modelo gana un campo, hay que enseñárselo al formato y subir su versión. */
    @Test
    fun avisaCuandoElModeloCambia() {
        val expected = mapOf(
            Document::class.java to 5, Section::class.java to 11, PageSetup::class.java to 14,
            Paragraph::class.java to 6, Run::class.java to 6, Table::class.java to 8,
            TableRow::class.java to 3, TableCell::class.java to 6, Image::class.java to 19,
            CharFormat::class.java to 12, ParagraphProperties::class.java to 21, Style::class.java to 7,
            StyleSheet::class.java to 3, Comment::class.java to 6, RunAnnotations::class.java to 7,
        )
        expected.forEach { (type, count) ->
            val fields = type.declaredFields.filter {
                // Los campos `cached…` son memorias de cálculo, no datos del documento.
                !Modifier.isStatic(it.modifiers) && !it.name.endsWith("\$delegate") && !it.name.startsWith("cached")
            }
            assertEquals(count, fields.size, "${type.simpleName}: ${fields.map { it.name }}")
        }
    }
}
