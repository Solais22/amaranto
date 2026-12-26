package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.page.PageColumn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SectionColumnsDocxTest {
    private val columns = """<w:cols w:num="2" w:equalWidth="0"><w:col w:w="600" w:space="100"/><w:col w:w="8660"/></w:cols>"""

    private fun read(body: String) = DocxReader.read(Samples.docx(body))

    private fun again(document: Document) = DocxReader.read(DocxWriter.write(document, emptyMap())).document

    private fun paragraphs(document: Document) = document.blocks.filterIsInstance<Paragraph>()

    private fun text(value: String) = "<w:p><w:r><w:t>$value</w:t></w:r></w:p>"

    @Test
    fun `las columnas de distinto ancho se importan y vuelven`() {
        val result = read(text("a") + "<w:sectPr>$columns</w:sectPr>")
        val expected = listOf(PageColumn(600, 100), PageColumn(8660, 0))
        assertEquals(expected, result.document.sections.single().pageSetup.unevenColumns)
        assertTrue(result.losses.isEmpty(), "${result.losses}")
        assertEquals(expected, again(result.document).sections.single().pageSetup.unevenColumns)
    }

    @Test
    fun `el salto de columna pasa al parrafo`() {
        val body = text("a") + """<w:p><w:r><w:br w:type="column"/></w:r><w:r><w:t>b</w:t></w:r></w:p><w:sectPr>$columns</w:sectPr>"""
        val document = read(body).document
        assertEquals(listOf(null, true), paragraphs(document).map { it.properties.columnBreakBefore })
        assertEquals("b", paragraphs(document)[1].text)
        assertEquals(listOf(null, true), paragraphs(again(document)).map { it.properties.columnBreakBefore })
    }

    @Test
    fun `el parrafo vacio de un salto continuo no ocupa sitio`() {
        val carrier = """<w:p><w:pPr><w:spacing w:after="0"/><w:sectPr><w:type w:val="continuous"/></w:sectPr></w:pPr></w:p>"""
        val document = read(text("a") + carrier + text("b")).document
        assertEquals(listOf("a", "b"), paragraphs(document).map { it.text })
    }

    @Test
    fun `un parrafo vacio propio al final de una seccion continua se conserva`() {
        val carrier = """<w:p><w:pPr><w:sectPr><w:type w:val="continuous"/></w:sectPr></w:pPr></w:p>"""
        val document = read(text("a") + "<w:p/>" + carrier + text("b")).document
        assertEquals(listOf("a", "", "b"), paragraphs(document).map { it.text })
        assertEquals(listOf("a", "", "b"), paragraphs(again(document)).map { it.text })
    }

    @Test
    fun `los espacios entre dibujos no parten el parrafo`() {
        val drawing = """<w:r><w:drawing><wp:anchor behindDoc="1"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
            <wp:positionV relativeFrom="paragraph"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="635000" cy="317500"/><wp:wrapNone/>
            <wp:docPr id="1" name="Forma"/><a:graphic><a:graphicData><wps:wsp><wps:spPr><a:prstGeom prst="rect"/><a:solidFill><a:srgbClr val="E3AB47"/></a:solidFill></wps:spPr></wps:wsp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r>"""
        val space = """<w:r><w:t xml:space="preserve">   </w:t></w:r>"""
        val document = read("<w:p>$drawing$space$drawing$space$drawing</w:p>").document
        assertEquals(3, document.blocks.filterIsInstance<Image>().size)
        assertEquals(1, paragraphs(document).size)
    }

    @Test
    fun `el texto de un recuadro conserva parrafos, tamanos y alineacion`() {
        fun line(value: String, size: Int) = """<w:p><w:pPr><w:jc w:val="left"/></w:pPr><w:r><w:rPr><w:sz w:val="$size"/></w:rPr><w:t>$value</w:t></w:r></w:p>"""
        val body = """<w:p><w:r><w:drawing><wp:anchor behindDoc="0"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
            <wp:positionV relativeFrom="paragraph"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="2540000" cy="635000"/><wp:wrapNone/>
            <wp:docPr id="1" name="Cuadro"/><a:graphic><a:graphicData><wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup"><wpg:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="2540000" cy="635000"/><a:chOff x="0" y="0"/><a:chExt cx="2540000" cy="635000"/></a:xfrm></wpg:grpSpPr>
            <wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="2540000" cy="635000"/></a:xfrm><a:prstGeom prst="rect"/></wps:spPr>
            <wps:txbx><w:txbxContent>${line("antes", 20)}${line("Titulo", 52)}</w:txbxContent></wps:txbx></wps:wsp><wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="635000"/><a:ext cx="635000" cy="127000"/></a:xfrm><a:prstGeom prst="rect"/><a:solidFill><a:srgbClr val="E3AB47"/></a:solidFill></wps:spPr></wps:wsp></wpg:wgp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>"""
        fun spec(document: Document) = document.blocks.filterIsInstance<Image>().mapNotNull { it.shape }.single { it.label.isNotEmpty() }
        val document = read(body).document
        for (shape in listOf(spec(document), spec(again(document)))) {
            assertEquals("antes\nTitulo", shape.label)
            assertEquals(listOf(20, 52), shape.lineSizes)
            assertTrue(shape.labelStart)
        }
    }

    @Test
    fun `el grosor del contorno es el de Word`() {
        fun body(width: Int) = """<w:p><w:r><w:drawing><wp:anchor behindDoc="0"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
            <wp:positionV relativeFrom="paragraph"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="635000" cy="317500"/><wp:wrapNone/>
            <wp:docPr id="1" name="Forma"/><a:graphic><a:graphicData><wps:wsp><wps:spPr><a:prstGeom prst="rect"/><a:ln w="$width"><a:solidFill><a:srgbClr val="B8892D"/></a:solidFill></a:ln></wps:spPr></wps:wsp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>"""
        fun stroke(document: Document) = document.blocks.filterIsInstance<Image>().single().shape!!.strokeWidth
        for ((emu, expected) in listOf(9524 to 2, 19049 to 4, 33337 to 7)) {
            val document = read(body(emu)).document
            assertEquals(expected, stroke(document))
            assertEquals(expected, stroke(again(document)))
        }
    }
}
