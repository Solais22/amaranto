package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReadOnlyTest {
    @Test
    fun `en modo lectura no se puede escribir ni borrar ni deshacer`() {
        val editor = editor("hola mundo")
        editor.select(0, 4)
        assertTrue(editor.execute("edicion.escribirTexto", CommandArgs.Text("!")))
        editor.readOnly = true
        assertFalse(editor.execute("edicion.escribirTexto", CommandArgs.Text("?")))
        assertFalse(editor.execute("edicion.borrarAtras"))
        assertFalse(editor.execute("edicion.deshacer"))
        assertEquals(listOf("hola! mundo"), editor.texts)
    }

    @Test
    fun `en modo lectura la seleccion sigue moviendose`() {
        val editor = editor("hola mundo", "segunda")
        editor.readOnly = true
        assertTrue(editor.execute("seleccion.fijar", CommandArgs.Select(com.amaranto.core.model.position.Selection(at(1, 3)))))
        assertEquals(at(1, 3), editor.cursor)
    }

    @Test
    fun `al salir del modo lectura se vuelve a editar`() {
        val editor = editor("hola")
        editor.select(0, 4)
        editor.readOnly = true
        assertFalse(editor.execute("edicion.escribirTexto", CommandArgs.Text("x")))
        editor.readOnly = false
        assertTrue(editor.execute("edicion.escribirTexto", CommandArgs.Text("x")))
        assertEquals(listOf("holax"), editor.texts)
    }
}
