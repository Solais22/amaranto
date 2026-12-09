package com.amaranto.core.engine

import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.Table
import com.amaranto.core.engine.layout.pageSetup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextBoxTest {

    private fun conCuadro(): Editor {
        val editor = editor("Hola")
        editor.select(0, 4)
        editor.execute("insertar.cuadroTexto")
        return editor
    }

    private fun Editor.box() = state.document.blocks.filterIsInstance<Table>().single()

    @Test
    fun `fuera de un cuadro de texto sus comandos no estan disponibles`() {
        val editor = editor("Hola")
        assertFalse(editor.commandState("cuadro.modelo").enabled)
        assertFalse(editor.run("cuadro.modelo", "plain"))
    }

    @Test
    fun `el estilo sin borde quita borde y fondo`() {
        val editor = conCuadro()
        assertTrue(editor.run("cuadro.modelo", "plain"))
        val cell = editor.box().rows[0].cells[0]
        assertEquals(BorderStyle.NONE, cell.borders.top.style)
        assertEquals(BorderStyle.NONE, cell.borders.end.style)
        assertNull(cell.shading)
    }

    @Test
    fun `la cita solo tiene borde en el inicio`() {
        val editor = conCuadro()
        editor.run("cuadro.modelo", "quote")
        val borders = editor.box().rows[0].cells[0].borders
        assertEquals(BorderStyle.SINGLE, borders.start.style)
        assertEquals(BorderStyle.NONE, borders.top.style)
        assertNotNull(editor.box().rows[0].cells[0].shading)
    }

    @Test
    fun `un estilo desconocido se rechaza y el texto escrito se conserva al cambiar de estilo`() {
        val editor = conCuadro()
        editor.typeText("dentro")
        assertFalse(editor.run("cuadro.modelo", "inexistente"))
        assertTrue(editor.run("cuadro.modelo", "note"))
        assertEquals("dentro", editor.box().rows[0].cells[0].blocks.filterIsInstance<com.amaranto.core.model.block.Paragraph>().first().text)
    }

    @Test
    fun `el tipo de borde cambia las cuatro lineas y el ancho se mantiene dentro de la hoja`() {
        val editor = conCuadro()
        assertTrue(editor.run("cuadro.tipoBorde", "DOUBLE"))
        assertEquals(BorderStyle.DOUBLE, editor.box().rows[0].cells[0].borders.bottom.style)
        assertFalse(editor.run("cuadro.tipoBorde", "ZIGZAG"))
        editor.run("cuadro.grosorBorde", 99_999_999)
        val page = editor.state.pageSetup.contentWidth
        assertEquals(page, editor.box().columnWidths.single())
        editor.run("cuadro.grosorBorde", 1)
        assertEquals(1440, editor.box().columnWidths.single())
    }
}
