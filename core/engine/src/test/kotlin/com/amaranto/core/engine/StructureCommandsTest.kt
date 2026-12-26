package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.style.StyleSheet
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

class StructureCommandsTest {

    private fun Editor.paragraphs() = state.document.blocks.filterIsInstance<Paragraph>()

    private fun Editor.texts() = paragraphs().map { it.text }

    @Test
    fun `el salto de linea no parte el parrafo`() {
        val editor = editor("unodos")
        editor.select(0, 3)
        assertTrue(editor.execute("edicion.saltoLinea"))
        assertEquals(listOf("uno\ndos"), editor.texts())
        assertEquals(at(0, 4), editor.state.selection.start)
    }

    @Test
    fun `ordena los parrafos seleccionados con los numeros por su valor`() {
        val editor = editor("10 peras", "9 manzanas", "árbol", "zapato", "fuera")
        editor.select(at(0, 0), at(3, 6))
        assertTrue(editor.execute("parrafo.ordenar"))
        assertEquals(listOf("9 manzanas", "10 peras", "árbol", "zapato", "fuera"), editor.texts())
        // La segunda vez, al revés.
        assertTrue(editor.execute("parrafo.ordenar"))
        assertEquals(listOf("zapato", "árbol", "10 peras", "9 manzanas", "fuera"), editor.texts())
    }

    @Test
    fun `con un solo parrafo no hay nada que ordenar`() {
        val editor = editor("b", "a")
        editor.select(0, 0, 1)
        assertFalse(editor.execute("parrafo.ordenar"))
    }

    @Test
    fun `al borrar un estilo propio el texto pasa a su base`() {
        val editor = editor("hola")
        editor.select(0, 0, 4)
        editor.execute("estilo.crearDeParrafo", CommandArgs.Text("Mío"))
        val id = editor.paragraphs()[0].styleId
        assertTrue(editor.execute("estilo.eliminar", CommandArgs.Text(id)))
        assertNull(editor.state.document.styles[id])
        assertEquals(StyleSheet.NORMAL, editor.paragraphs()[0].styleId)
    }

    @Test
    fun `los estilos integrados no se borran`() {
        val editor = editor("hola")
        assertFalse(editor.execute("estilo.eliminar", CommandArgs.Text("Title")))
    }

    @Test
    fun `la portada queda delante y con el titulo seleccionado`() {
        val editor = editor("cuerpo")
        assertTrue(editor.execute("pagina.portada", CommandArgs.Text("26 de diciembre de 2026")))
        assertEquals("Title", editor.paragraphs()[0].styleId)
        assertEquals(PageBreak, editor.state.document.blocks[4])
        assertEquals("cuerpo", editor.texts().last())
        assertEquals(at(0, 0), editor.state.selection.start)
        assertFalse(editor.state.selection.isCollapsed)
    }

    @Test
    fun `subrayado doble se pone y se quita con el subrayado`() {
        val editor = editor("hola")
        editor.select(0, 0, 4)
        assertTrue(editor.execute("formato.subrayadoDoble"))
        assertEquals(true, editor.paragraphs()[0].runs[0].format.doubleUnderline)
        editor.execute("formato.subrayado")
        val format = editor.paragraphs()[0].runs[0].format
        assertEquals(false, format.underline)
        assertNull(format.doubleUnderline)
    }
}
