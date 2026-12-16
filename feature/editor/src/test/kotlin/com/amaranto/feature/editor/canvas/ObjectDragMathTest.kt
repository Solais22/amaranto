package com.amaranto.feature.editor.canvas

import com.amaranto.core.model.style.Alignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ObjectDragMathTest {

    @Test
    fun `dentro del recorrido el contorno sigue al dedo`() {
        assertEquals(40f, ObjectDragMath.stretch(40f, -10f, 100f, 50f), 0.001f)
        assertEquals(-10f, ObjectDragMath.stretch(-10f, -10f, 100f, 50f), 0.001f)
        assertEquals(100f, ObjectDragMath.stretch(100f, -10f, 100f, 50f), 0.001f)
    }

    @Test
    fun `pasado el borde se estira con resistencia y nunca llega al maximo`() {
        val first = ObjectDragMath.stretch(130f, -10f, 100f, 50f)
        val second = ObjectDragMath.stretch(230f, -10f, 100f, 50f)
        val far = ObjectDragMath.stretch(100_000f, -10f, 100f, 50f)
        // Más allá del borde, pero menos de lo que se movió el dedo.
        assertTrue(first > 100f && first < 130f)
        // Más dedo da más estiramiento, cada vez con menos ganancia, sin pasar de 100 + 50.
        assertTrue(second > first)
        assertTrue(second - first < 100f)
        assertTrue(far < 150f)
    }

    @Test
    fun `por el lado contrario el estiramiento es simetrico`() {
        // 30 de exceso por cada lado: 130 pasa 30 del máximo y -40 pasa 30 del mínimo.
        val up = ObjectDragMath.stretch(130f, -10f, 100f, 50f) - 100f
        val down = -10f - ObjectDragMath.stretch(-40f, -10f, 100f, 50f)
        assertEquals(up, down, 0.001f)
    }

    @Test
    fun `si el objeto es mas grande que la hoja manda el limite inferior`() {
        assertEquals(-5f, ObjectDragMath.inside(30f, -5f, -80f), 0.001f)
        assertEquals(-5f, ObjectDragMath.inside(-60f, -5f, -80f), 0.001f)
    }

    @Test
    fun `una imagen soltada cerca de un borde pasa a ese lado y en el centro queda sola`() {
        assertEquals(Alignment.START, ObjectDragMath.sideFor(0.1f, 0.4f))
        assertEquals(Alignment.START, ObjectDragMath.sideFor(0.39f, 0.4f))
        assertEquals(Alignment.CENTER, ObjectDragMath.sideFor(0.4f, 0.4f))
        assertEquals(Alignment.CENTER, ObjectDragMath.sideFor(0.5f, 0.4f))
        assertEquals(Alignment.CENTER, ObjectDragMath.sideFor(0.6f, 0.4f))
        assertEquals(Alignment.END, ObjectDragMath.sideFor(0.61f, 0.4f))
        assertEquals(Alignment.END, ObjectDragMath.sideFor(1f, 0.4f))
    }

    @Test
    fun `el tamano se reduce a lo que cabe y nunca es negativo`() {
        assertEquals(0.5f, ObjectDragMath.fitRatio(50f, 100f), 0.001f)
        assertEquals(1f, ObjectDragMath.fitRatio(200f, 100f), 0.001f)
        assertEquals(1f, ObjectDragMath.fitRatio(100f, 100f), 0.001f)
        assertEquals(0f, ObjectDragMath.fitRatio(-30f, 100f), 0.001f)
        assertEquals(1f, ObjectDragMath.fitRatio(50f, 0f), 0.001f)
    }
}
