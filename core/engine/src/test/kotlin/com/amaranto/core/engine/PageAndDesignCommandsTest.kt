package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.design.spacingPreset
import com.amaranto.core.engine.design.colorTheme
import com.amaranto.core.engine.design.styleSet
import com.amaranto.core.engine.layout.footerText
import com.amaranto.core.engine.layout.headerText
import com.amaranto.core.engine.layout.pageBorderLevel
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.engine.layout.watermark
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.page.MarginPreset
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.model.style.SpacingPreset
import com.amaranto.core.model.style.StyleSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun Editor.size(width: Int, height: Int) = execute("pagina.tamanoPagina", CommandArgs.Size(width, height))

private fun Editor.margins(margins: Margins) = execute("pagina.margenes", CommandArgs.PageMargins(margins))

private val Editor.setup get() = state.pageSetup

private fun Editor.special(kind: String) = run("parrafo.sangriaEspecial", kind)

private fun Editor.indents(index: Int = 0) = paragraph(index).properties.let { it.indentStart to it.firstLineIndent }

class PageAndDesignCommandsTest {

    @Test
    fun `la marca de agua se pone se recorta y se quita`() {
        val editor = editor("hola")
        assertTrue(editor.execute("pagina.marcaAgua", CommandArgs.Text("  BORRADOR ")))
        assertEquals("BORRADOR", editor.setup.watermark)
        assertEquals("BORRADOR", editor.state.watermark)
        assertFalse(editor.execute("pagina.marcaAgua", CommandArgs.Text("x".repeat(PageSetup.MaxWatermark + 1))))
        assertEquals("BORRADOR", editor.setup.watermark)
        assertTrue(editor.execute("pagina.marcaAgua", CommandArgs.Text("")))
        assertNull(editor.setup.watermark)
        editor.execute("edicion.deshacer")
        assertEquals("BORRADOR", editor.setup.watermark)
    }

    @Test
    fun `la alineacion vertical de la hoja se cambia`() {
        val editor = editor("hola")
        assertEquals(com.amaranto.core.model.block.VerticalAlign.TOP, editor.setup.verticalAlign)
        assertTrue(editor.execute("pagina.verticalCentro"))
        assertEquals(com.amaranto.core.model.block.VerticalAlign.CENTER, editor.setup.verticalAlign)
        assertTrue(editor.execute("pagina.verticalAbajo"))
        assertEquals(com.amaranto.core.model.block.VerticalAlign.BOTTOM, editor.setup.verticalAlign)
        assertTrue(editor.execute("pagina.verticalArriba"))
        assertEquals(com.amaranto.core.model.block.VerticalAlign.TOP, editor.setup.verticalAlign)
    }

    @Test
    fun `el estilo de fondo de la hoja se cambia y se deshace`() {
        val editor = editor("hola")
        assertEquals(PaperStyle.PLAIN, editor.setup.paperStyle)
        assertTrue(editor.execute("pagina.fondoCuadriculado"))
        assertEquals(PaperStyle.GRID, editor.setup.paperStyle)
        assertTrue(editor.execute("pagina.fondoMilimetrico"))
        assertEquals(PaperStyle.MILLIMETER, editor.setup.paperStyle)
        assertTrue(editor.execute("pagina.fondoLiso"))
        assertEquals(PaperStyle.PLAIN, editor.setup.paperStyle)
        editor.execute("edicion.deshacer")
        assertEquals(PaperStyle.MILLIMETER, editor.setup.paperStyle)
    }

    @Test
    fun `la letra capital se pone y se quita`() {
        val editor = editor("hola")
        assertTrue(editor.execute("parrafo.letraCapital", CommandArgs.Number(3)))
        assertEquals(3, editor.state.document.sections[0].blocks.filterIsInstance<com.amaranto.core.model.block.Paragraph>()[0].properties.dropCap)
        // Una sola línea no es letra capital: equivale a quitarla.
        assertTrue(editor.execute("parrafo.letraCapital", CommandArgs.Number(1)))
        assertNull(editor.state.document.sections[0].blocks.filterIsInstance<com.amaranto.core.model.block.Paragraph>()[0].properties.dropCap)
        kotlin.test.assertFailsWith<IllegalArgumentException> { editor.execute("parrafo.letraCapital", CommandArgs.Number(7)) }
    }

    @Test
    fun `los guiones se activan y desactivan`() {
        val editor = editor("hola")
        assertFalse(editor.setup.hyphenation)
        assertTrue(editor.execute("pagina.guiones"))
        assertTrue(editor.setup.hyphenation)
        assertTrue(editor.execute("pagina.guiones"))
        assertFalse(editor.setup.hyphenation)
    }

    @Test
    fun `los numeros de linea se activan y desactivan`() {
        val editor = editor("hola")
        assertFalse(editor.setup.lineNumbers)
        assertTrue(editor.execute("pagina.numerosLinea"))
        assertTrue(editor.setup.lineNumbers)
        assertTrue(editor.execute("pagina.numerosLinea"))
        assertFalse(editor.setup.lineNumbers)
    }

    @Test
    fun `el borde de pagina tiene tres grosores y se quita`() {
        val editor = editor("hola")
        assertEquals(0, editor.state.pageBorderLevel)
        for (level in 1..3) {
            assertTrue(editor.execute("pagina.bordePagina", CommandArgs.Number(level)))
            assertEquals(level, editor.state.pageBorderLevel)
        }
        assertFalse(editor.execute("pagina.bordePagina", CommandArgs.Number(4)))
        assertFalse(editor.execute("pagina.bordePagina", CommandArgs.Number(-1)))
        assertEquals(3, editor.state.pageBorderLevel)
        assertTrue(editor.execute("pagina.bordePagina", CommandArgs.Number(0)))
        assertNull(editor.setup.pageBorder)
    }

    @Test
    fun `cambia el tamano y los margenes de la hoja`() {
        val editor = editor("hola")
        assertTrue(editor.size(PageSize.A4.width, PageSize.A4.height))
        assertTrue(editor.margins(MarginPreset.NARROW.margins))
        assertEquals(PageSize.A4, editor.setup.size)
        assertEquals(MarginPreset.NARROW.margins, editor.setup.margins)
        editor.execute("edicion.deshacer")
        editor.execute("edicion.deshacer")
        assertEquals(PageSize.LETTER, editor.setup.size)
        assertEquals(Margins(), editor.setup.margins)
    }

    @Test
    fun `no acepta una hoja sin sitio para escribir`() {
        val editor = editor("hola")
        assertFalse(editor.size(0, 100))
        assertFalse(editor.size(40000, 15840))
        assertFalse(editor.size(2000, 15840))
        assertFalse(editor.margins(Margins(start = 6000, end = 6000)))
        assertFalse(editor.margins(Margins(top = 8000, bottom = 8000)))
        assertEquals(PageSize.LETTER, editor.setup.size)
        assertEquals(Margins(), editor.setup.margins)
    }

    @Test
    fun `girar la hoja se niega si los margenes dejan de caber`() {
        val editor = editor("hola")
        // En vertical quedan 15840 - 14000 de alto; en horizontal no habría sitio.
        assertTrue(editor.margins(Margins(top = 7000, bottom = 7000)))
        assertFalse(editor.execute("pagina.horizontal"))
        assertEquals(Orientation.PORTRAIT, editor.setup.orientation)
        editor.margins(Margins())
        assertTrue(editor.execute("pagina.horizontal"))
        assertEquals(Orientation.LANDSCAPE, editor.setup.orientation)
    }

    @Test
    fun `el color de pagina se pone y se quita`() {
        val editor = editor("hola")
        editor.execute("pagina.colorPagina", CommandArgs.Color(0xFFFFF4D6.toInt()))
        assertEquals(0xFFFFF4D6.toInt(), editor.setup.color)
        editor.execute("pagina.colorPagina", CommandArgs.Color(null))
        assertNull(editor.setup.color)
    }

    @Test
    fun `lee el texto del encabezado y del pie sin el numero de pagina`() {
        val editor = editor("hola")
        assertEquals("", editor.state.headerText)
        editor.run("pagina.encabezado", "Informe\nBorrador")
        editor.execute("pagina.numerosPagina")
        editor.run("pagina.pie", "Amaranto")
        assertEquals("Informe\nBorrador", editor.state.headerText)
        assertEquals("Amaranto", editor.state.footerText)
    }

    @Test
    fun `la sangria especial conserva el borde izquierdo`() {
        val editor = editor("texto")
        editor.run("parrafo.sangriaIzquierda", 1000)
        assertTrue(editor.special("FIRST_LINE"))
        assertEquals(1000 to 720, editor.indents())
        editor.special("HANGING")
        assertEquals(1720 to -720, editor.indents())
        assertEquals("HANGING", editor.commandState("parrafo.sangriaEspecial").value)
        editor.special("NONE")
        assertEquals(1000 to 0, editor.indents())
    }

    @Test
    fun `repetir la misma sangria especial conserva su medida`() {
        val editor = editor("texto")
        editor.run("parrafo.sangriaPrimeraLinea", 360)
        editor.special("FIRST_LINE")
        assertEquals(360, editor.paragraph(0).properties.firstLineIndent)
    }

    @Test
    fun `las listas no admiten sangria especial`() {
        val editor = editor("uno", "dos")
        editor.select(0, 0)
        editor.execute("parrafo.vinetas")
        assertFalse(editor.commandState("parrafo.sangriaEspecial").enabled)
        // Con una selección mixta solo cambia el párrafo normal.
        editor.select(at(0, 0), at(1, 3))
        editor.special("FIRST_LINE")
        assertNull(editor.paragraph(0).properties.firstLineIndent)
        assertEquals(720, editor.paragraph(1).properties.firstLineIndent)
    }

    @Test
    fun `el espaciado entre parrafos cambia el estilo normal`() {
        val editor = editor("hola")
        assertEquals(SpacingPreset.DEFAULT, editor.state.spacingPreset)
        // Elegir el que ya está puesto no cambia nada ni ocupa sitio en el historial.
        assertFalse(editor.run("diseno.espaciadoParrafo", "DEFAULT"))
        assertTrue(editor.run("diseno.espaciadoParrafo", "DOUBLE"))
        assertEquals(SpacingPreset.DOUBLE, editor.state.spacingPreset)
        val resolved = editor.document.styles
            .resolveParagraphProperties(editor.paragraph(0).properties, editor.paragraph(0).styleId)
        assertEquals(480, resolved.lineSpacing)
        assertEquals(160, resolved.spaceAfter)
        editor.execute("edicion.deshacer")
        assertEquals(SpacingPreset.DEFAULT, editor.state.spacingPreset)
    }

    @Test
    fun `cada juego de estilos se reconoce despues de aplicarlo`() {
        val editor = editor("hola")
        assertEquals(StyleSet.DEFAULT, editor.state.styleSet)
        for (set in StyleSet.entries.reversed()) {
            editor.run("diseno.conjuntoEstilos", set.name)
            assertEquals(set, editor.state.styleSet)
        }
        editor.run("diseno.conjuntoEstilos", "CLASSIC")
        val heading = editor.document.styles.resolveCharFormat(
            editor.paragraph(0).markFormat, null, "Heading2",
        )
        assertEquals("Times New Roman", heading.fontFamily)
        assertEquals(StyleSet.CLASSIC.headingColor, heading.color)
        assertTrue(heading.bold == true, "el juego de estilos conserva la negrita del título")
    }

    @Test
    fun `cada tema de color se reconoce y cambia los titulos sin tocar la letra`() {
        val editor = editor("hola")
        assertEquals(com.amaranto.core.model.style.ColorTheme.BLUE, editor.state.colorTheme)
        editor.run("diseno.conjuntoEstilos", "CLASSIC")
        for (theme in com.amaranto.core.model.style.ColorTheme.entries.reversed()) {
            editor.run("diseno.temaColor", theme.name)
            assertEquals(theme, editor.state.colorTheme)
        }
        editor.run("diseno.temaColor", "FOREST")
        val styles = editor.document.styles
        fun color(style: String) = styles.resolveCharFormat(editor.paragraph(0).markFormat, null, style).color
        val forest = com.amaranto.core.model.style.ColorTheme.FOREST
        assertEquals(forest.accent, color("Heading3"))
        assertEquals(forest.titleColor, color("Title"))
        assertEquals(forest.subtitleColor, color("Subtitle"))
        // El título grande es más oscuro que el acento y el subtítulo está entre el acento y el gris.
        assertTrue((forest.titleColor and 0xFF) <= (forest.accent and 0xFF) && (forest.titleColor ushr 8 and 0xFF) < (forest.accent ushr 8 and 0xFF))
        assertEquals("Times New Roman", styles.resolveCharFormat(editor.paragraph(0).markFormat, null, "Heading1").fontFamily)
        editor.execute("edicion.deshacer")
        assertEquals(com.amaranto.core.model.style.ColorTheme.BLUE, editor.state.colorTheme)
    }

    @Test
    fun `los juegos de estilos nuevos usan letras y colores distintos`() {
        assertEquals(StyleSet.entries.size, StyleSet.entries.map { Triple(it.bodyFont, it.headingFont, it.headingColor) }.toSet().size)
        assertTrue(StyleSet.entries.map { it.name }.containsAll(listOf("MODERN", "ACADEMIC", "WARM")))
    }

    @Test
    fun `la pagina en blanco queda entre lo de antes y lo de despues`() {
        val editor = editor("antesdespues")
        editor.select(0, 5)
        assertTrue(editor.execute("insertar.paginaEnBlanco"))
        assertEquals(listOf("antes", "PageBreak", "", "PageBreak", "despues"), editor.texts)
        assertEquals(at(2, 0), editor.cursor)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("antesdespues"), editor.texts)
    }

    @Test
    fun `al principio de una pagina no sobra ninguna hoja`() {
        val editor = editor("texto")
        editor.select(0, 0)
        editor.execute("insertar.paginaEnBlanco")
        assertEquals(listOf("", "PageBreak", "texto"), editor.texts)
        assertEquals(at(0, 0), editor.cursor)

        val second = editorOf(paragraph("uno"), PageBreak, paragraph("dos"))
        second.select(2, 0)
        second.execute("insertar.paginaEnBlanco")
        assertEquals(listOf("uno", "PageBreak", "", "PageBreak", "dos"), second.texts)
        assertEquals(at(2, 0), second.cursor)
    }

    @Test
    fun `no se inserta una pagina en blanco dentro de una tabla`() {
        val editor = editor("")
        editor.execute("insertar.tabla", CommandArgs.TableSize(2, 2))
        val table = editor.document.blocks.indexOfFirst { it is Table }
        editor.select(inCell(table, 0, 0))
        assertFalse(editor.commandState("insertar.paginaEnBlanco").enabled)
    }
}
