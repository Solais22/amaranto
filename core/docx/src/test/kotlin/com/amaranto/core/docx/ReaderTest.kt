package com.amaranto.core.docx

import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.list.NumberFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.references.Footnotes
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** XML escrito como lo escribe Word, con las cosas que Amaranto no produce. */
class ReaderTest {

    private fun body(content: String, vararg parts: Pair<String, String>) =
        DocxReader.read(Samples.docx(content, *parts))

    private fun paragraphs(import: DocxImport) = import.document.blocks.filterIsInstance<Paragraph>()

    @Test
    fun unSubrayadoDeTituloSoloDibujaElLadoDeAbajo() {
        val result = body(
            """<w:p><w:pPr><w:pBdr><w:bottom w:val="single" w:sz="24" w:space="8" w:color="F05535"/></w:pBdr></w:pPr><w:r><w:t>Hola</w:t></w:r></w:p>""",
        )
        val border = paragraphs(result).first().properties.border
        assertEquals(com.amaranto.core.model.block.Border.BOTTOM, border?.sides)
        assertEquals(24, border?.widthEighthPoints)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun estilosEnOtroIdiomaSeReconocenPorSuNombre() {
        val styles = """
            <w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:asciiTheme="minorHAnsi"/><w:sz w:val="24"/></w:rPr></w:rPrDefault></w:docDefaults>
            <w:style w:type="paragraph" w:default="1" w:styleId="a"><w:name w:val="Normal"/></w:style>
            <w:style w:type="paragraph" w:styleId="Ttulo1"><w:name w:val="heading 1"/><w:basedOn w:val="a"/><w:next w:val="a"/>
              <w:rPr><w:rFonts w:asciiTheme="majorHAnsi"/><w:b/></w:rPr></w:style>
            <w:style w:type="paragraph" w:styleId="Normal"><w:name w:val="Raro"/></w:style>
        """
        val theme = """<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:themeElements><a:fontScheme name="x">
            <a:majorFont><a:latin typeface="Cambria"/></a:majorFont><a:minorFont><a:latin typeface="Calibri"/></a:minorFont>
            </a:fontScheme></a:themeElements></a:theme>"""
        val result = body(
            """<w:p><w:pPr><w:pStyle w:val="Ttulo1"/></w:pPr><w:r><w:t>T</w:t></w:r></w:p>
               <w:p><w:r><w:t>cuerpo</w:t></w:r></w:p><w:p><w:pPr><w:pStyle w:val="Normal"/></w:pPr></w:p>""",
            "styles" to Samples.part("w:styles", styles),
            "theme" to theme,
        )
        val sheet = result.document.styles
        val (title, text, strange) = paragraphs(result)
        assertEquals("Heading1", title.styleId)
        assertEquals("Título 1", sheet["Heading1"]?.name)
        assertEquals("Normal", sheet["Heading1"]?.basedOn)
        assertEquals(0, sheet["Heading1"]?.paragraphProperties?.outlineLevel)
        assertEquals("Cambria", sheet["Heading1"]?.charFormat?.fontFamily)
        assertEquals("Calibri", sheet.defaultCharFormat.fontFamily)
        assertEquals(24, sheet.defaultCharFormat.fontSizeHalfPoints)
        assertEquals("Normal", text.styleId)
        assertEquals("Normal_2", strange.styleId)
        assertEquals("Raro", sheet["Normal_2"]?.name)
        assertTrue("Heading3" in sheet.styles)
    }

    @Test
    fun sinListaDeEstilosValenLosValoresDeWord() {
        val result = body("<w:p><w:r><w:t>x</w:t></w:r></w:p>")
        assertEquals("Times New Roman", result.document.styles.defaultCharFormat.fontFamily)
        assertEquals(20, result.document.styles.defaultCharFormat.fontSizeHalfPoints)
        assertEquals(0, result.document.styles.defaultParagraphProperties.spaceAfter)
        assertNull(result.document.styles["Normal"]?.paragraphProperties?.spaceAfter)
    }

    @Test
    fun camposEnlacesYControlesDeContenido() {
        fun field(instruction: String, result: String) =
            """<w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText xml:space="preserve">$instruction</w:instrText></w:r>
               <w:r><w:fldChar w:fldCharType="separate"/></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>$result</w:t></w:r>
               <w:r><w:fldChar w:fldCharType="end"/></w:r>"""
        val result = body(
            """<w:p>${field(" PAGE   \\* MERGEFORMAT ", "12")}<w:r><w:t xml:space="preserve"> y </w:t></w:r>${field(" DATE ", "hoy")}</w:p>
               <w:p><w:hyperlink r:id="rId99"><w:r><w:t>enlace</w:t></w:r></w:hyperlink>
                 <w:sdt><w:sdtPr/><w:sdtContent><w:r><w:t> control</w:t></w:r></w:sdtContent></w:sdt>
                 <w:smartTag><w:r><w:t> etiqueta</w:t></w:r></w:smartTag></w:p>
               <w:p><w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText> TOC </w:instrText></w:r>
                 <w:r><w:fldChar w:fldCharType="separate"/></w:r><w:r><w:t>uno</w:t></w:r></w:p>
               <w:p><w:r><w:t>dos</w:t></w:r><w:r><w:fldChar w:fldCharType="end"/></w:r></w:p>
               <w:sdt><w:sdtContent><w:p><w:r><w:t>bloque</w:t></w:r></w:p></w:sdtContent></w:sdt>""",
        )
        val all = paragraphs(result)
        assertEquals(listOf("1 y hoy", "enlace control etiqueta", "uno", "dos", "bloque"), all.map { it.text })
        val page = all[0].runs.first()
        assertEquals(FieldType.PAGE_NUMBER, page.field)
        assertEquals(true, page.format.bold)
        assertEquals(2, result.losses.size)
    }

    @Test
    fun saltosDePaginaParteElParrafo() {
        val result = body(
            """<w:p><w:r><w:t>a</w:t><w:br w:type="page"/><w:t>b</w:t></w:r></w:p>
               <w:p><w:pPr><w:pageBreakBefore/></w:pPr><w:r><w:t>c</w:t></w:r></w:p>
               <w:p><w:r><w:br/><w:noBreakHyphen/><w:sym w:font="Symbol" w:char="F0B7"/><w:tab/></w:r></w:p>""",
        )
        val blocks = result.document.blocks
        assertEquals(listOf("a", "", "b", "c", "\n‑•\t"), blocks.map { (it as? Paragraph)?.text ?: "" })
        assertEquals(PageBreak, blocks[1])
        // «Salto de página antes» es ahora una propiedad del párrafo, no un bloque aparte.
        assertEquals(true, (blocks[3] as Paragraph).properties.pageBreakBefore)
    }

    @Test
    fun unCuadroDeTextoSeImportaComoTablaDeUnaCeldaUnaSolaVez() {
        val box = """<w:txbxContent><w:p><w:r><w:t>dentro</w:t></w:r></w:p></w:txbxContent>"""
        val result = body(
            """<w:p><w:r><mc:AlternateContent>
                 <mc:Choice Requires="wps"><w:drawing><wp:anchor><wp:extent cx="1905000" cy="635000"/><a:graphic><a:graphicData><wps:wsp>
                   <wps:spPr><a:solidFill><a:srgbClr val="FFF6CC"/></a:solidFill><a:ln w="12700"><a:solidFill><a:srgbClr val="FF0000"/></a:solidFill></a:ln></wps:spPr>
                   <wps:txbx>$box</wps:txbx></wps:wsp></a:graphicData></a:graphic></wp:anchor></w:drawing></mc:Choice>
                 <mc:Fallback><w:pict><v:shape><v:textbox>$box</v:textbox></v:shape></w:pict></mc:Fallback>
               </mc:AlternateContent></w:r><w:r><w:t>fuera</w:t></w:r></w:p>""",
        )
        assertEquals(2, result.document.blocks.size)
        assertEquals("fuera", (result.document.blocks[0] as Paragraph).text)
        val table = result.document.blocks[1] as Table
        assertEquals(listOf(3000), table.columnWidths)
        val cell = table.rows.single().cells.single()
        assertEquals("dentro", (cell.blocks.single() as Paragraph).text)
        assertEquals(0xFFFFF6CC.toInt(), cell.shading)
        assertEquals(0xFFFF0000.toInt(), cell.borders.top.color)
        assertEquals(8, cell.borders.top.widthEighthPoints)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun unGrupoDeFormasSeImportaPiezaAPiezaYNoEstiraUnIconoATodaLaHoja() {
        val theme = """<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:themeElements><a:clrScheme name="x">
            <a:dk1><a:sysClr val="windowText" lastClr="000000"/></a:dk1><a:lt1><a:sysClr val="window" lastClr="FFFFFF"/></a:lt1>
            <a:accent4><a:srgbClr val="F05535"/></a:accent4></a:clrScheme></a:themeElements></a:theme>"""
        val result = body(
            """<w:p><w:r><w:drawing><wp:anchor behindDoc="1"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
                 <wp:positionV relativeFrom="page"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="7772400" cy="10688955"/>
                 <a:graphic><a:graphicData><wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup">
                   <wpg:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="7772400" cy="10688955"/><a:chOff x="0" y="0"/><a:chExt cx="7772400" cy="10688955"/></a:xfrm></wpg:grpSpPr>
                   <wps:wsp><wps:spPr><a:xfrm><a:off x="635000" y="1270000"/><a:ext cx="1905000" cy="635000"/></a:xfrm>
                     <a:custGeom><a:pathLst><a:path w="100" h="100"><a:moveTo><a:pt x="0" y="0"/></a:moveTo><a:lnTo><a:pt x="100" y="0"/></a:lnTo><a:lnTo><a:pt x="50" y="100"/></a:lnTo><a:close/></a:path></a:pathLst></a:custGeom>
                     <a:solidFill><a:schemeClr val="accent4"/></a:solidFill><a:ln><a:noFill/></a:ln></wps:spPr></wps:wsp>
                 </wpg:wgp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r><w:r><w:t>texto</w:t></w:r></w:p>""",
            "theme" to theme,
        )
        val shapes = result.document.blocks.filterIsInstance<Image>()
        assertEquals(1, shapes.size)
        val shape = shapes.single()
        assertEquals("CUSTOM", shape.shape?.kind)
        assertEquals(0xFFF05535.toInt(), shape.shape?.fill)
        assertEquals(TextWrap.BEHIND, shape.wrap)
        assertTrue(shape.fromPageTop)
        assertEquals(1000, shape.offsetX)
        assertEquals(2000, shape.offsetY)
        assertEquals(3000, shape.width)
        assertEquals(1000, shape.height)
    }

    @Test
    fun unParrafoQueSoloSostieneFormasSueltasConservaSuLinea() {
        val result = body(
            """<w:p><w:r><w:drawing><wp:anchor behindDoc="1"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
                 <wp:positionV relativeFrom="page"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="1000000" cy="1000000"/>
                 <a:graphic><a:graphicData><wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup">
                   <wpg:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1000000" cy="1000000"/><a:chOff x="0" y="0"/><a:chExt cx="1000000" cy="1000000"/></a:xfrm></wpg:grpSpPr>
                   <wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="500000" cy="500000"/></a:xfrm>
                     <a:custGeom><a:pathLst><a:path w="100" h="100"><a:moveTo><a:pt x="0" y="0"/></a:moveTo><a:lnTo><a:pt x="100" y="0"/></a:lnTo><a:lnTo><a:pt x="50" y="100"/></a:lnTo><a:close/></a:path></a:pathLst></a:custGeom>
                     <a:solidFill><a:srgbClr val="F05535"/></a:solidFill></wps:spPr></wps:wsp>
                 </wpg:wgp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>""",
        )
        val blocks = result.document.blocks
        assertTrue(blocks.first() is Image)
        assertTrue(blocks.last() is Paragraph)
    }

    private val GEOMETRIA = """<a:custGeom><a:pathLst><a:path w="100" h="100"><a:moveTo><a:pt x="0" y="0"/></a:moveTo><a:lnTo><a:pt x="100" y="0"/></a:lnTo><a:lnTo><a:pt x="50" y="100"/></a:lnTo><a:close/></a:path></a:pathLst></a:custGeom>"""

    private fun grupoCon(forma: String) = """<w:p><w:r><w:drawing><wp:anchor behindDoc="1"><wp:positionH relativeFrom="column"><wp:posOffset>0</wp:posOffset></wp:positionH>
        <wp:positionV relativeFrom="page"><wp:posOffset>0</wp:posOffset></wp:positionV><wp:extent cx="4000000" cy="4000000"/>
        <a:graphic><a:graphicData><wpg:wgp xmlns:wpg="http://schemas.microsoft.com/office/word/2010/wordprocessingGroup">
        <wpg:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="4000000" cy="4000000"/><a:chOff x="0" y="0"/><a:chExt cx="4000000" cy="4000000"/></a:xfrm></wpg:grpSpPr>
        $forma</wpg:wgp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>"""

    @Test
    fun unaFormaConUnCuartoDeVueltaConservaElCentro() {
        val result = body(grupoCon(
            """<wps:wsp><wps:spPr><a:xfrm rot="5400000"><a:off x="1000000" y="1000000"/><a:ext cx="2000000" cy="1000000"/></a:xfrm>
               GEOM<a:solidFill><a:srgbClr val="F05535"/></a:solidFill></wps:spPr></wps:wsp>""".replace("GEOM", GEOMETRIA),
        ))
        val forma = result.document.blocks.filterIsInstance<Image>().single()
        assertEquals(90, forma.rotationDegrees)
        // Caja de 2000000 x 1000000 EMU girada: el origen se mueve medio (ancho - alto) a la derecha y arriba.
        val centroX = forma.offsetX + forma.height / 2
        val centroY = forma.offsetY + forma.width / 2
        assertTrue(kotlin.math.abs(centroX - 2000000 / 635) <= 2)
        assertTrue(kotlin.math.abs(centroY - 1500000 / 635) <= 2)
    }

    @Test
    fun unaFormaSueltaFueraDeUnGrupoSeImporta() {
        val result = body(
            """<w:p><w:r><w:drawing><wp:anchor behindDoc="0"><wp:positionH relativeFrom="column"><wp:posOffset>635000</wp:posOffset></wp:positionH>
               <wp:positionV relativeFrom="page"><wp:posOffset>1270000</wp:posOffset></wp:positionV><wp:extent cx="1905000" cy="635000"/>
               <a:graphic><a:graphicData><wps:wsp><wps:spPr>"""+GEOMETRIA+"""<a:solidFill><a:srgbClr val="F05535"/></a:solidFill></wps:spPr></wps:wsp></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>""",
        )
        val forma = result.document.blocks.filterIsInstance<Image>().single()
        assertEquals(TextWrap.IN_FRONT, forma.wrap)
        assertEquals(1000, forma.offsetX)
        assertEquals(2000, forma.offsetY)
        assertEquals(3000, forma.width)
        assertEquals(1000, forma.height)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun unArcoSeTrazaComoCurvaYNoEsUnaPerdida() {
        val arco = """<a:custGeom><a:pathLst><a:path w="200" h="100"><a:moveTo><a:pt x="0" y="100"/></a:moveTo>
            <a:arcTo wR="100" hR="100" stAng="10800000" swAng="10800000"/><a:close/></a:path></a:pathLst></a:custGeom>"""
        val result = body(grupoCon(
            """<wps:wsp><wps:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="2000000" cy="1000000"/></a:xfrm>$arco<a:solidFill><a:srgbClr val="F05535"/></a:solidFill></wps:spPr></wps:wsp>""",
        ))
        val forma = result.document.blocks.filterIsInstance<Image>().single()
        val trazo = com.amaranto.core.model.block.ShapeOutline.decode(forma.shape!!.outline!!, 1f, 1f).single()
        // Un semicírculo: 18 tramos de 10° más el punto de partida.
        assertTrue(trazo.points.size >= 19)
        // El punto más alto del arco está arriba y al centro (x = 0,5; y = 0 en la caja de 200 x 100).
        assertTrue(trazo.points.any { kotlin.math.abs(it.x - 0.5f) < 0.02f && it.y < 0.02f })
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun unCuadroQueSoloEstaEnSuParrafoNoDejaParrafoVacio() {
        val box = """<w:txbxContent><w:p><w:r><w:t>solo</w:t></w:r></w:p></w:txbxContent>"""
        val result = body("""<w:p><w:r><w:drawing><wp:inline><wps:wsp><wps:txbx>$box</wps:txbx></wps:wsp></wp:inline></w:drawing></w:r></w:p>""")
        assertEquals(1, result.document.blocks.size)
        assertTrue(result.document.blocks.single() is Table)
    }

    @Test
    fun unCuadroDentroDeUnaCeldaQuedaComoTexto() {
        val box = """<w:txbxContent><w:p><w:r><w:t>dentro</w:t></w:r></w:p></w:txbxContent>"""
        val result = body(
            """<w:tbl><w:tblGrid><w:gridCol w:w="3000"/></w:tblGrid><w:tr><w:tc><w:p><w:r><w:drawing><wp:inline><wps:wsp><wps:txbx>$box</wps:txbx></wps:wsp></wp:inline></w:drawing></w:r></w:p></w:tc></w:tr></w:tbl><w:p/>""",
        )
        val cell = (result.document.blocks.first() as Table).rows.single().cells.single()
        assertTrue(cell.blocks.any { (it as Paragraph).text == "dentro" })
        assertEquals(1, result.losses.size)
    }

    @Test
    fun imagenAntiguaYNotasAlPie() {
        val result = body(
            """<w:p><w:r><w:pict><v:shape style="width:72pt;height:1in"><v:imagedata r:id="rIdImagen"/></v:shape></w:pict></w:r></w:p>
               <w:p><w:r><w:t>nota</w:t></w:r><w:r><w:footnoteReference w:id="1"/></w:r></w:p>""",
            "image:rIdImagen" to "datos",
        )
        val image = result.document.blocks.first() as Image
        assertEquals(1440, image.width)
        assertEquals(1440, image.height)
        assertEquals("datos", result.media[image.mediaId]?.decodeToString())
        assertEquals(listOf("Notas al final y notas al pie fuera del texto principal: no se importan (1)"), result.losses)
    }

    @Test
    fun lasNotasAlPieSeImportanConSuTextoYSeNumeran() {
        val notes = """
            <w:footnote w:type="separator" w:id="-1"><w:p><w:r><w:separator/></w:r></w:p></w:footnote>
            <w:footnote w:id="1"><w:p><w:r><w:footnoteRef/></w:r><w:r><w:t xml:space="preserve"> Primera </w:t></w:r><w:r><w:t>nota.</w:t></w:r></w:p></w:footnote>
            <w:footnote w:id="2"><w:p><w:r><w:t>Segunda.</w:t></w:r></w:p></w:footnote>
        """
        val result = body(
            """<w:p><w:r><w:t>uno</w:t></w:r><w:r><w:footnoteReference w:id="2"/></w:r></w:p>
               <w:p><w:r><w:t>dos</w:t></w:r><w:r><w:footnoteReference w:id="1"/></w:r></w:p>
               <w:tbl><w:tblGrid><w:gridCol w:w="1000"/></w:tblGrid><w:tr><w:tc><w:p><w:r><w:footnoteReference w:id="1"/></w:r></w:p></w:tc></w:tr></w:tbl><w:p/>""",
            "footnotes" to Samples.part("w:footnotes", notes),
        )
        val entries = Footnotes.list(result.document)
        assertEquals(listOf("Segunda.", "Primera nota."), entries.map { it.text })
        assertEquals(listOf("uno1", "dos2"), paragraphs(result).take(2).map { it.text })
        // La del interior de la tabla no se puede conservar y se avisa.
        assertEquals(1, result.losses.size)
    }

    @Test
    fun lasColumnasSeImportanYSoloSeAvisaDeLasDesiguales() {
        val iguales = body("""<w:p/><w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:left="1440" w:right="1440" w:top="1440" w:bottom="1440"/><w:cols w:num="2" w:space="720"/></w:sectPr>""")
        assertEquals(2, iguales.document.sections.first().pageSetup.columns)
        assertEquals(emptyList(), iguales.losses)
        val desiguales = body("""<w:p/><w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:cols w:num="2" w:space="720" w:equalWidth="0"/></w:sectPr>""")
        assertEquals(1, desiguales.losses.size)
    }

    @Test
    fun tablaConEstiloHuecosYCombinacionRota() {
        val styles = """
            <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
            <w:style w:type="table" w:styleId="Cuadricula"><w:name w:val="Table Grid"/>
              <w:pPr><w:spacing w:after="0"/></w:pPr>
              <w:tblPr><w:tblBorders><w:top w:val="double" w:sz="8" w:color="FF0000"/><w:insideH w:val="dotted"/></w:tblBorders></w:tblPr></w:style>
        """
        val result = body(
            """<w:tbl><w:tblPr><w:tblStyle w:val="Cuadricula"/></w:tblPr><w:tblGrid><w:gridCol w:w="1000"/><w:gridCol w:w="2000"/></w:tblGrid>
                 <w:tr><w:tc><w:p><w:r><w:t>a</w:t></w:r></w:p></w:tc><w:tc><w:p/></w:tc></w:tr>
                 <w:tr><w:trPr><w:gridBefore w:val="1"/></w:trPr><w:tc><w:tcPr><w:vMerge/><w:gridSpan w:val="1"/></w:tcPr></w:tc></w:tr>
               </w:tbl><w:p/>""",
            "styles" to Samples.part("w:styles", styles),
        )
        val table = result.document.blocks.single() as Table
        assertEquals(listOf(1000, 2000), table.columnWidths)
        val first = table.cell(0, 0)
        assertEquals(BorderStyle.DOUBLE, first.borders.top.style)
        assertEquals(0xFFFF0000.toInt(), first.borders.top.color)
        assertEquals(BorderStyle.DASHED, first.borders.bottom.style)
        assertEquals(BorderStyle.NONE, first.borders.start.style)
        assertEquals(0, (first.blocks.first() as Paragraph).properties.spaceAfter)
        assertEquals(2, table.rows[1].cells.size)
        assertEquals(VerticalMerge.RESTART, table.cell(1, 1).verticalMerge)
    }

    @Test
    fun listasConVinetasDeSimbolosYNivelSoloEnElParrafo() {
        val numbering = """
            <w:abstractNum w:abstractNumId="3"><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="bullet"/><w:lvlText w:val="&#xF0B7;"/>
              <w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl></w:abstractNum>
            <w:num w:numId="7"><w:abstractNumId w:val="3"/><w:lvlOverride w:ilvl="0"><w:startOverride w:val="5"/></w:lvlOverride></w:num>
        """
        val styles = """<w:style w:type="paragraph" w:styleId="Lista"><w:name w:val="List"/><w:pPr><w:numPr><w:numId w:val="7"/></w:numPr></w:pPr></w:style>"""
        val result = body(
            """<w:p><w:pPr><w:pStyle w:val="Lista"/><w:numPr><w:ilvl w:val="2"/></w:numPr></w:pPr></w:p>""",
            "numbering" to Samples.part("w:numbering", numbering),
            "styles" to Samples.part("w:styles", styles),
        )
        val list = result.document.numbering
        assertEquals("•", list.level(NumberingRef(7))?.text)
        assertEquals(NumberFormat.BULLET, list.level(NumberingRef(7))?.format)
        assertEquals(mapOf(0 to 5), list.instances[7]?.startOverrides)
        assertEquals(NumberingRef(7, 2), paragraphs(result).single().properties.numbering)
    }

    @Test
    fun formatoEstrictoYMedidasConUnidades() {
        val xml = """<w:document xmlns:w="http://purl.oclc.org/ooxml/wordprocessingml/main"><w:body>
            <w:p><w:pPr><w:ind w:start="36pt"/><w:jc w:val="end"/></w:pPr><w:r><w:t>estricto</w:t></w:r></w:p>
            </w:body></w:document>"""
        val result = DocxReader.read(Samples.zip("word/document.xml" to xml))
        val paragraph = paragraphs(result).single()
        assertEquals("estricto", paragraph.text)
        assertEquals(720, paragraph.properties.indentStart)
    }

    @Test
    fun medidasImposiblesSeAjustan() {
        val result = body(
            """<w:p><w:r><w:t>x</w:t></w:r></w:p><w:sectPr><w:pgSz w:w="2000" w:h="999999"/>
               <w:pgMar w:top="-500" w:left="9000" w:right="9000" w:bottom="2147483647"/></w:sectPr>""",
        )
        val setup = result.document.sections.single().pageSetup
        assertTrue(setup.contentWidth > 0 && setup.contentHeight > 0)
    }
}
