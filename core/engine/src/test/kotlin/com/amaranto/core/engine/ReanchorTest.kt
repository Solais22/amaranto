package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.input.ReanchorMath
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.style.Alignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReanchorTest {

    private fun conImagen(wrap: TextWrap): Editor {
        val editor = editorOf(paragraph("uno"), Image("m", 2000, 1000, wrap = wrap), paragraph("dos"), paragraph("tres"))
        editor.select(at(1, 0), at(1, 1))
        return editor
    }

    @Test
    fun `una imagen con texto alrededor se ancla a otro lugar y se alinea`() {
        val editor = conImagen(TextWrap.SQUARE)
        assertTrue(editor.commandState("imagen.reanclar").enabled)
        assertTrue(editor.execute("imagen.reanclar", CommandArgs.Reanchor(2, Alignment.END)))
        assertEquals(listOf("uno", "dos", "Image", "tres"), editor.texts)
        val moved = editor.state.document.block(2) as Image
        assertEquals(Alignment.END, moved.align)
        assertEquals(TextWrap.SQUARE, moved.wrap)
        assertEquals(0, moved.offsetX)
        assertNotNull(editor.state.selectedPicture)
    }

    @Test
    fun `volver a anclar se puede deshacer`() {
        val editor = conImagen(TextWrap.TIGHT)
        editor.execute("imagen.reanclar", CommandArgs.Reanchor(3, Alignment.START))
        assertTrue(editor.state.document.block(3) is Image)
        editor.execute("edicion.deshacer")
        assertTrue(editor.state.document.block(1) is Image)
    }

    @Test
    fun `una imagen en linea o suelta no se vuelve a anclar`() {
        assertFalse(conImagen(TextWrap.INLINE).commandState("imagen.reanclar").enabled)
        assertFalse(conImagen(TextWrap.IN_FRONT).commandState("imagen.reanclar").enabled)
        assertFalse(conImagen(TextWrap.BEHIND).commandState("imagen.reanclar").enabled)
    }

    @Test
    fun `la vista previa no toca el documento`() {
        val session = session("uno", "dos")
        val editor = conImagen(TextWrap.SQUARE)
        val before = editor.state.document
        val preview = com.amaranto.core.engine.input.EditorSession(editor).previewReanchor(2, Alignment.START)
        assertNotNull(preview)
        assertTrue(preview.block(2) is Image)
        assertTrue(editor.state.document === before)
        assertNull(session.previewReanchor(0, Alignment.START))
    }

    @Test
    fun `los indices de la vista previa vuelven al documento original`() {
        // Original: A0 B1 I2 C3 D4. Con la imagen antes de D: A B C I D, imagen en el lugar 3.
        assertEquals(3, ReanchorMath.destinationBefore(target = 4, from = 2))
        assertEquals(1, ReanchorMath.destinationBefore(target = 1, from = 2))
        assertEquals(2, ReanchorMath.destinationBefore(target = 3, from = 2))
        assertEquals(0, ReanchorMath.originalIndex(0, from = 2, dest = 3))
        assertEquals(1, ReanchorMath.originalIndex(1, from = 2, dest = 3))
        assertEquals(3, ReanchorMath.originalIndex(2, from = 2, dest = 3))
        assertEquals(2, ReanchorMath.originalIndex(3, from = 2, dest = 3))
        assertEquals(4, ReanchorMath.originalIndex(4, from = 2, dest = 3))
    }
}
