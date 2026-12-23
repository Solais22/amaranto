package com.amaranto.core.docx

import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.Paragraph
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HeaderShapesTest {
    private val sectPr = """<w:sectPr><w:headerReference w:type="default" r:id="rId0"/><w:pgSz w:w="12000" w:h="16000"/>
        <w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>"""

    private fun withHeader(header: String) = DocxReader.read(
        Samples.docx("""<w:p><w:r><w:t>cuerpo</w:t></w:r></w:p>$sectPr""", "header" to Samples.part("w:hdr", header)),
    )

    private fun near(expected: Int, actual: Int) = assertTrue(abs(expected - actual) <= 2, "esperado $expected, salió $actual")

    @Test
    fun `un marco VML centrado en la hoja se importa como adorno de pagina`() {
        val result = withHeader(
            """<w:p><w:r><w:pict><v:group style="position:absolute;width:300pt;height:400pt;mso-position-horizontal:center;mso-position-horizontal-relative:page;mso-position-vertical:center;mso-position-vertical-relative:page" coordorigin="0,0" coordsize="1000,1000">
                 <v:shape style="position:absolute;left:0;width:1000;height:1000" coordsize="1000,1000" path="m,l1000,r,1000l,1000,,xe" fillcolor="#e3ab47" stroked="f"/>
               </v:group></w:pict></w:r></w:p>""",
        )
        val header = assertNotNull(result.document.sections.single().header)
        val shape = header.shapes.single()
        near(3000, shape.offsetX)
        near(4000, shape.offsetY)
        near(6000, shape.width)
        near(8000, shape.height)
        assertEquals(0xFFE3AB47.toInt(), shape.shape?.fill)
        assertTrue(shape.fromPageTop)
        assertTrue(header.paragraphs.isEmpty())
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun `un marco con agujero se traza con dos recorridos de sentido contrario`() {
        val path = "m,l1000,r,1000l,1000,,xm100,100r,800l900,900r,-800l100,100xe"
        val outline = assertNotNull(VmlPath.outline(path, 1000.0, 1000.0, flipH = false, flipV = false))
        assertEquals(2, outline.split('|').size)
    }

    @Test
    fun `una orden de VML que no se sabe trazar no deja una forma a medias`() {
        assertNull(VmlPath.outline("m@0,@1l@2,@3xe", 100.0, 100.0, flipH = false, flipV = false))
        assertNull(VmlPath.outline("m,lqx,100,100xe", 100.0, 100.0, flipH = false, flipV = false))
    }

    @Test
    fun `un marco de DrawingML en el encabezado conserva su grosor y se centra`() {
        val result = withHeader(
            """<w:p><w:r><w:drawing><wp:anchor behindDoc="1"><wp:positionH relativeFrom="page"><wp:align>center</wp:align></wp:positionH>
                 <wp:positionV relativeFrom="page"><wp:align>center</wp:align></wp:positionV><wp:extent cx="3810000" cy="5080000"/>
                 <a:graphic><a:graphicData><wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="3810000" cy="5080000"/></a:xfrm>
                   <a:prstGeom prst="frame"><a:avLst><a:gd name="adj1" fmla="val 2604"/></a:avLst></a:prstGeom>
                   <a:solidFill><a:srgbClr val="E3AB47"/></a:solidFill><a:ln><a:noFill/></a:ln></wps:spPr></wps:wsp></a:graphicData></a:graphic>
               </wp:anchor></w:drawing></w:r></w:p>""",
        )
        val shape = assertNotNull(result.document.sections.single().header).shapes.single()
        assertEquals("FRAME", shape.shape?.kind)
        assertEquals(0.02604f, shape.shape?.adjust)
        near(6000, shape.width)
        near(3000, shape.offsetX)
        near(4000, shape.offsetY)
    }

    @Test
    fun `un cuadro de texto vacio de un adorno no deja aviso ni parrafos`() {
        val result = withHeader(
            """<w:p><w:r><w:pict><v:shape style="position:absolute;margin-left:0;margin-top:0;width:100pt;height:100pt" coordsize="10,10" path="m,l10,r,10l,10,,xe" fillcolor="black" stroked="f">
                 <v:textbox><w:txbxContent><w:p/></w:txbxContent></v:textbox></v:shape></w:pict></w:r></w:p>""",
        )
        val header = assertNotNull(result.document.sections.single().header)
        assertEquals(1, header.shapes.size)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun `un titulo con linea gruesa arriba y fina abajo conserva las dos`() {
        val result = DocxReader.read(
            Samples.docx(
                """<w:p><w:pPr><w:pBdr><w:top w:val="single" w:sz="24" w:space="5" w:color="262626"/><w:bottom w:val="single" w:sz="8" w:space="5" w:color="7F7F7F"/></w:pBdr></w:pPr><w:r><w:t>Objetivo</w:t></w:r></w:p>""",
            ),
        )
        val border = (result.document.blocks.first() as Paragraph).properties.border
        assertEquals(24, border?.widthEighthPoints)
        assertEquals(Border.TOP or Border.BOTTOM, border?.sides)
        assertEquals(8, border?.bottom?.widthEighthPoints)
        assertEquals(0xFF7F7F7F.toInt(), border?.bottom?.color)
        assertTrue(result.losses.isEmpty())
    }
}
