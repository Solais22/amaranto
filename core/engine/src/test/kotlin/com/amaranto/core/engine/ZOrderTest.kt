package com.amaranto.core.engine

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextWrap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** El orden de apilado funciona como en Word y LibreOffice: una sola pila con el texto en medio. */
class ZOrderTest {

    private fun picture(wrap: TextWrap, layer: Int = 0) = Image("m", 2000, 1000, wrap = wrap, layer = layer)

    /** Un párrafo y tres imágenes; queda seleccionada la que se indica (0, 1 o 2). */
    private fun editorWith(selected: Int, vararg images: Image): Editor {
        val editor = editorOf(paragraph("Hola"), *images)
        editor.select(at(1 + selected, 0), at(1 + selected, 1))
        return editor
    }

    private fun Editor.pictures() = state.document.blocks.filterIsInstance<Image>()

    /** Imágenes de abajo arriba: primero las de detrás del texto y luego las de delante. */
    private fun Editor.stack(): List<Int> = pictures().withIndex()
        .filter { it.value.wrap == TextWrap.BEHIND || it.value.wrap == TextWrap.IN_FRONT }
        .sortedWith(compareBy({ it.value.wrap != TextWrap.BEHIND }, { it.value.layer }, { it.index }))
        .map { it.index }

    @Test
    fun `enviar atras pasa por debajo de las que estan delante del texto y del texto`() {
        // El cuadrado (0) está delante del texto; la nueva (1) se envía atrás: queda debajo de todo.
        val editor = editorWith(1, picture(TextWrap.IN_FRONT), picture(TextWrap.IN_FRONT))
        editor.execute("imagen.alFondo")
        assertEquals(TextWrap.BEHIND, editor.pictures()[1].wrap)
        assertEquals(listOf(1, 0), editor.stack())
    }

    @Test
    fun `bajar una capa baja un solo escalon entre las que estan delante`() {
        val editor = editorWith(1, picture(TextWrap.IN_FRONT), picture(TextWrap.IN_FRONT))
        assertEquals(listOf(0, 1), editor.stack())
        editor.execute("imagen.capaAbajo")
        assertEquals(listOf(1, 0), editor.stack())
        assertEquals(TextWrap.IN_FRONT, editor.pictures()[1].wrap)
    }

    @Test
    fun `bajar una capa desde la de abajo de las de delante la pasa detras del texto`() {
        val editor = editorWith(0, picture(TextWrap.IN_FRONT), picture(TextWrap.IN_FRONT))
        editor.execute("imagen.capaAbajo")
        assertEquals(TextWrap.BEHIND, editor.pictures()[0].wrap)
        assertEquals(TextWrap.IN_FRONT, editor.pictures()[1].wrap)
    }

    @Test
    fun `subir una capa desde la de arriba de las de detras la pasa delante del texto`() {
        val editor = editorWith(1, picture(TextWrap.BEHIND), picture(TextWrap.BEHIND))
        editor.execute("imagen.capaArriba")
        assertEquals(TextWrap.IN_FRONT, editor.pictures()[1].wrap)
        assertEquals(TextWrap.BEHIND, editor.pictures()[0].wrap)
    }

    @Test
    fun `traer al frente deja la imagen encima de todas`() {
        val editor = editorWith(0, picture(TextWrap.IN_FRONT), picture(TextWrap.IN_FRONT, layer = 5), picture(TextWrap.BEHIND))
        editor.execute("imagen.alFrente")
        assertEquals(0, editor.stack().last())
        assertEquals(TextWrap.IN_FRONT, editor.pictures()[0].wrap)
    }

    @Test
    fun `en los extremos subir o bajar no cambia nada`() {
        val editor = editorWith(0, picture(TextWrap.IN_FRONT))
        assertFalse(editor.execute("imagen.capaArriba"))
        val behind = editorWith(0, picture(TextWrap.BEHIND))
        assertFalse(behind.execute("imagen.capaAbajo"))
    }

    @Test
    fun `una imagen en linea no se apila con un solo escalon pero si va al frente`() {
        val editor = editorWith(0, picture(TextWrap.INLINE), picture(TextWrap.IN_FRONT))
        assertFalse(editor.execute("imagen.capaArriba"))
        editor.execute("imagen.alFrente")
        assertEquals(TextWrap.IN_FRONT, editor.pictures()[0].wrap)
        assertEquals(listOf(1, 0), editor.stack())
    }

    @Test
    fun `las imagenes de una celda entran en la misma pila`() {
        val cellImage = picture(TextWrap.IN_FRONT)
        val table = Table(listOf(2000), listOf(TableRow(listOf(TableCell(listOf(paragraph("a"), cellImage))))))
        val editor = editorOf(paragraph("Hola"), table, picture(TextWrap.IN_FRONT))
        editor.select(at(2, 0), at(2, 1))
        editor.execute("imagen.alFondo")
        assertEquals(TextWrap.BEHIND, editor.pictures().single().wrap)
        val inCell = ((editor.state.document.block(1) as Table).cell(0, 0).blocks[1]) as Image
        assertEquals(TextWrap.IN_FRONT, inCell.wrap)
    }
}
