package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.FieldType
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
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.VerticalPosition
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OdtTest {
    private val png = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==",
    )

    private fun paragraphs(document: Document) = document.blocks.filterIsInstance<Paragraph>()

    private val header = "xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\" " +
        "xmlns:style=\"urn:oasis:names:tc:opendocument:xmlns:style:1.0\" " +
        "xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\" " +
        "xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\" " +
        "xmlns:draw=\"urn:oasis:names:tc:opendocument:xmlns:drawing:1.0\" " +
        "xmlns:fo=\"urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0\" " +
        "xmlns:svg=\"urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0\" " +
        "xmlns:xlink=\"http://www.w3.org/1999/xlink\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\""

    /** Arma un .odt a mano con [styles] automáticos y [body]. */
    private fun odt(body: String, styles: String = "", files: Map<String, ByteArray> = emptyMap(), type: String = OdtWriter.MimeType): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            put("mimetype", type.toByteArray())
            put(
                "content.xml",
                ("<?xml version=\"1.0\"?><office:document-content $header><office:automatic-styles>$styles</office:automatic-styles>" +
                    "<office:body><office:text>$body</office:text></office:body></office:document-content>").toByteArray(),
            )
            files.forEach { (name, bytes) -> put(name, bytes) }
        }
        return output.toByteArray()
    }

    @Test
    fun `lee texto con espacios, formato y enlaces`() {
        val file = odt(
            "<text:p>  Hola <text:span text:style-name=\"T1\">negra</text:span>   y\n  <text:a xlink:href=\"https://a.org\">enlace</text:a>" +
                "<text:a xlink:href=\"javascript:x\">malo</text:a>.<text:s text:c=\"2\"/>fin<text:tab/>x<text:line-break/>y</text:p>",
            "<style:style style:name=\"T1\" style:family=\"text\"><style:text-properties fo:font-weight=\"bold\" fo:font-style=\"italic\" fo:color=\"#ff0000\" fo:font-size=\"14pt\" style:text-position=\"super 58%\"/></style:style>",
        )
        val runs = paragraphs(OdtReader.read(file).document).single().runs
        assertEquals("Hola negra y enlacemalo.  fin\tx\ny", runs.joinToString("") { it.text })
        val bold = runs.first { it.text == "negra" }.format
        assertEquals(true, bold.bold)
        assertEquals(true, bold.italic)
        assertEquals(0xFF0000, bold.color)
        assertEquals(28, bold.fontSizeHalfPoints)
        assertEquals(VerticalPosition.SUPERSCRIPT, bold.verticalPosition)
        assertEquals("https://a.org", runs.first { it.text == "enlace" }.annotations.link)
        assertNull(runs.first { it.text.startsWith("malo") }.annotations.link)
    }

    @Test
    fun `titulos, alineacion y saltos de pagina`() {
        val file = odt(
            "<text:h text:outline-level=\"2\">Sub</text:h><text:p text:style-name=\"C\">centro</text:p>" +
                "<text:p text:style-name=\"B\"/><text:p text:style-name=\"A\">despues</text:p>",
            "<style:style style:name=\"C\" style:family=\"paragraph\"><style:paragraph-properties fo:text-align=\"center\" fo:margin-left=\"1cm\"/></style:style>" +
                "<style:style style:name=\"B\" style:family=\"paragraph\"><style:paragraph-properties fo:break-after=\"page\"/></style:style>" +
                "<style:style style:name=\"A\" style:family=\"paragraph\"><style:paragraph-properties fo:break-before=\"page\"/></style:style>",
        )
        val blocks = OdtReader.read(file).document.blocks
        assertEquals("Heading2", (blocks[0] as Paragraph).styleId)
        val center = blocks[1] as Paragraph
        assertEquals(Alignment.CENTER, center.properties.alignment)
        assertEquals(567, center.properties.indentStart)
        assertTrue(blocks[2] === PageBreak)
        assertTrue(blocks[3] === PageBreak)
        assertEquals("despues", (blocks[4] as Paragraph).text)
        assertEquals(5, blocks.size)
    }

    @Test
    fun `listas numeradas y con vinetas anidadas`() {
        val file = odt(
            "<text:list text:style-name=\"L1\"><text:list-item><text:p>uno</text:p>" +
                "<text:list><text:list-item><text:p>sub</text:p></text:list-item></text:list></text:list-item>" +
                "<text:list-item><text:p>dos</text:p></text:list-item></text:list><text:p>fuera</text:p>",
            "<text:list-style style:name=\"L1\">" +
                "<text:list-level-style-number text:level=\"1\" style:num-format=\"1\" style:num-suffix=\".\"/>" +
                "<text:list-level-style-number text:level=\"2\" style:num-format=\"a\" style:num-suffix=\")\"/>" +
                "</text:list-style>",
        )
        val document = OdtReader.read(file).document
        val items = paragraphs(document)
        assertEquals(listOf("uno", "sub", "dos", "fuera"), items.map { it.text })
        assertEquals(listOf(0, 1, 0), items.take(3).map { it.properties.numbering!!.level })
        assertNull(items[3].properties.numbering)
        assertEquals(listOf("1.", "a)", "2."), ListLabels.compute(document).values.toList())
    }

    @Test
    fun `tablas con celdas combinadas en ambos sentidos`() {
        val file = odt(
            "<table:table><table:table-column table:number-columns-repeated=\"3\"/>" +
                "<table:table-header-rows><table:table-row><table:table-cell table:number-columns-spanned=\"2\"><text:p>A</text:p></table:table-cell><table:covered-table-cell/>" +
                "<table:table-cell table:number-rows-spanned=\"2\"><text:p>B</text:p></table:table-cell></table:table-row></table:table-header-rows>" +
                "<table:table-row><table:table-cell><text:p>C</text:p></table:table-cell><table:table-cell><text:p>D</text:p></table:table-cell><table:covered-table-cell/></table:table-row></table:table>" +
                "<text:p>fin</text:p>",
        )
        val table = OdtReader.read(file).document.blocks.filterIsInstance<Table>().single()
        assertEquals(3, table.columnCount)
        assertTrue(table.rows[0].isHeader)
        assertEquals(listOf(2, 1), table.rows[0].cells.map { it.gridSpan })
        assertEquals(VerticalMerge.RESTART, table.rows[0].cells[1].verticalMerge)
        assertEquals(listOf("C", "D"), table.rows[1].cells.take(2).map { (it.blocks.single() as Paragraph).text })
        assertEquals(VerticalMerge.CONTINUE, table.rows[1].cells[2].verticalMerge)
    }

    @Test
    fun `imagenes, notas y archivos que no valen`() {
        val file = odt(
            "<text:p>antes<draw:frame svg:width=\"2cm\" svg:height=\"1cm\"><draw:image xlink:href=\"Pictures/a.png\"/><svg:desc>punto</svg:desc></draw:frame>despues" +
                "<text:note text:note-class=\"footnote\"><text:note-citation>9</text:note-citation><text:note-body><text:p>la nota</text:p></text:note-body></text:note></text:p>" +
                "<text:p><draw:frame><draw:image xlink:href=\"../secreto.png\"/></draw:frame></text:p>",
            files = mapOf("Pictures/a.png" to png),
        )
        val imported = OdtReader.read(file)
        val blocks = imported.document.blocks
        assertEquals("antes", (blocks[0] as Paragraph).text)
        val image = blocks[1] as Image
        assertEquals(1134, image.width)
        assertEquals("punto", image.altText)
        assertTrue(imported.media.getValue(image.mediaId).contentEquals(png))
        val after = blocks[2] as Paragraph
        assertEquals(FieldType.FOOTNOTE, after.runs.last().field)
        assertEquals("la nota", after.runs.last().note)
        // La imagen con ruta fuera del archivo no entra: queda solo su párrafo vacío.
        assertEquals(4, blocks.size)
        assertTrue(blocks.filterIsInstance<Image>().size == 1)
        assertFailsWith<DocxException> { OdtReader.read("no es un zip".toByteArray()) }
        assertFailsWith<DocxException> { OdtReader.read(odt("", type = "application/vnd.oasis.opendocument.spreadsheet")) }
    }

    @Test
    fun `escribe un archivo bien formado`() {
        val document = Document(sections = listOf(Section(listOf(Paragraph(listOf(Run("hola")))))))
        val bytes = OdtWriter.write(document, title = "Prueba")
        val names = ArrayList<String>()
        var first: Pair<String, Int>? = null
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                names.add(entry.name)
                if (first == null) first = entry.name to entry.method
            }
        }
        assertEquals("mimetype" to ZipEntry.STORED, first)
        assertTrue(names.containsAll(listOf("content.xml", "styles.xml", "meta.xml", "META-INF/manifest.xml")))
        assertEquals("Prueba", OdtReader.read(bytes).title)
    }

    @Test
    fun `exportar y volver a leer conserva el contenido`() {
        val format = CharFormat(bold = true, italic = true, underline = true, color = 0x336699, fontFamily = "Georgia", fontSizeHalfPoints = 25, highlight = 0xFFFF00)
        val (numbering, id) = Numbering().addList(ListKind.DECIMAL)
        val level0 = ParagraphProperties(numbering = NumberingRef(id, 0))
        val level1 = ParagraphProperties(numbering = NumberingRef(id, 1))
        val cell = { text: String, span: Int, merge: VerticalMerge ->
            TableCell(listOf(Paragraph(listOf(Run(text)))), gridSpan = span, verticalMerge = merge)
        }
        val table = Table(
            listOf(2000, 3000, 4000),
            listOf(
                TableRow(listOf(cell("A", 2, VerticalMerge.NONE), cell("B", 1, VerticalMerge.RESTART)), isHeader = true),
                TableRow(listOf(cell("C", 1, VerticalMerge.NONE), cell("D", 1, VerticalMerge.NONE), cell("", 1, VerticalMerge.CONTINUE))),
            ),
        )
        val original = Document(
            sections = listOf(
                Section(
                    listOf(
                        Paragraph(listOf(Run("Título & <1>")), styleId = "Heading1"),
                        Paragraph(
                            listOf(Run("negra", format), Run(" y  dos "), Run("link", annotations = RunAnnotations(link = "https://a.org")), Run("1", field = FieldType.FOOTNOTE, note = "pie")),
                            properties = ParagraphProperties(alignment = Alignment.END, indentStart = 720, spaceAfter = 240),
                        ),
                        Paragraph(listOf(Run("uno")), properties = level0),
                        Paragraph(listOf(Run("sub")), properties = level1),
                        Paragraph(listOf(Run("dos")), properties = level0),
                        PageBreak,
                        Image("m1", 3000, 1500, altText = "punto"),
                        table,
                        Paragraph(listOf(Run("lí nea\nsegunda\ttab"))),
                    ),
                    PageSetup(orientation = Orientation.LANDSCAPE),
                ),
            ),
            numbering = numbering,
        )
        val back = OdtReader.read(OdtWriter.write(original, mapOf("m1" to png), "t"))
        val read = back.document
        assertEquals(paragraphs(original).map { it.text }, paragraphs(read).map { it.text })
        assertEquals("Heading1", paragraphs(read)[0].styleId)
        val runs = paragraphs(read)[1].runs
        val styled = runs.first { it.text.startsWith("negra") }.format
        assertEquals(format.copy(highlight = format.highlight), styled)
        assertEquals("https://a.org", runs.first { it.text == "link" }.annotations.link)
        assertEquals("pie", runs.last().note)
        assertEquals(Alignment.END, paragraphs(read)[1].properties.alignment)
        assertEquals(720, paragraphs(read)[1].properties.indentStart)
        assertEquals(240, paragraphs(read)[1].properties.spaceAfter)
        assertEquals(listOf(0, 1, 0), paragraphs(read).drop(2).take(3).map { it.properties.numbering!!.level })
        assertEquals(listOf("1.", "a.", "2."), ListLabels.compute(read).values.toList())
        assertEquals(1, read.blocks.count { it === PageBreak })
        val image = read.blocks.filterIsInstance<Image>().single()
        assertEquals(3000, image.width)
        assertEquals("punto", image.altText)
        assertTrue(back.media.getValue(image.mediaId).contentEquals(png))
        val readTable = read.blocks.filterIsInstance<Table>().single()
        assertEquals(table.columnWidths, readTable.columnWidths)
        assertEquals(table.rows.map { r -> r.cells.map { it.gridSpan to it.verticalMerge } }, readTable.rows.map { r -> r.cells.map { it.gridSpan to it.verticalMerge } })
        assertTrue(readTable.rows[0].isHeader)
        assertEquals(Orientation.LANDSCAPE, read.sections.single().pageSetup.orientation)
    }
}
