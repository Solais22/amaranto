package com.amaranto.core.engine

import com.amaranto.core.engine.input.EditorKey
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.KeyOutcome
import com.amaranto.core.engine.input.KeyStroke
import com.amaranto.core.engine.input.LineMove
import com.amaranto.core.engine.input.LineNavigator
import com.amaranto.core.engine.input.press
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.Alignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Cada párrafo es una línea y la columna objetivo es el offset de partida. */
private object ParagraphLines : LineNavigator {
    override fun lineStart(position: DocPosition) = position.copy(offset = 0)

    override fun lineEnd(position: DocPosition) = position.copy(offset = 3)

    override fun vertical(position: DocPosition, direction: Int, goalX: Float?): LineMove? {
        val block = position.blockIndex + direction
        if (block !in 0..2) return null
        val goal = goalX ?: position.offset.toFloat()
        val limit = if (block == 1) 1 else 3
        return LineMove(DocPosition(block, minOf(goal.toInt(), limit)), goal)
    }
}

class KeysTest {

    private val clipboard = FakeClipboard()

    private fun EditorSession.key(
        key: EditorKey,
        ctrl: Boolean = false,
        shift: Boolean = false,
        lines: LineNavigator? = ParagraphLines,
    ) = press(KeyStroke(key, ctrl, shift), clipboard, lines)

    private val EditorSession.cursor get() = state.selection.focus

    @Test
    fun `las flechas cruzan parrafos`() {
        val session = session("ab", "c")
        session.cursorAt(0, 2)
        session.key(EditorKey.RIGHT)
        assertEquals(at(1, 0), session.cursor)
        session.key(EditorKey.LEFT)
        assertEquals(at(0, 2), session.cursor)
        session.key(EditorKey.LEFT, shift = true)
        assertEquals("b", session.selectedText())
        session.key(EditorKey.RIGHT)
        assertEquals(Selection(at(0, 2)), session.state.selection)
        session.cursorAt(0, 0)
        session.key(EditorKey.LEFT)
        assertEquals(at(0, 0), session.cursor)
        session.cursorAt(1, 1)
        session.key(EditorKey.RIGHT)
        assertEquals(at(1, 1), session.cursor)
    }

    @Test
    fun `control mas menos cero e imprimir los resuelve la interfaz`() {
        val session = session("hola")
        assertEquals(KeyOutcome.ZOOM_IN, session.key(EditorKey.PLUS, ctrl = true))
        assertEquals(KeyOutcome.ZOOM_OUT, session.key(EditorKey.MINUS, ctrl = true))
        assertEquals(KeyOutcome.ZOOM_RESET, session.key(EditorKey.ZERO, ctrl = true))
        assertEquals(KeyOutcome.PRINT, session.key(EditorKey.P, ctrl = true))
        // Sin Ctrl no son atajos: el motor no los atiende.
        assertEquals(KeyOutcome.IGNORED, session.key(EditorKey.PLUS))
    }

    @Test
    fun `control intro mete un salto de pagina`() {
        val session = session("hola")
        session.cursorAt(0, 2)
        assertEquals(KeyOutcome.HANDLED, session.key(EditorKey.ENTER, ctrl = true))
        assertEquals(1, session.state.document.sections[0].blocks.count { it === com.amaranto.core.model.block.PageBreak })
    }

    @Test
    fun `con control las flechas saltan palabras`() {
        val session = session("uno, dos tres")
        session.cursorAt(0, 0)
        session.key(EditorKey.RIGHT, ctrl = true)
        assertEquals(at(0, 3), session.cursor)
        session.key(EditorKey.RIGHT, ctrl = true)
        assertEquals(at(0, 8), session.cursor)
        session.key(EditorKey.LEFT, ctrl = true)
        assertEquals(at(0, 5), session.cursor)
    }

    @Test
    fun `subir y bajar recuerda la columna`() {
        val session = session("abcd", "e", "fghi")
        session.cursorAt(0, 3)
        session.key(EditorKey.DOWN)
        assertEquals(at(1, 1), session.cursor)
        session.key(EditorKey.DOWN)
        assertEquals(at(2, 3), session.cursor)
        // En la última línea baja hasta el final.
        session.cursorAt(2, 1)
        session.key(EditorKey.DOWN)
        assertEquals(at(2, 3), session.cursor)
        session.cursorAt(0, 2)
        session.key(EditorKey.UP)
        assertEquals(at(0, 0), session.cursor)
        // Con selección y sin Mayúsculas parte del borde.
        session.select(Selection(at(0, 1), at(1, 1)))
        session.key(EditorKey.DOWN)
        assertEquals(at(2, 1), session.cursor)
        session.key(EditorKey.UP, lines = null)
        assertEquals(at(2, 1), session.cursor)
    }

    @Test
    fun `inicio y fin`() {
        val session = session("abcd", "ef")
        session.cursorAt(0, 2)
        session.key(EditorKey.HOME)
        assertEquals(at(0, 0), session.cursor)
        session.key(EditorKey.END)
        assertEquals(at(0, 3), session.cursor)
        session.key(EditorKey.END, lines = null)
        assertEquals(at(0, 4), session.cursor)
        session.key(EditorKey.END, ctrl = true)
        assertEquals(at(1, 2), session.cursor)
        session.key(EditorKey.HOME, ctrl = true, shift = true)
        assertEquals("abcd\nef", session.selectedText())
    }

    @Test
    fun `borrar palabras`() {
        val session = session("uno dos", "x")
        session.cursorAt(0, 7)
        session.key(EditorKey.BACKSPACE, ctrl = true)
        assertEquals(listOf("uno ", "x"), session.texts)
        session.cursorAt(0, 0)
        session.key(EditorKey.DELETE, ctrl = true)
        assertEquals(listOf(" ", "x"), session.texts)
        session.cursorAt(1, 0)
        session.key(EditorKey.BACKSPACE, ctrl = true)
        assertEquals(listOf(" x"), session.texts)
        session.key(EditorKey.BACKSPACE)
        assertEquals(listOf("x"), session.texts)
        session.key(EditorKey.DELETE)
        assertEquals(listOf(""), session.texts)
    }

    @Test
    fun `atajos de formato historial y portapapeles`() {
        val session = session("hola")
        session.key(EditorKey.A, ctrl = true)
        for (key in listOf(EditorKey.B, EditorKey.I, EditorKey.U)) session.key(key, ctrl = true)
        val format = session.editor.paragraph(0).runs[0].format
        assertEquals(Triple(true, true, true), Triple(format.bold, format.italic, format.underline))
        session.key(EditorKey.X, ctrl = true, shift = true)
        assertEquals(true, session.editor.paragraph(0).runs[0].format.strikethrough)
        session.key(EditorKey.C, ctrl = true)
        assertEquals("hola", clipboard.content)
        session.key(EditorKey.X, ctrl = true)
        assertEquals(listOf(""), session.texts)
        session.key(EditorKey.V, ctrl = true)
        assertEquals(listOf("hola"), session.texts)
        session.key(EditorKey.Z, ctrl = true)
        assertEquals(listOf(""), session.texts)
        session.key(EditorKey.Y, ctrl = true)
        assertEquals(listOf("hola"), session.texts)
        session.key(EditorKey.Z, ctrl = true)
        session.key(EditorKey.Z, ctrl = true, shift = true)
        assertEquals(listOf("hola"), session.texts)
    }

    @Test
    fun `atajos de parrafo`() {
        val session = session("hola")
        val cases = listOf(
            EditorKey.E to Alignment.CENTER,
            EditorKey.R to Alignment.END,
            EditorKey.J to Alignment.JUSTIFY,
            EditorKey.L to Alignment.START,
        )
        for ((key, alignment) in cases) {
            session.key(key, ctrl = true)
            assertEquals(alignment, session.editor.paragraph(0).properties.alignment)
        }
        session.key(EditorKey.L, ctrl = true, shift = true)
        assertEquals(1, session.editor.paragraph(0).properties.numbering?.numId)
        session.key(EditorKey.C, ctrl = true, shift = true)
        session.key(EditorKey.V, ctrl = true, shift = true)
    }

    @Test
    fun `buscar y guardar los resuelve la interfaz`() {
        val session = session("a")
        assertEquals(KeyOutcome.FIND, session.key(EditorKey.F, ctrl = true))
        assertEquals(KeyOutcome.SAVE, session.key(EditorKey.S, ctrl = true))
        assertEquals(KeyOutcome.IGNORED, session.key(EditorKey.A))
        assertEquals(KeyOutcome.IGNORED, session.key(EditorKey.ENTER, ctrl = true))
        assertEquals(KeyOutcome.HANDLED, session.key(EditorKey.Z, ctrl = true))
    }

    @Test
    fun `tabulador en texto y listas`() {
        val session = session("a")
        session.cursorAt(0, 1)
        session.key(EditorKey.TAB)
        assertEquals(listOf("a\t"), session.texts)
        session.key(EditorKey.TAB, shift = true)
        assertEquals(listOf("a\t"), session.texts)
        session.key(EditorKey.ENTER)
        session.execute("parrafo.vinetas")
        session.key(EditorKey.TAB)
        assertEquals(1, session.editor.paragraph(1).properties.numbering?.level)
        session.key(EditorKey.TAB, shift = true)
        assertEquals(0, session.editor.paragraph(1).properties.numbering?.level)
        // Enter continúa la lista y en un elemento vacío sale de ella.
        session.commitText("x")
        session.key(EditorKey.ENTER)
        assertEquals(1, session.editor.paragraph(2).properties.numbering?.numId)
        session.key(EditorKey.ENTER)
        assertNull(session.editor.paragraph(2).properties.numbering)
    }

    @Test
    fun `tabulador entre celdas`() {
        val session = EditorSession(editorOf(Table.create(2, 2, 9000)))
        session.select(Selection(inCell(0, 0, 0)))
        session.commitText("a")
        session.key(EditorKey.TAB)
        assertEquals(inCell(0, 0, 1), session.cursor)
        session.key(EditorKey.TAB, shift = true)
        assertEquals("a", session.selectedText())
        session.key(EditorKey.TAB, shift = true)
        assertEquals("a", session.selectedText())
    }
}
