package com.amaranto.core.engine

import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.OffsetRange
import com.amaranto.core.engine.input.PlainClipboard
import com.amaranto.core.engine.input.SessionChange
import com.amaranto.core.engine.input.TextIndex
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.CharFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeClipboard(var content: String? = null) : PlainClipboard {
    override fun read(): String? = content

    override fun write(text: String) {
        content = text
    }
}

fun session(vararg lines: String) = EditorSession(editor(*lines))

val EditorSession.texts: List<String> get() = editor.texts

fun EditorSession.cursorAt(block: Int, offset: Int) = select(Selection(at(block, offset)))

class TextIndexTest {

    private val index = TextIndex(
        editorOf(
            paragraph("ab"),
            Table.create(1, 2, 9000),
            Image("m", 100, 100),
            PageBreak,
            paragraph("😀c"),
        ).document,
    )

    @Test
    fun `el documento se lee como una sola cadena`() {
        assertEquals("ab\n\n\n￼\n￼\n😀c", index.text(0, index.length))
        assertEquals(12, index.length)
        assertEquals("b\n\n", index.text(1, 4))
        assertEquals("", index.text(5, 2))
    }

    @Test
    fun `las posiciones van y vuelven`() {
        val positions = listOf(at(0, 0), at(0, 2), inCell(1, 0, 0), inCell(1, 0, 1), at(2, 0), at(2, 1), at(4, 1))
        for (position in positions) assertEquals(position, index.positionOf(index.offsetOf(position)))
        // El emoji ocupa dos unidades UTF-16 y un punto de código.
        assertEquals(index.offsetOf(at(4, 0)) + 2, index.offsetOf(at(4, 1)))
        assertEquals(at(4, 2), index.positionOf(999))
        assertEquals(at(0, 0), index.positionOf(-1))
    }

    @Test
    fun `antes y despues de una tabla caen en sus celdas`() {
        assertEquals(index.offsetOf(inCell(1, 0, 0)), index.offsetOf(at(1, 0)))
        assertEquals(index.offsetOf(inCell(1, 0, 1)), index.offsetOf(at(1, 1)))
        // Una posición que ya no existe se ajusta.
        assertEquals(index.length, index.offsetOf(at(99, 99)))
    }
}

class EditorSessionTest {

    @Test
    fun `componer una palabra es un solo paso de deshacer`() {
        val session = session("")
        for (text in listOf("h", "ho", "hol", "hola")) session.setComposingText(text)
        assertEquals(OffsetRange(0, 4), session.composing)
        session.commitText("hola")
        assertNull(session.composing)
        session.commitText(" ")
        for (text in listOf("m", "mu", "mundo")) session.setComposingText(text)
        session.commitText("mundo")
        assertEquals(listOf("hola mundo"), session.texts)
        assertEquals(2, session.editor.undoDepth)
        session.execute("edicion.deshacer")
        assertEquals(listOf("hola "), session.texts)
    }

    @Test
    fun `corregir una palabra conserva el formato de lo que no cambia`() {
        val bold = CharFormat(bold = true)
        val session = EditorSession(editorOf(Paragraph(listOf(Run("ca", bold), Run("sa roja")))))
        session.setComposingRegion(0, 4)
        session.commitText("cama")
        val runs = session.editor.paragraph(0).runs
        assertEquals(listOf("ca", "ma roja"), runs.map { it.text })
        assertEquals(true, runs[0].format.bold)
        assertEquals(4, session.selectionStart)
    }

    @Test
    fun `una region sin cambios solo mueve el cursor`() {
        val session = session("hola")
        session.setComposingRegion(4, 0)
        session.commitText("hola")
        assertEquals(listOf("hola"), session.texts)
        assertEquals(4, session.selectionStart)
        assertEquals(0, session.editor.undoDepth)
    }

    @Test
    fun `la negrita elegida se aplica al texto compuesto`() {
        val session = session("a ")
        session.cursorAt(0, 2)
        session.execute("formato.negrita")
        session.setComposingText("b")
        session.setComposingText("bc")
        session.commitText("bc")
        val runs = session.editor.paragraph(0).runs
        assertEquals(listOf("a ", "bc"), runs.map { it.text })
        assertEquals(true, runs[1].format.bold)
    }

    @Test
    fun `el teclado lee alrededor de la seleccion`() {
        val session = session("uno", "dos")
        session.setSelection(2, 5)
        assertEquals("un", session.textBefore(10))
        assertEquals("o\nd", session.selectedText())
        assertEquals("os", session.textAfter(10))
        assertEquals("s", session.textBefore(0) + session.textAfter(10).last())
        session.setSelection(0, 0)
        assertNull(session.selectedText())
        assertEquals("", session.textBefore(Int.MAX_VALUE))
        assertEquals("uno\ndos", session.textAfter(Int.MAX_VALUE))
    }

    @Test
    fun `la posicion pedida para el cursor se respeta`() {
        val session = session("")
        session.commitText("()", 0)
        assertEquals(0, session.selectionStart)
        session.commitText("a", 2)
        assertEquals(2, session.selectionStart)
        session.setComposingText("bb", -0)
        assertEquals(OffsetRange(2, 4), session.composing)
        assertEquals(2, session.selectionStart)
    }

    @Test
    fun `borrar alrededor funciona dentro y entre parrafos`() {
        val session = session("uno", "dos tres")
        session.cursorAt(1, 4)
        session.deleteSurrounding(4, 2)
        assertEquals(listOf("uno", "es"), session.texts)
        assertEquals(4, session.selectionStart)
        session.deleteSurrounding(1, 0)
        assertEquals(listOf("unoes"), session.texts)
        session.deleteSurrounding(2, 0)
        assertEquals(listOf("ues"), session.texts)
        session.deleteSurrounding(0, 99)
        assertEquals(listOf("u"), session.texts)
        session.deleteSurrounding(9, 0)
        assertEquals(listOf(""), session.texts)
        session.deleteSurrounding(1, 1)
        assertEquals(listOf(""), session.texts)
    }

    @Test
    fun `borrar varios caracteres a traves de un salto`() {
        val session = session("uno", "dos")
        session.cursorAt(1, 1)
        session.deleteSurrounding(3, 0)
        assertEquals(listOf("unos"), session.texts)
        assertEquals(2, session.selectionStart)
    }

    @Test
    fun `borrar alrededor no toca la seleccion`() {
        val session = session("abcdef")
        session.setSelection(4, 2)
        session.deleteSurrounding(1, 1)
        assertEquals(listOf("acdf"), session.texts)
        assertEquals("cd", session.selectedText())
        assertEquals(at(0, 3), session.state.selection.anchor)
    }

    @Test
    fun `borrar un emoji compuesto de una vez`() {
        val session = session("a👨‍👩‍👧")
        session.cursorAt(0, 6)
        session.deleteSurrounding(1, 0)
        assertEquals(listOf("a"), session.texts)
        session.commitText("😀😀")
        session.deleteSurroundingCodePoints(1, 0)
        assertEquals(listOf("a😀"), session.texts)
        session.cursorAt(0, 0)
        session.deleteSurroundingCodePoints(0, 2)
        assertEquals(listOf(""), session.texts)
    }

    @Test
    fun `la palabra en composicion se acorta al borrar dentro`() {
        val session = session("")
        session.setComposingText("hola")
        session.deleteSurrounding(1, 0)
        assertEquals(OffsetRange(0, 3), session.composing)
        session.deleteSurrounding(3, 0)
        assertNull(session.composing)
    }

    @Test
    fun `escribir un guion y un espacio empieza una lista y retroceso la quita`() {
        val session = session("")
        session.commitText("-")
        session.commitText(" ")
        assertEquals(listOf(""), session.texts)
        assertTrue(session.editor.paragraph(0).properties.numbering != null)
        session.deleteSurrounding(1, 0)
        assertNull(session.editor.paragraph(0).properties.numbering)
    }

    @Test
    fun `el salto de linea del teclado crea parrafos y sale de las listas`() {
        val session = session("ab")
        session.cursorAt(0, 1)
        session.commitText("\n")
        assertEquals(listOf("a", "b"), session.texts)
        session.performNewLine()
        assertEquals(listOf("a", "", "b"), session.texts)
        session.commitText("x\ny")
        assertEquals(listOf("a", "", "x", "yb"), session.texts)
    }

    @Test
    fun `lo ajeno al teclado interrumpe la composicion y se avisa`() {
        val session = session("")
        val changes = ArrayList<SessionChange>()
        val listener: (SessionChange) -> Unit = { changes.add(it) }
        session.addListener(listener)
        session.setComposingText("ho")
        assertEquals(SessionChange(true, fromKeyboard = true, cancelledComposing = false), changes.last())
        session.cursorAt(0, 0)
        assertEquals(SessionChange(false, fromKeyboard = false, cancelledComposing = true), changes.last())
        assertNull(session.composing)
        session.finishComposing()
        assertEquals(2, changes.size)
        session.removeListener(listener)
        session.commitText("a")
        assertEquals(2, changes.size)
    }

    @Test
    fun `finalizar la composicion deja el texto`() {
        val session = session("")
        session.setComposingText("ho")
        assertEquals(0, session.composingRange!!.start.offset)
        session.finishComposing()
        assertNull(session.composingRange)
        session.setComposingText("")
        assertNull(session.composing)
        assertEquals(listOf("ho"), session.texts)
    }

    @Test
    fun `uno dos y tres toques`() {
        val session = session("Hola mundo. Adiós.")
        session.tap(at(0, 7), 1)
        assertTrue(session.state.selection.isCollapsed)
        session.tap(at(0, 7), 2)
        assertEquals("mundo", session.selectedText())
        session.tap(at(0, 7), 3)
        assertEquals("Hola mundo. Adiós.", session.selectedText())
        val withImage = EditorSession(editorOf(Image("m", 100, 100), paragraph("a")))
        withImage.tap(at(0, 0), 2)
        assertEquals(TextIndex.Placeholder, withImage.selectedText())
    }

    @Test
    fun `copiar y pegar conserva el formato solo dentro de la app`() {
        val session = EditorSession(editorOf(Paragraph(listOf(Run("ab", CharFormat(bold = true)))), paragraph("")))
        val clipboard = FakeClipboard()
        assertFalse(session.copy(clipboard))
        assertFalse(session.cut(clipboard))
        session.select(Selection(at(0, 0), at(0, 2)))
        assertTrue(session.copy(clipboard))
        assertEquals("ab", clipboard.content)
        session.cursorAt(1, 0)
        session.paste(clipboard)
        assertEquals(true, session.editor.paragraph(1).runs[0].format.bold)
        clipboard.content = "de fuera"
        session.cursorAt(1, 2)
        session.paste(clipboard)
        assertEquals("abde fuera", session.texts[1])
        session.select(Selection(at(0, 0), at(0, 2)))
        assertTrue(session.cut(clipboard))
        assertEquals("", session.texts[0])
    }

    @Test
    fun `abrir otro documento reinicia`() {
        val session = session("uno")
        session.commitText("x")
        session.open(editor("dos").document)
        assertEquals(listOf("dos"), session.texts)
        assertFalse(session.editor.canUndo)
    }

    @Test
    fun `una posicion atrasada se ajusta al documento`() {
        val session = session("uno", "dos")
        for (count in 1..3) session.tap(at(9, 9), count)
        assertEquals(1, session.state.selection.focus.blockIndex)
        session.select(Selection(at(0, 99), at(9, 99)))
        assertEquals(Selection(at(0, 3), at(1, 3)), session.state.selection)
    }
}
