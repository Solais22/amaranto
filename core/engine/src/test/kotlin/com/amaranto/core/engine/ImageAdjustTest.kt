package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.model.block.TextWrap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImageAdjustTest {

    private fun conImagen(wrap: TextWrap = TextWrap.INLINE): Editor {
        val editor = editor("Hola")
        editor.select(0, 4)
        editor.execute("insertar.imagen", CommandArgs.Picture(Image("m", 2000, 1000, wrap = wrap)))
        return editor
    }

    @Test
    fun `el brillo y el contraste se guardan y se limitan a 100`() {
        val editor = conImagen()
        assertTrue(editor.execute("imagen.brilloContraste", CommandArgs.ImageAdjust(40, -25)))
        assertEquals(40, editor.state.selectedPicture?.brightness)
        assertEquals(-25, editor.state.selectedPicture?.contrast)
        editor.execute("imagen.brilloContraste", CommandArgs.ImageAdjust(500, -500))
        assertEquals(100, editor.state.selectedPicture?.brightness)
        assertEquals(-100, editor.state.selectedPicture?.contrast)
    }

    @Test
    fun `el estilo de color cambia y se puede deshacer`() {
        val editor = conImagen()
        editor.execute("imagen.tonoColor", CommandArgs.ImageToneChoice(ImageTone.SEPIA))
        assertEquals(ImageTone.SEPIA, editor.state.selectedPicture?.tone)
        editor.execute("edicion.deshacer")
        assertEquals(ImageTone.NORMAL, editor.state.selectedPicture?.tone)
    }

    @Test
    fun `mover una imagen en linea la deja flotando delante del texto`() {
        val editor = conImagen(TextWrap.INLINE)
        assertTrue(editor.commandState("imagen.mover").enabled)
        editor.execute("imagen.mover", CommandArgs.Nudge(300, -100))
        assertEquals(TextWrap.IN_FRONT, editor.state.selectedPicture?.wrap)
        assertEquals(300, editor.state.selectedPicture?.offsetX)
    }

    @Test
    fun `mover una imagen suelta suma desplazamientos y conserva su capa`() {
        val editor = conImagen(TextWrap.BEHIND)
        editor.execute("imagen.mover", CommandArgs.Nudge(300, -100))
        editor.execute("imagen.mover", CommandArgs.Nudge(300, -100))
        assertEquals(TextWrap.BEHIND, editor.state.selectedPicture?.wrap)
        assertEquals(600, editor.state.selectedPicture?.offsetX)
        assertEquals(-200, editor.state.selectedPicture?.offsetY)
    }

    @Test
    fun `traer al frente y enviar atras cambian de capa`() {
        val editor = conImagen(TextWrap.BEHIND)
        editor.execute("imagen.alFrente")
        assertEquals(TextWrap.IN_FRONT, editor.state.selectedPicture?.wrap)
        editor.execute("imagen.alFondo")
        assertEquals(TextWrap.BEHIND, editor.state.selectedPicture?.wrap)
    }

    @Test
    fun `las capas suben y bajan de una en una con limite`() {
        val editor = conImagen(TextWrap.IN_FRONT)
        editor.execute("imagen.capaArriba")
        editor.execute("imagen.capaArriba")
        editor.execute("imagen.capaAbajo")
        assertEquals(1, editor.state.selectedPicture?.layer)
        repeat(300) { editor.execute("imagen.capaAbajo") }
        assertEquals(-Image.MaxLayer, editor.state.selectedPicture?.layer)
    }

    @Test
    fun `el giro libre suma grados y da la vuelta`() {
        val editor = conImagen(TextWrap.IN_FRONT)
        editor.execute("imagen.girar", CommandArgs.Number(15))
        editor.execute("imagen.girar", CommandArgs.Number(15))
        assertEquals(30, editor.state.selectedPicture?.rotationDegrees)
        editor.execute("imagen.girar", CommandArgs.Number(-45))
        assertEquals(345, editor.state.selectedPicture?.rotationDegrees)
        editor.execute("imagen.girar", CommandArgs.Number(-345))
        assertEquals(0, editor.state.selectedPicture?.rotationDegrees)
    }

    @Test
    fun `el desplazamiento tiene un limite`() {
        val editor = conImagen(TextWrap.IN_FRONT)
        editor.execute("imagen.mover", CommandArgs.Nudge(1_000_000, -1_000_000))
        assertEquals(20000, editor.state.selectedPicture?.offsetX)
        assertEquals(-20000, editor.state.selectedPicture?.offsetY)
    }
}

class ShapeNoCropTest {
    private fun conFigura(): Editor {
        val editor = editor("Hola")
        editor.select(0, 4)
        val spec = com.amaranto.core.model.block.ShapeSpec("RECT", -65536, null, 14)
        editor.execute("insertar.imagen", CommandArgs.Picture(Image("forma-1", 2000, 1000, shape = spec)))
        return editor
    }

    @Test
    fun `una figura no admite recorte`() {
        val editor = conFigura()
        editor.execute("imagen.recortar", CommandArgs.Cropping(com.amaranto.core.model.block.Crop(0.1f, 0f, 0.2f, 0f)))
        assertEquals(com.amaranto.core.model.block.Crop(), editor.state.selectedPicture?.crop)
    }

    @Test
    fun `cambiar el tamano de una figura borra cualquier recorte previo`() {
        val editor = conFigura()
        editor.execute(
            "imagen.deformar",
            CommandArgs.ImageShape(1500, 800, com.amaranto.core.model.block.Crop(0f, 0f, 0.3f, 0.3f)),
        )
        assertEquals(1500, editor.state.selectedPicture?.width)
        assertEquals(com.amaranto.core.model.block.Crop(), editor.state.selectedPicture?.crop)
    }
}
