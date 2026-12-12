package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TableConversionCommandsTest {

    @Test
    fun `el texto seleccionado se convierte en una tabla`() {
        val editor = editor("Nombre;Edad", "Ana;30", "Luis;41", "fuera")
        editor.select(at(0, 0), at(2, 3))
        assertTrue(editor.execute("tabla.textoATabla", CommandArgs.Text("punto_y_coma")))
        val table = editor.document.block(0) as Table
        assertEquals(3, table.rows.size)
        assertEquals(2, table.columnCount)
        assertEquals("fuera", (editor.document.block(1) as Paragraph).text)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("Nombre;Edad", "Ana;30", "Luis;41", "fuera"), editor.texts)
    }

    @Test
    fun `un separador desconocido no hace nada`() {
        val editor = editor("a;b")
        assertFalse(editor.execute("tabla.textoATabla", CommandArgs.Text("raro")))
        assertEquals(listOf("a;b"), editor.texts)
    }

    @Test
    fun `la tabla vuelve a ser texto`() {
        val editor = editor("a,b", "c,d")
        editor.select(at(0, 0), at(1, 1))
        editor.execute("tabla.textoATabla", CommandArgs.Text("coma"))
        editor.select(inCell(0, 0, 0))
        assertTrue(editor.execute("tabla.tablaATexto", CommandArgs.Text("tabulador")))
        assertEquals(listOf("a\tb", "c\td"), editor.texts.take(2))
    }

    @Test
    fun `la formula escribe el resultado en la celda activa`() {
        val editor = editor("1;10", "2;20", "0;0")
        editor.select(at(0, 0), at(2, 3))
        editor.execute("tabla.textoATabla", CommandArgs.Text("punto_y_coma"))
        editor.select(inCell(0, 2, 0))
        assertTrue(editor.execute("tabla.formula", CommandArgs.Text("=SUMA(ARRIBA)")))
        val table = editor.document.block(0) as Table
        assertEquals("3", (table.rows[2].cells[0].blocks[0] as Paragraph).text)
        assertFalse(editor.execute("tabla.formula", CommandArgs.Text("=SUMA(")))
    }
}
