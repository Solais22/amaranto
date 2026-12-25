package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReservedDrawingsTest {
    private fun anchor(wrap: String, shape: String, name: String = "Grupo 1") =
        """<w:p><w:r><w:drawing><wp:anchor behindDoc="0"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
             <wp:positionV relativeFrom="paragraph"><wp:posOffset>-9525</wp:posOffset></wp:positionV><wp:extent cx="1270000" cy="635000"/>
             <wp:$wrap/><wp:docPr id="1" name="$name"/><a:graphic><a:graphicData><wps:wsp>$shape</wps:wsp></a:graphicData></a:graphic>
           </wp:anchor></w:drawing></w:r></w:p>"""

    private fun preset(name: String, line: String = "<a:ln><a:noFill/></a:ln>", fill: String = """<a:solidFill><a:srgbClr val="E3AB47"/></a:solidFill>""") =
        """<wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1270000" cy="635000"/></a:xfrm><a:prstGeom prst="$name"/>$fill$line</wps:spPr>"""

    private fun read(body: String) = DocxReader.read(Samples.docx(body))

    private fun shapes(document: Document) = document.blocks.filterIsInstance<Image>()

    @Test
    fun `arriba y abajo se importa como banda que aparta el texto`() {
        val image = shapes(read(anchor("wrapTopAndBottom", preset("rect"))).document).single()
        assertEquals(TextReserve.BAND, image.reserve)
        assertEquals(TextWrap.IN_FRONT, image.wrap)
    }

    @Test
    fun `sin ajuste no aparta el texto`() {
        assertEquals(TextReserve.NONE, shapes(read(anchor("wrapNone", preset("rect"))).document).single().reserve)
    }

    @Test
    fun `un conector con punta de flecha se importa y no avisa`() {
        val line = """<a:ln w="19050"><a:solidFill><a:srgbClr val="000000"/></a:solidFill><a:tailEnd type="triangle"/></a:ln>"""
        val result = read(anchor("wrapNone", preset("straightConnector1", line, fill = "")))
        val image = shapes(result.document).single()
        assertEquals(2, image.shape?.outline?.split('|')?.size)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun `una flecha de bloque conserva su forma`() {
        assertEquals("BLOCK_DOWN", shapes(read(anchor("wrapNone", preset("downArrow"))).document).single().shape?.kind)
    }

    @Test
    fun `la banda vuelve igual despues de guardar en docx`() {
        val original = read(anchor("wrapTopAndBottom", preset("rect"), "Grupo 1 grupo:4") + "<w:p/>").document
        val back = DocxReader.read(DocxWriter.write(original, emptyMap())).document
        assertEquals(shapes(original).map { it.reserve to it.group }, shapes(back).map { it.reserve to it.group })
        assertEquals(original.blocks.count { it is Paragraph }, back.blocks.count { it is Paragraph })
    }
}
