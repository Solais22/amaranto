package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextWrap
import kotlin.test.Test
import kotlin.test.assertEquals

class DrawingCommandTest {
    private val ink = Image("tinta", 900, 600, wrap = TextWrap.IN_FRONT)

    @Test
    fun `el dibujo queda despues de su bloque`() {
        val editor = editorOf(paragraph("uno"), paragraph("dos"))
        editor.execute("insertar.dibujo", CommandArgs.Drawings(listOf(0 to ink)))
        assertEquals(ink, editor.state.document.blocks[1])
    }

    @Test
    fun `varios dibujos se deshacen de una vez`() {
        val editor = editorOf(paragraph("uno"), paragraph("dos"))
        val before = editor.state.document
        editor.execute("insertar.dibujo", CommandArgs.Drawings(listOf(0 to ink, 1 to ink)))
        assertEquals(4, editor.state.document.blocks.size)
        editor.execute("edicion.deshacer")
        assertEquals(before.blocks, editor.state.document.blocks)
    }
}
