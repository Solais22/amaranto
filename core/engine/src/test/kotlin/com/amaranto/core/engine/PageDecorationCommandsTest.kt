package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.layout.pageDecorations
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pruebas de los comandos que editan los adornos de página de un encabezado o pie. */
class PageDecorationCommandsTest {

    private fun adorno(x: Int, y: Int, fill: Int? = 0xFF112233.toInt()) = Image(
        mediaId = "adorno",
        width = 2000,
        height = 1000,
        wrap = com.amaranto.core.model.block.TextWrap.BEHIND,
        shape = ShapeSpec("CUSTOM", 0xFF000000.toInt(), fill),
        offsetX = x,
        offsetY = y,
        fromPageTop = true,
    )

    /** Un documento con dos adornos en el encabezado y uno en el pie de la primera página. */
    private fun conAdornos(): Editor {
        val section = Section(
            blocks = listOf(Paragraph()),
            header = HeaderFooter(emptyList(), listOf(adorno(100, 200), adorno(300, 400))),
            differentFirstPage = true,
            firstFooter = HeaderFooter(emptyList(), listOf(adorno(0, 0))),
        )
        return Editor(Document(listOf(section)))
    }

    private fun Editor.decoration(slot: Int, index: Int, first: Int = 0, second: Int = 0) =
        CommandArgs.Decoration(slot, index, first, second)

    @Test
    fun `mover cambia solo el adorno elegido y no sale de la hoja por arriba`() {
        val editor = conAdornos()
        assertTrue(editor.execute("pagina.adornoMover", editor.decoration(0, 1, 50, -1000)))
        val shapes = editor.state.pageDecorations(0)
        assertEquals(100 to 200, shapes[0].offsetX to shapes[0].offsetY)
        assertEquals(350 to 0, shapes[1].offsetX to shapes[1].offsetY)
    }

    @Test
    fun `quitar saca un adorno y el encabezado vacio desaparece`() {
        val editor = conAdornos()
        assertTrue(editor.execute("pagina.adornoQuitar", editor.decoration(3, 0)))
        assertNull(editor.document.sections[0].firstFooter)
        assertTrue(editor.execute("pagina.adornoQuitar", editor.decoration(0, 0)))
        assertEquals(1, editor.state.pageDecorations(0).size)
    }

    @Test
    fun `el color cambia el relleno o el contorno`() {
        val editor = conAdornos()
        assertTrue(editor.execute("pagina.adornoColor", editor.decoration(0, 0, 0xFFFF0000.toInt(), 0)))
        assertTrue(editor.execute("pagina.adornoColor", editor.decoration(0, 1, 0xFF00FF00.toInt(), 1)))
        val shapes = editor.state.pageDecorations(0)
        assertEquals(0xFFFF0000.toInt(), shapes[0].shape?.fill)
        assertEquals(0xFF00FF00.toInt(), shapes[1].shape?.stroke)
    }

    @Test
    fun `el tamano usa un porcentaje y rechaza los fuera de rango`() {
        val editor = conAdornos()
        assertTrue(editor.execute("pagina.adornoTamano", editor.decoration(0, 0, 150)))
        val shape = editor.state.pageDecorations(0)[0]
        assertEquals(3000 to 1500, shape.width to shape.height)
        assertFalse(editor.execute("pagina.adornoTamano", editor.decoration(0, 0, 5)))
        assertFalse(editor.execute("pagina.adornoTamano", editor.decoration(0, 0, 1000)))
    }

    @Test
    fun `duplicar pone la copia justo despues y desplazada`() {
        val editor = conAdornos()
        assertTrue(editor.execute("pagina.adornoDuplicar", editor.decoration(0, 0)))
        val shapes = editor.state.pageDecorations(0)
        assertEquals(3, shapes.size)
        assertEquals(460 to 560, shapes[1].offsetX to shapes[1].offsetY)
        assertEquals(300, shapes[2].offsetX)
    }

    @Test
    fun `la capa sube y baja de uno en uno`() {
        val editor = conAdornos()
        editor.execute("pagina.adornoCapa", editor.decoration(0, 0, 1))
        editor.execute("pagina.adornoCapa", editor.decoration(0, 0, 5))
        assertEquals(2, editor.state.pageDecorations(0)[0].layer)
        editor.execute("pagina.adornoCapa", editor.decoration(0, 0, -1))
        assertEquals(1, editor.state.pageDecorations(0)[0].layer)
    }

    @Test
    fun `un lugar o un numero que no existen no cambian nada`() {
        val editor = conAdornos()
        val before = editor.document
        for (id in listOf("quitar", "mover", "duplicar", "capa")) {
            assertFalse(editor.execute("pagina.adorno${id.replaceFirstChar { it.uppercase() }}", editor.decoration(0, 7, 1)))
            assertFalse(editor.execute("pagina.adorno${id.replaceFirstChar { it.uppercase() }}", editor.decoration(9, 0, 1)))
            assertFalse(editor.execute("pagina.adorno${id.replaceFirstChar { it.uppercase() }}", editor.decoration(1, 0, 1)))
        }
        assertEquals(before, editor.document)
    }

    @Test
    fun `una imagen que no es forma no admite color y editar el texto conserva los adornos`() {
        val editor = conAdornos()
        val foto = adorno(0, 0).copy(shape = null)
        val section = editor.document.sections[0].copy(header = HeaderFooter(emptyList(), listOf(foto)))
        val sola = Editor(Document(listOf(section)))
        assertFalse(sola.execute("pagina.adornoColor", sola.decoration(0, 0, -1)))
        editor.run("pagina.encabezado", "Informe")
        assertEquals(2, editor.state.pageDecorations(0).size)
    }
}
