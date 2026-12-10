package com.amaranto.core.model

import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.io.Rtf
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.VerticalPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RtfTest {
    private fun paragraphs(document: Document) = document.blocks.filterIsInstance<Paragraph>()

    @Test
    fun `texto con acentos en hexadecimal y unicode`() {
        val document = Rtf.import("{\\rtf1\\ansi\\ansicpg1252\\deff0 {\\fonttbl{\\f0 Arial;}}Ma\\'f1ana \\u8364?uro \\u-10179?\\u-8704? y 100\\'25\\par fin}")
        assertEquals(listOf("Mañana €uro 😀 y 100%", "fin"), paragraphs(document).map { it.text })
    }

    @Test
    fun `formato de caracter con grupos y tabla de colores`() {
        val document = Rtf.import(
            "{\\rtf1{\\fonttbl{\\f0 Arial;}{\\f1 Courier New;}}{\\colortbl;\\red255\\green0\\blue0;}" +
                "\\pard a {\\b negra {\\i y cursiva}} {\\cf1\\fs40 roja}{\\f1  mono} x{\\super 2}\\par}",
        )
        val runs = paragraphs(document).single().runs
        assertEquals("a negra y cursiva roja mono x2", runs.joinToString("") { it.text })
        assertEquals(true, runs.first { it.text.contains("negra") }.format.bold)
        assertEquals(true, runs.first { it.text.contains("cursiva") }.format.italic)
        assertNull(runs.first { it.text == "a " }.format.bold)
        val red = runs.first { it.text.contains("roja") }.format
        assertEquals(0xFF0000, red.color)
        assertEquals(40, red.fontSizeHalfPoints)
        assertEquals("Courier New", runs.first { it.text.contains("mono") }.format.fontFamily)
        assertEquals(VerticalPosition.SUPERSCRIPT, runs.last().format.verticalPosition)
    }

    @Test
    fun `alineacion, titulos y saltos`() {
        val document = Rtf.import("{\\rtf1\\pard\\qc\\outlinelevel1\\b\\fs28 Titulo\\par\\pard\\plain uno\\line dos\\tab tres\\page\\pard otro\\par}")
        val blocks = document.blocks
        assertEquals("Heading2", (blocks[0] as Paragraph).styleId)
        assertEquals(Alignment.CENTER, (blocks[0] as Paragraph).properties.alignment)
        assertNull((blocks[0] as Paragraph).runs.single().format.bold)
        assertEquals("uno\ndos\ttres", (blocks[1] as Paragraph).text)
        assertTrue(blocks[2] === PageBreak)
        assertEquals("otro", (blocks[3] as Paragraph).text)
    }

    @Test
    fun `listas por texto de etiqueta`() {
        val document = Rtf.import(
            "{\\rtf1\\pard\\li720\\fi-360{\\pntext 1.\\tab}uno\\par\\pard\\li1440\\fi-360{\\pntext a.\\tab}sub\\par" +
                "\\pard\\li720{\\pntext 2.\\tab}dos\\par\\pard fuera\\par}",
        )
        val items = paragraphs(document)
        assertEquals(listOf("uno", "sub", "dos", "fuera"), items.map { it.text })
        assertEquals(listOf(0, 1, 0), items.take(3).map { it.properties.numbering!!.level })
        assertNull(items[3].properties.numbering)
        assertEquals(listOf("1.", "a.", "2."), ListLabels.compute(document).values.toList())
    }

    @Test
    fun `tablas`() {
        val document = Rtf.import(
            "{\\rtf1\\trowd\\cellx3000\\cellx9000\\pard\\intbl A\\cell\\pard\\intbl B\\cell\\row" +
                "\\trowd\\cellx3000\\cellx9000\\pard\\intbl 1\\cell\\pard\\intbl 2\\cell\\row\\pard despues\\par}",
        )
        val table = document.blocks.filterIsInstance<Table>().single()
        assertEquals(listOf(3000, 6000), table.columnWidths)
        assertEquals(2, table.rows.size)
        assertEquals("B", (table.rows[0].cells[1].blocks.single() as Paragraph).text)
        assertEquals("despues", (document.blocks.last() as Paragraph).text)
    }

    @Test
    fun `enlaces y destinos desconocidos`() {
        val document = Rtf.import(
            "{\\rtf1{\\*\\generator Algo;}{\\info{\\title Mi doc}}ver {\\field{\\*\\fldinst HYPERLINK \"https://a.org\"}{\\fldrslt aqui}} " +
                "{\\field{\\*\\fldinst HYPERLINK \"javascript:x\"}{\\fldrslt malo}}{\\pict\\jpegblip 0102}{\\*\\oculto secreto} fin\\par}",
        )
        val runs = paragraphs(document).single().runs
        assertEquals("ver aqui malo fin", runs.joinToString("") { it.text })
        assertEquals("https://a.org", runs.first { it.text == "aqui" }.annotations.link)
        assertNull(runs.first { it.text.contains("malo") }.annotations.link)
        assertEquals("Mi doc", Rtf.titleOf("{\\rtf1{\\info{\\title Mi doc}}}"))
    }

    @Test
    fun `archivo roto o de texto no falla`() {
        assertEquals(1, Rtf.import("").blocks.size)
        assertEquals("hola", paragraphs(Rtf.import("hola")).single().text)
        assertEquals("abc", paragraphs(Rtf.import("{\\rtf1 abc")).single().text)
        Rtf.import("{\\rtf1 \\u \\' \\")
        assertTrue(Rtf.looksLikeRtf("{\\rtf1".toByteArray()))
    }

    @Test
    fun `exportar y volver a leer conserva el contenido`() {
        val format = CharFormat(bold = true, italic = true, color = 0x336699, fontFamily = "Georgia", fontSizeHalfPoints = 26, highlight = 0xFFFF00)
        val (numbering, id) = Numbering().addList(ListKind.DECIMAL)
        val level0 = ParagraphProperties(numbering = NumberingRef(id, 0))
        val level1 = ParagraphProperties(numbering = NumberingRef(id, 1))
        val original = Document(
            sections = listOf(
                Section(
                    listOf(
                        Paragraph(listOf(Run("Título {raro} \\ ñ € 😀")), styleId = "Heading1"),
                        Paragraph(
                            listOf(Run("negra", format), Run(" y "), Run("link", annotations = RunAnnotations(link = "https://a.org"))),
                            properties = ParagraphProperties(alignment = Alignment.END),
                        ),
                        Paragraph(listOf(Run("uno")), properties = level0),
                        Paragraph(listOf(Run("sub")), properties = level1),
                        Paragraph(listOf(Run("dos")), properties = level0),
                        PageBreak,
                        Paragraph(listOf(Run("línea\nsegunda\ttab"))),
                    ),
                ),
            ),
            numbering = numbering,
        )
        val rtf = Rtf.export(original, "Prueba")
        assertTrue(rtf.all { it.code < 128 }, "el archivo es solo ASCII")
        assertEquals("Prueba", Rtf.titleOf(rtf))
        val back = Rtf.import(rtf)
        assertEquals(paragraphs(original).map { it.text }, paragraphs(back).map { it.text })
        assertEquals("Heading1", paragraphs(back)[0].styleId)
        val runs = paragraphs(back)[1].runs
        val styled = runs.first { it.text == "negra" }.format
        assertEquals(format, styled.copy(fontSizeHalfPoints = styled.fontSizeHalfPoints))
        assertEquals("https://a.org", runs.first { it.text == "link" }.annotations.link)
        assertEquals(Alignment.END, paragraphs(back)[1].properties.alignment)
        assertEquals(listOf(0, 1, 0), paragraphs(back).drop(2).take(3).map { it.properties.numbering!!.level })
        assertEquals(listOf("1.", "a.", "2."), ListLabels.compute(back).values.toList())
        assertEquals(1, back.blocks.count { it === PageBreak })
    }

    @Test
    fun `tabla exportada vuelve igual`() {
        val table = Table(
            listOf(3000, 6000),
            listOf(
                com.amaranto.core.model.block.TableRow(listOf(com.amaranto.core.model.block.TableCell(listOf(Paragraph(listOf(Run("A"))))), com.amaranto.core.model.block.TableCell(listOf(Paragraph(listOf(Run("B"))))))),
                com.amaranto.core.model.block.TableRow(listOf(com.amaranto.core.model.block.TableCell(listOf(Paragraph(listOf(Run("1"))))), com.amaranto.core.model.block.TableCell(listOf(Paragraph(listOf(Run("2"), Run("x"))))))),
            ),
        )
        val original = Document(sections = listOf(Section(listOf(table, Paragraph(listOf(Run("fin")))))))
        val back = Rtf.import(Rtf.export(original, "t"))
        val read = back.blocks.filterIsInstance<Table>().single()
        assertEquals(table.columnWidths, read.columnWidths)
        assertEquals(listOf("A", "B", "1", "2x"), read.rows.flatMap { r -> r.cells.map { (it.blocks.single() as Paragraph).text } })
        assertEquals("fin", (back.blocks.last() as Paragraph).text)
    }

    private val png = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==",
    )

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    @Test
    fun `imagenes de Word con copia no se duplican`() {
        val imported = Rtf.read(
            "{\\rtf1\\pard\\qc antes\\par {\\*\\shppict{\\pict\\pngblip\\picwgoal1500\\pichgoal600 ${hex(png)}}}" +
                "{\\*\\nonshppict{\\pict\\wmetafile8 0102}}\\par\\pard despues\\par}",
        )
        val blocks = imported.document.blocks
        assertEquals(3, blocks.size)
        val image = blocks[1] as com.amaranto.core.model.block.Image
        assertEquals(1500, image.width)
        assertEquals(600, image.height)
        assertTrue(imported.media.getValue(image.mediaId).contentEquals(png))
        assertEquals("despues", (blocks[2] as Paragraph).text)
    }

    @Test
    fun `imagen exportada vuelve y una corrupta se ignora`() {
        val image = com.amaranto.core.model.block.Image("m1", 3000, 1500)
        val original = Document(sections = listOf(Section(listOf(Paragraph(listOf(Run("a"))), image, Paragraph(listOf(Run("b")))))))
        val rtf = Rtf.export(original, "t", mapOf("m1" to png))
        assertTrue(rtf.all { it.code < 128 })
        val back = Rtf.read(rtf)
        val read = back.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>().single()
        assertEquals(3000, read.width)
        assertEquals(1500, read.height)
        assertEquals(listOf("a", "b"), paragraphs(back.document).map { it.text })
        assertTrue(back.media.getValue(read.mediaId).contentEquals(png))
        assertEquals(0, Rtf.read("{\\rtf1{\\pict\\pngblip 00ff00}}").document.blocks.count { it is com.amaranto.core.model.block.Image })
        assertFalse(Rtf.export(original, "t").contains("pict"))
    }

    @Test
    fun `celdas combinadas en ambos sentidos`() {
        val cell = { text: String, span: Int, merge: com.amaranto.core.model.block.VerticalMerge ->
            com.amaranto.core.model.block.TableCell(listOf(Paragraph(listOf(Run(text)))), gridSpan = span, verticalMerge = merge)
        }
        val none = com.amaranto.core.model.block.VerticalMerge.NONE
        val table = Table(
            listOf(2000, 3000, 4000),
            listOf(
                com.amaranto.core.model.block.TableRow(listOf(cell("A", 2, none), cell("B", 1, com.amaranto.core.model.block.VerticalMerge.RESTART))),
                com.amaranto.core.model.block.TableRow(listOf(cell("C", 1, none), cell("D", 1, none), cell("", 1, com.amaranto.core.model.block.VerticalMerge.CONTINUE))),
            ),
        )
        val back = Rtf.import(Rtf.export(Document(sections = listOf(Section(listOf(table)))), "t")).blocks.filterIsInstance<Table>().single()
        assertEquals(table.columnWidths, back.columnWidths)
        assertEquals(listOf(2, 1), back.rows[0].cells.map { it.gridSpan })
        assertEquals(listOf("A", "B"), back.rows[0].cells.map { (it.blocks.single() as Paragraph).text })
        assertEquals(com.amaranto.core.model.block.VerticalMerge.RESTART, back.rows[0].cells[1].verticalMerge)
        assertEquals(com.amaranto.core.model.block.VerticalMerge.CONTINUE, back.rows[1].cells[2].verticalMerge)
        assertEquals(3, back.rows[1].cells.size)
    }
}
