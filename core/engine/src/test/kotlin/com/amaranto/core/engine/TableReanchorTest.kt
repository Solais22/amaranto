package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.style.Alignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TableReanchorTest {

    private val tabla = Table(listOf(2000), listOf(TableRow(listOf(TableCell(listOf(paragraph("a")))))))

    private fun conTabla(): Editor {
        val editor = editorOf(paragraph("uno"), tabla, paragraph("dos"), paragraph("tres"))
        editor.select(inCell(1, 0, 0))
        return editor
    }

    private fun Editor.mover(dest: Int, align: Alignment) =
        execute("tabla.reanclar", CommandArgs.Reanchor(dest, align))

    @Test
    fun `la tabla pasa a otro lugar y el cursor sigue en su celda`() {
        val editor = conTabla()
        assertTrue(editor.mover(2, Alignment.START))
        assertEquals(listOf("uno", "dos", "Table", "tres"), editor.texts)
        assertEquals(inCell(2, 0, 0), editor.cursor)
    }

    @Test
    fun `a un lado queda con texto alrededor`() {
        val editor = conTabla()
        assertTrue(editor.mover(2, Alignment.END))
        val moved = editor.document.block(2) as Table
        assertEquals(TableAlignment.END, moved.alignment)
        assertTrue(moved.wrapAround)
    }

    @Test
    fun `al centro queda sola`() {
        val editor = conTabla()
        editor.mover(1, Alignment.START)
        assertTrue(editor.mover(2, Alignment.CENTER))
        val moved = editor.document.block(2) as Table
        assertEquals(TableAlignment.CENTER, moved.alignment)
        assertFalse(moved.wrapAround)
    }

    @Test
    fun `mover se puede deshacer`() {
        val editor = conTabla()
        val before = editor.document
        editor.mover(2, Alignment.END)
        editor.execute("edicion.deshacer")
        assertEquals(before, editor.document)
    }

    @Test
    fun `no se mueve sin cursor en la tabla ni siendo el unico bloque`() {
        val fuera = conTabla()
        fuera.select(at(0, 0))
        assertFalse(fuera.commandState("tabla.reanclar").enabled)
        val sola = editorOf(tabla)
        sola.select(inCell(0, 0, 0))
        assertFalse(sola.commandState("tabla.reanclar").enabled)
    }

    @Test
    fun `la vista previa no toca el documento`() {
        val editor = conTabla()
        val before = editor.document
        val preview = EditorSession(editor).previewTableReanchor(2, Alignment.START)
        assertNotNull(preview)
        assertTrue(preview.block(2) is Table)
        assertTrue(editor.document === before)
    }
}
