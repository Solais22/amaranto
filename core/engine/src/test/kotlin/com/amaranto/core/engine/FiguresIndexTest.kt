package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.references.References
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FiguresIndexTest {

    private fun conLeyendas(): Editor {
        val editor = editor("uno", "dos", "tres")
        editor.select(0, 0)
        editor.run("referencias.leyenda", "Figura")
        editor.select(2, 0)
        editor.run("referencias.leyenda", "Figura")
        editor.select(4, 0)
        editor.run("referencias.leyenda", "Tabla")
        return editor
    }

    @Test
    fun `el indice de figuras lista solo las leyendas de esa etiqueta`() {
        val editor = conLeyendas()
        editor.select(0, 0)
        assertTrue(editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Figura", null)))
        val titulo = editor.paragraph(1)
        assertEquals("FiguresHeading", titulo.styleId)
        assertEquals("Índice de figuras", titulo.text)
        assertEquals(listOf("Figura 1: ", "Figura 2: "), editor.texts.slice(2..3))
        assertEquals("TableofFigures", editor.paragraph(2).styleId)
    }

    @Test
    fun `con paginas cada entrada termina en tabulador y numero y enlaza a la leyenda`() {
        val editor = conLeyendas()
        editor.select(0, 0)
        editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Figura", listOf(1, 4)))
        assertEquals(listOf("Figura 1: \t1", "Figura 2: \t4"), editor.texts.slice(2..3))
        assertNotNull(editor.paragraph(2).runs.first().annotations.link)
    }

    @Test
    fun `actualizar regenera sin duplicar y sigue la renumeracion`() {
        val editor = conLeyendas()
        editor.select(0, 0)
        editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Tabla", null))
        val antes = editor.texts
        editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Tabla", null))
        assertEquals(antes, editor.texts)
        assertTrue(editor.execute("referencias.actualizarIndiceFiguras", CommandArgs.Figures("Tabla", listOf(3))))
        assertEquals("Tabla 1: \t3", editor.texts[2])
    }

    @Test
    fun `sin leyendas el indice avisa y actualizar sin indice no hace nada`() {
        val editor = editor("uno")
        assertFalse(editor.execute("referencias.actualizarIndiceFiguras", CommandArgs.Figures("Figura", null)))
        editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Figura", null))
        assertTrue(editor.texts[2].startsWith("Aún no hay leyendas"))
    }

    @Test
    fun `los indices de figuras y de tablas conviven`() {
        val editor = conLeyendas()
        editor.select(0, 0)
        editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Figura", null))
        editor.execute("referencias.insertarIndiceFiguras", CommandArgs.Figures("Tabla", null))
        assertNotNull(References.figuresRange(editor.document, "Figura"))
        assertNotNull(References.figuresRange(editor.document, "Tabla"))
        assertEquals(2, editor.document.blocks.count { (it as? Paragraph)?.styleId == "FiguresHeading" })
    }
}
