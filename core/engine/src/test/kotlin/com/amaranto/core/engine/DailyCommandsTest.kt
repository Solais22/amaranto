package com.amaranto.core.engine

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.style.StyleSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DailyCommandsTest {
    private fun Editor.paragraphs() = state.document.blocks.filterIsInstance<Paragraph>()

    private fun Editor.texts() = paragraphs().map { it.text }

    @Test
    fun `quita los espacios dobles tambien despues de un emoji`() {
        val editor = editor("😀😀  dos   tres")
        assertTrue(editor.execute("edicion.quitarEspaciosDobles"))
        assertEquals(listOf("😀😀 dos tres"), editor.texts())
    }

    @Test
    fun `sube y baja parrafos`() {
        val editor = editor("a", "b", "c")
        editor.select(1, 0)
        assertTrue(editor.execute("parrafo.subir"))
        assertEquals(listOf("b", "a", "c"), editor.texts())
        assertFalse(editor.execute("parrafo.subir"))
        assertTrue(editor.execute("parrafo.bajar"))
        assertEquals(listOf("a", "b", "c"), editor.texts())
    }

    @Test
    fun `duplica y quita las lineas en blanco`() {
        val editor = editor("a", "", "b")
        assertTrue(editor.execute("parrafo.quitarVacios"))
        assertEquals(listOf("a", "b"), editor.texts())
        editor.select(0, 0)
        assertTrue(editor.execute("parrafo.duplicar"))
        assertEquals(listOf("a", "a", "b"), editor.texts())
    }

    @Test
    fun `el nivel de titulo sube y baja`() {
        val editor = editor("a")
        assertTrue(editor.execute("parrafo.promover"))
        assertEquals("Heading3", editor.paragraphs()[0].styleId)
        assertTrue(editor.execute("parrafo.degradar"))
        assertEquals(StyleSheet.NORMAL, editor.paragraphs()[0].styleId)
    }
}
