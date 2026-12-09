package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.Grouping
import com.amaranto.core.engine.history.History
import com.amaranto.core.engine.history.Snapshot
import com.amaranto.core.model.Document
import com.amaranto.core.model.position.Selection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryTest {
    @Test
    fun `escribir una palabra es un solo paso`() {
        val editor = editor("")
        editor.typeText("hola")
        assertEquals(1, editor.undoDepth)
        assertTrue(editor.execute("edicion.deshacer"))
        assertEquals(listOf(""), editor.texts)
        assertTrue(editor.execute("edicion.rehacer"))
        assertEquals(listOf("hola"), editor.texts)
        assertEquals(at(0, 4), editor.cursor)
    }

    @Test
    fun `cada palabra nueva abre un grupo`() {
        val editor = editor("")
        editor.typeText("hola mundo")
        assertEquals(2, editor.undoDepth)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("hola "), editor.texts)
    }

    @Test
    fun `una pausa mayor de un segundo cierra el grupo`() {
        val clock = FakeClock()
        val editor = editor("", clock = clock)
        editor.typeText("ho")
        clock.advance(1000)
        editor.typeText("l")
        assertEquals(1, editor.undoDepth)
        clock.advance(1001)
        editor.typeText("a")
        assertEquals(2, editor.undoDepth)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("hol"), editor.texts)
    }

    @Test
    fun `cambiar la seleccion cierra el grupo aunque se vuelva al mismo sitio`() {
        val editor = editor("")
        editor.typeText("ab")
        editor.select(0, 0)
        editor.select(0, 2)
        editor.typeText("c")
        assertEquals(2, editor.undoDepth)
    }

    @Test
    fun `borrar se agrupa por separado de escribir`() {
        val editor = editor("")
        editor.typeText("abcd")
        editor.execute("edicion.borrarAtras")
        editor.execute("edicion.borrarAtras")
        assertEquals(2, editor.undoDepth)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("abcd"), editor.texts)
        assertEquals(at(0, 4), editor.cursor)
    }

    @Test
    fun `una edicion nueva vacia la pila de rehacer`() {
        val editor = editor("")
        editor.typeText("a")
        editor.execute("edicion.deshacer")
        assertTrue(editor.canRedo)
        editor.typeText("b")
        assertFalse(editor.canRedo)
        assertFalse(editor.execute("edicion.rehacer"))
    }

    @Test
    fun `escribir tras deshacer no se une al grupo anterior`() {
        val editor = editor("")
        editor.typeText("a b")
        editor.execute("edicion.deshacer")
        editor.typeText("c")
        assertEquals(2, editor.undoDepth)
    }

    @Test
    fun `como maximo doscientos pasos`() {
        val editor = editor("")
        repeat(250) { editor.execute("edicion.nuevoParrafo") }
        assertEquals(200, editor.undoDepth)
        while (editor.canUndo) editor.execute("edicion.deshacer")
        assertEquals(51, editor.texts.size)
    }

    @Test
    fun `sin cambios no hay paso`() {
        val editor = editor("abc")
        assertFalse(editor.execute("edicion.deshacer"))
        assertFalse(editor.execute("edicion.borrarAtras"))
        assertFalse(editor.execute("seleccion.fijar", CommandArgs.Select(Selection(at(0, 0)))))
        editor.select(0, 0, 3)
        editor.execute("edicion.copiar")
        editor.run("parrafo.espacioAntes", 100)
        editor.run("parrafo.espacioAntes", 100)
        assertEquals(1, editor.undoDepth)
    }

    @Test
    fun `abrir otro documento borra el historial y conserva el portapapeles`() {
        val editor = editor("abc")
        editor.select(0, 0, 3)
        editor.execute("edicion.cortar")
        editor.open(Document())
        assertFalse(editor.canUndo)
        editor.execute("edicion.pegar")
        assertEquals(listOf("abc"), editor.texts)
    }

    @Test
    fun `uso directo del historial`() {
        val history = History(maxSteps = 1, clock = { 0 })
        val a = Snapshot(Document(), Selection(at(0, 0)))
        val b = Snapshot(Document(), Selection(at(0, 0)))
        history.record(a, b, Grouping.None)
        history.record(b, a, Grouping.None)
        assertEquals(1, history.undoDepth)
        assertEquals(b, history.undo())
        assertNull(history.undo())
        history.clear()
        assertNull(history.redo())
    }
}
