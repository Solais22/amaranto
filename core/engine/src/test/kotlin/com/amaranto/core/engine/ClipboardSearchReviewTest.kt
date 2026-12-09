package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.search.SearchOptions
import com.amaranto.core.model.style.CharFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ClipboardSearchReviewTest {
    private fun Editor.selected() = state.selection.start to state.selection.end

    @Test
    fun `copiar y pegar conserva el formato`() {
        val editor = editorOf(Paragraph(listOf(Run("ab", CharFormat(bold = true)))), paragraph(""))
        assertFalse(editor.execute("edicion.copiar"))
        assertFalse(editor.execute("edicion.pegar"))
        editor.select(0, 0, 2)
        editor.execute("edicion.copiar")
        editor.select(1, 0)
        editor.execute("edicion.pegar")
        assertEquals(true, editor.paragraph(1).runs[0].format.bold)
        assertEquals(1, editor.undoDepth)
    }

    @Test
    fun `cortar y pegar sobre una seleccion`() {
        val editor = editor("uno dos")
        editor.select(0, 0, 4)
        editor.execute("edicion.cortar")
        assertEquals(listOf("dos"), editor.texts)
        editor.select(0, 0, 3)
        editor.execute("edicion.pegar")
        assertEquals(listOf("uno "), editor.texts)
    }

    @Test
    fun `pegar texto plano y fragmentos`() {
        val editor = editor("")
        editor.run("edicion.pegar", "a\nb")
        assertEquals(listOf("a", "b"), editor.texts)
        assertFalse(editor.run("edicion.pegar", ""))
        editor.execute("edicion.pegar", CommandArgs.Fragment(listOf(paragraph("c"))))
        assertEquals(listOf("a", "bc"), editor.texts)
    }

    @Test
    fun `buscar recorre y vuelve al principio`() {
        val editor = editor("eco eco", "Eco")
        val find = CommandArgs.Find("eco")
        editor.execute("edicion.buscarSiguiente", find)
        assertEquals(at(0, 0) to at(0, 3), editor.selected())
        editor.execute("edicion.buscarSiguiente", find)
        editor.execute("edicion.buscarSiguiente", find)
        assertEquals(at(1, 0) to at(1, 3), editor.selected())
        editor.execute("edicion.buscarSiguiente", find)
        assertEquals(at(0, 0) to at(0, 3), editor.selected())
        assertFalse(editor.execute("edicion.buscarSiguiente", CommandArgs.Find("nada")))
        assertFalse(editor.canUndo)
    }

    @Test
    fun `reemplazar uno a uno`() {
        val editor = editor("a-a-a")
        val find = CommandArgs.Find("a", "xyz")
        editor.execute("edicion.reemplazar", find)
        assertEquals(at(0, 0) to at(0, 1), editor.selected())
        editor.execute("edicion.reemplazar", find)
        assertEquals(listOf("xyz-a-a"), editor.texts)
        assertEquals(at(0, 4) to at(0, 5), editor.selected())
        editor.execute("edicion.reemplazar", find)
        editor.execute("edicion.reemplazar", find)
        assertEquals(listOf("xyz-xyz-xyz"), editor.texts)
        assertEquals(at(0, 11), editor.cursor)
    }

    @Test
    fun `reemplazar por un texto que contiene la busqueda`() {
        val editor = editor("a a")
        val find = CommandArgs.Find("a", "aa")
        repeat(2) { editor.execute("edicion.reemplazar", find) }
        assertEquals(listOf("aa a"), editor.texts)
        assertEquals(at(0, 3) to at(0, 4), editor.selected())
    }

    @Test
    fun `reemplazar todo es un solo paso`() {
        val editor = editor("2026-11-27 y 2027-01-02", "sin")
        val find = CommandArgs.Find("(\\d{4})-(\\d\\d)-(\\d\\d)", "\$3/\$2/\$1", SearchOptions(regex = true))
        editor.execute("edicion.reemplazarTodo", find)
        assertEquals("27/11/2026 y 02/01/2027", editor.texts[0])
        assertEquals(1, editor.undoDepth)
        editor.execute("edicion.deshacer")
        assertEquals("2026-11-27 y 2027-01-02", editor.texts[0])
        assertFalse(editor.execute("edicion.reemplazarTodo", CommandArgs.Find("nada", "x")))
        assertFalse(editor.execute("edicion.reemplazarTodo", CommandArgs.Find("(", "x", SearchOptions(regex = true))))
        assertFalse(editor.execute("edicion.reemplazarTodo", CommandArgs.Find("sin", "sin")))
    }

    @Test
    fun `reemplazar por vacio`() {
        val editor = editor("aXbXc")
        editor.execute("edicion.reemplazarTodo", CommandArgs.Find("X", ""))
        assertEquals(listOf("abc"), editor.texts)
    }

    @Test
    fun `aceptar y rechazar cambios`() {
        val inserted = Run("nuevo", annotations = RunAnnotations(insertion = Revision(1, "Ana", 0)))
        val deleted = Run("viejo", annotations = RunAnnotations(deletion = Revision(2, "Ana", 0)))
        fun open() = editorOf(Paragraph(listOf(inserted, deleted)))
        val accept = open()
        accept.select(0, 10)
        accept.execute("revision.aceptarTodo")
        assertEquals(listOf("nuevo"), accept.texts)
        assertEquals(at(0, 5), accept.cursor)
        assertFalse(accept.commandState("revision.aceptarTodo").enabled)
        val reject = open()
        reject.execute("revision.rechazarTodo")
        assertEquals(listOf("viejo"), reject.texts)
        val some = open()
        some.execute("revision.aceptar", CommandArgs.Revisions(setOf(2)))
        some.execute("revision.rechazar", CommandArgs.Revisions(setOf(1)))
        assertEquals(listOf(""), some.texts)
        assertEquals(2, some.undoDepth)
    }
}
