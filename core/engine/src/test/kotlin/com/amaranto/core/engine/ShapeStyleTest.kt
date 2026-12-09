package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShapeStyleTest {

    private fun conForma(shape: ShapeSpec?): Editor {
        val editor = editor("Hola")
        editor.select(0, 4)
        editor.execute("insertar.imagen", CommandArgs.Picture(Image("forma-1", 2000, 1000, shape = shape)))
        return editor
    }

    @Test
    fun `el estilo de una forma cambia su imagen y su descripcion de dibujo`() {
        val editor = conForma(ShapeSpec("OVAL", -65536, null, 14))
        assertTrue(editor.commandState("imagen.figura").enabled)
        val nuevo = ShapeSpec("OVAL", -16776961, -256, 30)
        assertTrue(editor.execute("imagen.figura", CommandArgs.ShapeChange("forma-2", nuevo)))
        val image = editor.state.selectedPicture
        assertNotNull(image)
        assertEquals("forma-2", image.mediaId)
        assertEquals(nuevo, image.shape)
        assertEquals(2000, image.width)
    }

    @Test
    fun `una imagen que no es forma no admite estilo de forma`() {
        val editor = conForma(null)
        assertFalse(editor.commandState("imagen.figura").enabled)
        assertFalse(editor.execute("imagen.figura", CommandArgs.ShapeChange("x", ShapeSpec("OVAL", 0, null))))
        assertNull(editor.state.selectedPicture?.shape)
    }

    @Test
    fun `el grosor fuera de rango se rechaza`() {
        val result = runCatching { ShapeSpec("OVAL", 0, null, 500) }
        assertTrue(result.isFailure)
    }
}
