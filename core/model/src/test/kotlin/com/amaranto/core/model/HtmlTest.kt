package com.amaranto.core.model

import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.io.Html
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.VerticalPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HtmlTest {
    private fun paragraphs(document: Document) = document.blocks.filterIsInstance<Paragraph>()

    @Test
    fun `titulos parrafos y entidades`() {
        val document = Html.import(
            "<html><head><title>Hola</title><style>p{color:red}</style></head><body>" +
                "<h1>Uno &amp; dos</h1><p>Texto   con\n espacios &aacute;&#233;&#x1F600;</p><h2>Sub</h2></body></html>",
        )
        val result = paragraphs(document)
        assertEquals(listOf("Uno & dos", "Texto con espacios áé😀", "Sub"), result.map { it.text })
        assertEquals(listOf("Heading1", "Normal", "Heading2"), result.map { it.styleId })
        assertEquals("Hola", Html.titleOf("<title> Hola </title>"))
    }

    @Test
    fun `formato en linea y enlaces seguros`() {
        val document = Html.import(
            "<p>a <b>negra <i>y cursiva</i></b> <a href=\"https://x.org/?a=1&amp;b=2\">enlace</a> " +
                "<a href=\"javascript:alert(1)\">malo</a> <span style=\"color:#f00;font-size:14pt\">rojo</span> " +
                "x<sup>2</sup></p>",
        )
        val runs = paragraphs(document).single().runs
        assertEquals("a negra y cursiva enlace malo rojo x2", runs.joinToString("") { it.text })
        assertEquals(true, runs.first { it.text.contains("negra") }.format.bold)
        assertEquals(true, runs.first { it.text.contains("cursiva") }.format.italic)
        assertEquals("https://x.org/?a=1&b=2", runs.first { it.text == "enlace" }.annotations.link)
        assertNull(runs.first { it.text.contains("malo") }.annotations.link)
        val red = runs.first { it.text.trim() == "rojo" }.format
        assertEquals(0xFF0000, red.color)
        assertEquals(28, red.fontSizeHalfPoints)
        assertEquals(VerticalPosition.SUPERSCRIPT, runs.last().format.verticalPosition)
    }

    @Test
    fun `listas anidadas y alineacion`() {
        val document = Html.import(
            "<ul><li>a<ol><li>uno</li><li>dos</li></ol></li><li>b</li></ul><p style=\"text-align:center\">c</p>",
        )
        val items = paragraphs(document)
        assertEquals(listOf("a", "uno", "dos", "b", "c"), items.map { it.text })
        assertEquals(listOf(0, 1, 1, 0), items.take(4).map { it.properties.numbering!!.level })
        assertEquals(Alignment.CENTER, items.last().properties.alignment)
        assertNull(items.last().properties.numbering)
        val labels = ListLabels.compute(document).values.toList()
        assertEquals(listOf("•", "1.", "2.", "•"), labels.take(4))
    }

    @Test
    fun `tablas con celdas combinadas y filas cortas`() {
        val document = Html.import(
            "<table><tr><th>A</th><th>B</th></tr><tr><td colspan=\"2\">junto</td></tr><tr><td>1</td></tr></table><p>fin</p>",
        )
        val table = document.blocks.filterIsInstance<Table>().single()
        assertEquals(2, table.columnCount)
        assertTrue(table.rows[0].isHeader)
        assertEquals(2, table.rows[1].cells.single().gridSpan)
        assertEquals(2, table.rows[2].cells.size)
        assertEquals("fin", paragraphs(document).last().text)
    }

    @Test
    fun `salto de pagina, regla y texto suelto`() {
        val document = Html.import("hola<div style=\"page-break-after: always\"></div><p>b</p><hr><pre>x\n  y</pre>")
        assertEquals(listOf("hola", "b", "x", "  y"), paragraphs(document).map { it.text })
        assertEquals(2, document.blocks.count { it === PageBreak })
    }

    @Test
    fun `html roto no falla y nunca pierde texto`() {
        val document = Html.import("<p>uno <b>dos <i>tres</p><p>cuatro <unknown>cinco</p><b")
        assertEquals("uno dos tres", paragraphs(document)[0].text)
        assertEquals("cuatro cinco", paragraphs(document)[1].text)
        assertEquals(1, Html.import("").blocks.size)
        assertFalse(Html.import("<script>alert('x')</script>").blocks.any { it is Paragraph && it.text.contains("alert") })
    }

    @Test
    fun `exportar y volver a leer conserva el contenido`() {
        val format = CharFormat(bold = true, color = 0x336699, fontSizeHalfPoints = 25, verticalPosition = VerticalPosition.SUBSCRIPT)
        val (numbering, id) = Numbering().addList(ListKind.DECIMAL)
        val list = com.amaranto.core.model.style.ParagraphProperties(numbering = com.amaranto.core.model.style.NumberingRef(id, 0))
        val nested = com.amaranto.core.model.style.ParagraphProperties(numbering = com.amaranto.core.model.style.NumberingRef(id, 1))
        val original = Document(
            sections = listOf(
                com.amaranto.core.model.page.Section(
                    listOf(
                        Paragraph(listOf(Run("Título <1> & \"2\"")), styleId = "Heading1"),
                        Paragraph(
                            listOf(
                                Run("negra", format),
                                Run(" y "),
                                Run("link", annotations = RunAnnotations(link = "https://a.org")),
                            ),
                            properties = com.amaranto.core.model.style.ParagraphProperties(alignment = Alignment.END),
                        ),
                        Paragraph(listOf(Run("uno")), properties = list),
                        Paragraph(listOf(Run("sub")), properties = nested),
                        Paragraph(listOf(Run("dos")), properties = list),
                        PageBreakParagraphFree,
                        Paragraph(listOf(Run("fin"))),
                    ),
                ),
            ),
            numbering = numbering,
        )
        val html = Html.export(original, "Prueba <x>")
        assertTrue(html.contains("<title>Prueba &lt;x&gt;</title>"))
        val back = Html.import(html)
        assertEquals(paragraphs(original).map { it.text }, paragraphs(back).map { it.text })
        val styled = paragraphs(back)[1].runs
        assertEquals(true, styled.first { it.text.trim() == "negra" }.format.bold)
        assertEquals(0x336699, styled.first { it.text.trim() == "negra" }.format.color)
        assertEquals(25, styled.first { it.text.trim() == "negra" }.format.fontSizeHalfPoints)
        assertEquals("https://a.org", styled.first { it.text.trim() == "link" }.annotations.link)
        assertEquals(Alignment.END, paragraphs(back)[1].properties.alignment)
        assertEquals(listOf(0, 1, 0), paragraphs(back).drop(2).take(3).map { it.properties.numbering!!.level })
        assertEquals(1, back.blocks.count { it === PageBreak })
    }

    private val png = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==",
    )

    @Test
    fun `imagenes incrustadas entran y salen`() {
        val data = java.util.Base64.getEncoder().encodeToString(png)
        val imported = Html.read(
            "<p>antes</p><p><img src=\"data:image/png;base64,$data\" width=\"40\" alt=\"punto\"></p>" +
                "<img src=\"https://a.org/x.png\"><img src=\"data:image/png;base64,@@@@\"><p>despues</p>",
        )
        val images = imported.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>()
        assertEquals(1, images.size)
        assertEquals(40 * 15, images[0].width)
        assertEquals(40 * 15, images[0].height)
        assertEquals("punto", images[0].altText)
        assertTrue(imported.media.getValue(images[0].mediaId).contentEquals(png))
        assertEquals(listOf("antes", "despues"), paragraphs(imported.document).map { it.text })
        val html = Html.export(imported.document, "t", imported.media)
        assertTrue(html.contains("data:image/png;base64,$data"))
        val again = Html.read(html)
        assertEquals(1, again.document.blocks.count { it is com.amaranto.core.model.block.Image })
        // Sin los bytes de la imagen no se puede escribir.
        assertFalse(Html.export(imported.document, "t").contains("<img"))
    }

    @Test
    fun `celdas combinadas hacia abajo`() {
        val document = Html.import(
            "<table><tr><td rowspan=\"2\">A</td><td>B</td></tr><tr><td>C</td></tr><tr><td>D</td><td>E</td></tr></table>",
        )
        val table = document.blocks.filterIsInstance<Table>().single()
        assertEquals(2, table.columnCount)
        assertEquals(
            listOf(VerticalMerge.RESTART, VerticalMerge.NONE),
            table.rows[0].cells.map { it.verticalMerge },
        )
        assertEquals(VerticalMerge.CONTINUE, table.rows[1].cells[0].verticalMerge)
        assertEquals("C", (table.rows[1].cells[1].blocks.single() as Paragraph).text)
        assertEquals(listOf(VerticalMerge.NONE, VerticalMerge.NONE), table.rows[2].cells.map { it.verticalMerge })
        val html = Html.export(document, "t")
        assertTrue(html.contains("rowspan=\"2\""))
        val back = Html.import(html).blocks.filterIsInstance<Table>().single()
        assertEquals(table.rows.map { r -> r.cells.map { it.verticalMerge } }, back.rows.map { r -> r.cells.map { it.verticalMerge } })
    }

    @Test
    fun `lista numerada dentro de una de vinetas conserva su formato`() {
        val document = Html.import("<ul><li>a<ol><li>uno</li><li>dos</li></ol></li></ul>")
        assertEquals(listOf("•", "1.", "2."), ListLabels.compute(document).values.toList())
    }

    private val PageBreakParagraphFree = PageBreak
}
