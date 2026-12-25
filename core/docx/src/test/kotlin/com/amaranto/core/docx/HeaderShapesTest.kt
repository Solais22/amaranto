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

    /** Un documento con un encabezado que lleva la imagen `logo.png` (su relación propia en el encabezado). */
    private fun withLogo(header: String): DocxImport = DocxReader.read(
        Samples.zip(
            "word/document.xml" to Samples.part("w:document", "<w:body><w:p><w:r><w:t>cuerpo</w:t></w:r></w:p>$sectPr</w:body>"),
            "word/_rels/document.xml.rels" to """<Relationships><Relationship Id="rId0" Type="http://x/relationships/header" Target="header.xml"/></Relationships>""",
            "word/header.xml" to Samples.part("w:hdr", header),
            "word/_rels/header.xml.rels" to """<Relationships><Relationship Id="rId1" Type="http://x/relationships/image" Target="media/logo.png"/></Relationships>""",
            "word/media/logo.png" to "datos-del-logo",
        ),
    )

    private val logoGraphic = """<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
        <pic:blipFill><a:blip r:embed="rId1"/></pic:blipFill><pic:spPr><a:prstGeom prst="rect"/></pic:spPr></pic:pic></a:graphicData></a:graphic>"""

    @Test
    fun `un logotipo anclado en el encabezado queda donde lo puso Word`() {
        val result = withLogo(
            """<w:p><w:r><w:drawing><wp:anchor behindDoc="0"><wp:positionH relativeFrom="page"><wp:posOffset>1000000</wp:posOffset></wp:positionH>
                 <wp:positionV relativeFrom="page"><wp:posOffset>500000</wp:posOffset></wp:positionV>
                 <wp:extent cx="2000000" cy="1000000"/><wp:docPr id="1" name="Logo" descr="Mi logo"/>$logoGraphic</wp:anchor></w:drawing></w:r></w:p>""",
        )
        val shape = assertNotNull(result.document.sections.single().header).shapes.single()
        near(1575, shape.offsetX)
        near(787, shape.offsetY)
        near(3150, shape.width)
        assertTrue(shape.fromPageTop)
        assertNull(shape.shape)
        assertEquals("Mi logo", shape.altText)
        assertTrue(result.media.containsKey(shape.mediaId))
    }

    @Test
    fun `un logotipo en la linea del texto se coloca arriba segun la alineacion`() {
        val result = withLogo(
            """<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:drawing><wp:inline><wp:extent cx="1270000" cy="635000"/>
                 <wp:docPr id="1" name="Logo"/>$logoGraphic</wp:inline></w:drawing></w:r></w:p>""",
        )
        val shape = assertNotNull(result.document.sections.single().header).shapes.single()
        // La hoja mide 12000 twips y el logotipo 2000: queda centrado.
        near(5000, shape.offsetX)
        near(720, shape.offsetY)
    }

    @Test
    fun `una raya en la linea del texto se importa como una barra y no da aviso`() {
        val result = DocxReader.read(
            Samples.docx(
                """<w:p><w:r><w:drawing><wp:inline><wp:extent cx="6350000" cy="0"/><wp:docPr id="2" name="Straight Connector 2"/>
                     <a:graphic><a:graphicData uri="http://schemas.microsoft.com/office/word/2010/wordprocessingShape"><wps:wsp><wps:spPr>
                     <a:xfrm><a:off x="0" y="0"/><a:ext cx="6350000" cy="0"/></a:xfrm><a:prstGeom prst="line"><a:avLst/></a:prstGeom>
                     <a:ln w="44450"><a:solidFill><a:srgbClr val="C0504D"/></a:solidFill></a:ln></wps:spPr></wps:wsp></a:graphicData></a:graphic>
                     </wp:inline></w:drawing></w:r></w:p><w:p><w:r><w:t>texto</w:t></w:r></w:p>""",
            ),
        )
        val bar = result.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>().single()
        assertEquals(10000, bar.width)
        assertEquals(70, bar.height)
        assertEquals(0xFFC0504D.toInt(), bar.shape?.fill)
        assertTrue(result.losses.isEmpty())
        // El párrafo que sostenía la raya sigue ahí, con su altura.
        assertEquals(3, result.document.blocks.size)
    }

    @Test
    fun `el espaciado contextual de un estilo se lee`() {
        val result = DocxReader.read(
            Samples.docx(
                """<w:p><w:pPr><w:pStyle w:val="Lista"/></w:pPr><w:r><w:t>a</w:t></w:r></w:p>""",
                "styles" to Samples.part(
                    "w:styles",
                    """<w:style w:type="paragraph" w:styleId="Lista"><w:name w:val="Lista"/><w:pPr><w:contextualSpacing/></w:pPr></w:style>""",
                ),
            ),
        )
        val style = result.document.styles["Lista"]
        assertEquals(true, style?.paragraphProperties?.contextualSpacing)
    }

    @Test
    fun `un grupo girado gira sus piezas sobre el centro del grupo`() {
        val shape = """<wps:wsp><wps:spPr><a:xfrm><a:off x="%X%" y="0"/><a:ext cx="1000000" cy="1000000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
            <a:solidFill><a:srgbClr val="FF0000"/></a:solidFill></wps:spPr></wps:wsp>"""
        val result = DocxReader.read(
            Samples.docx(
                """<w:p><w:r><w:drawing><wp:anchor behindDoc="1"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
                     <wp:positionV relativeFrom="paragraph"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="3000000" cy="1000000"/>
                     <wp:docPr id="1" name="Grupo"/><a:graphic><a:graphicData uri="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup">
                     <wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup"><wpg:grpSpPr><a:xfrm rot="5400000"><a:off x="0" y="0"/><a:ext cx="3000000" cy="1000000"/><a:chOff x="0" y="0"/><a:chExt cx="3000000" cy="1000000"/></a:xfrm></wpg:grpSpPr>
                     ${shape.replace("%X%", "0")}${shape.replace("%X%", "2000000")}</wpg:wgp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>""",
            ),
        )
        val pieces = result.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>()
        assertEquals(2, pieces.size)
        // Un cuarto de vuelta: las dos piezas quedan una sobre otra en vertical, no una junto a otra.
        assertEquals(pieces[0].offsetX, pieces[1].offsetX)
        assertTrue(pieces[1].offsetY - pieces[0].offsetY > 2000)
        assertEquals(90, pieces[0].rotationDegrees)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun `un circulo en la linea del texto se importa como forma suelta`() {
        val result = DocxReader.read(
            Samples.docx(
                """<w:p><w:r><w:drawing><wp:inline><wp:extent cx="1000000" cy="1000000"/><wp:docPr id="3" name="Oval 3"/>
                     <a:graphic><a:graphicData uri="http://schemas.microsoft.com/office/word/2010/wordprocessingShape"><wps:wsp><wps:spPr>
                     <a:xfrm><a:off x="0" y="0"/><a:ext cx="1000000" cy="1000000"/></a:xfrm><a:prstGeom prst="ellipse"><a:avLst/></a:prstGeom>
                     <a:solidFill><a:srgbClr val="00AA00"/></a:solidFill></wps:spPr></wps:wsp></a:graphicData></a:graphic>
                     </wp:inline></w:drawing></w:r></w:p>""",
            ),
        )
        val oval = result.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>().single()
        assertEquals("OVAL", oval.shape?.kind)
        assertEquals(1575, oval.width)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun `el texto de un grupo en la linea va dentro de su pildora y no en una tabla`() {
        val result = DocxReader.read(
            Samples.docx(
                """<w:p><w:pPr><w:ind w:left="2880"/></w:pPr><w:r><w:drawing><wp:inline><wp:extent cx="1143000" cy="419100"/><wp:docPr id="4" name="Group 4"/>
                     <a:graphic><a:graphicData uri="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup">
                     <wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup"><wpg:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1143000" cy="419100"/><a:chOff x="0" y="0"/><a:chExt cx="1143000" cy="419100"/></a:xfrm></wpg:grpSpPr>
                     <wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1143000" cy="419100"/></a:xfrm><a:prstGeom prst="roundRect"><a:avLst/></a:prstGeom><a:solidFill><a:srgbClr val="FFF2D5"/></a:solidFill></wps:spPr></wps:wsp>
                     <wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1143000" cy="419100"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></wps:spPr>
                     <wps:txbx><w:txbxContent><w:p><w:r><w:rPr><w:color w:val="4A340F"/></w:rPr><w:t>Abrahán</w:t></w:r></w:p></w:txbxContent></wps:txbx></wps:wsp>
                     </wpg:wgp></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>""",
            ),
        )
        val blocks = result.document.blocks
        assertTrue(blocks.none { it is com.amaranto.core.model.block.Table })
        val pill = blocks.filterIsInstance<com.amaranto.core.model.block.Image>().single()
        assertEquals("Abrahán", pill.shape?.label)
        assertEquals(0xFF4A340F.toInt(), pill.shape?.labelColor)
        // La sangría del párrafo (2880 twips) desplaza la píldora.
        assertEquals(2880, pill.offsetX)
    }

    @Test
    fun `dos grupos en la misma linea no se encimen`() {
        fun chip(name: String) = """<w:r><w:drawing><wp:inline><wp:extent cx="1143000" cy="419100"/><wp:docPr id="4" name="$name"/>
             <a:graphic><a:graphicData uri="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup">
             <wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup"><wpg:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1143000" cy="419100"/><a:chOff x="0" y="0"/><a:chExt cx="1143000" cy="419100"/></a:xfrm></wpg:grpSpPr>
             <wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1143000" cy="419100"/></a:xfrm><a:prstGeom prst="roundRect"><a:avLst/></a:prstGeom><a:solidFill><a:srgbClr val="FFF2D5"/></a:solidFill></wps:spPr></wps:wsp>
             </wpg:wgp></a:graphicData></a:graphic></wp:inline></w:drawing></w:r>"""
        val result = DocxReader.read(Samples.docx("<w:p>${chip("A")}${chip("B")}</w:p>"))
        val pills = result.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>()
        assertEquals(2, pills.size)
        assertTrue(pills[1].offsetX - pills[0].offsetX >= pills[0].width)
    }

    private fun headerBox(fill: String, text: String) = withHeader(
        """<w:p><w:r><w:drawing><wp:anchor behindDoc="0"><wp:positionH relativeFrom="page"><wp:posOffset>720000</wp:posOffset></wp:positionH>
             <wp:positionV relativeFrom="page"><wp:posOffset>360000</wp:posOffset></wp:positionV><wp:extent cx="2160000" cy="360000"/>
             <wp:docPr id="7" name="Titulo"/>
             <a:graphic><a:graphicData><wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="2160000" cy="360000"/></a:xfrm>
               <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>$fill<a:ln><a:noFill/></a:ln></wps:spPr>
               <wps:txbx><w:txbxContent><w:p><w:r><w:t>$text</w:t></w:r></w:p></w:txbxContent></wps:txbx></wps:wsp></a:graphicData></a:graphic>
           </wp:anchor></w:drawing></w:r></w:p>""",
    )

    @Test
    fun `un cuadro de texto con relleno en el encabezado es una forma con su texto`() {
        val result = headerBox("""<a:solidFill><a:srgbClr val="E3AB47"/></a:solidFill>""", "Informe anual")
        val header = assertNotNull(result.document.sections.single().header)
        val shape = header.shapes.single()
        assertEquals("Informe anual", shape.shape?.label)
        near(1134, shape.offsetX)
        near(567, shape.offsetY)
        assertTrue(header.paragraphs.none { it.runs.isNotEmpty() })
    }

    @Test
    fun `un cuadro de texto sin relleno en el encabezado conserva el texto en su sitio`() {
        val result = headerBox("<a:noFill/>", "Capitulo uno")
        val shape = assertNotNull(result.document.sections.single().header).shapes.single()
        assertEquals("Capitulo uno", shape.shape?.label)
        assertEquals(null, shape.shape?.fill)
        near(1134, shape.offsetX)
    }
}
