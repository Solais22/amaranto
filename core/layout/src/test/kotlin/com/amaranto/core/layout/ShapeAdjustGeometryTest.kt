package com.amaranto.core.layout

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShapeAdjustGeometryTest {
    private fun shape(kind: String, rotation: Int = 0, strokeWidth: Int = 0, shadow: Boolean = false, adjust: Float? = null) =
        Image("m", 2000, 1000, rotationDegrees = rotation, shape = ShapeSpec(kind, 0, null, strokeWidth = strokeWidth, shadow = shadow, adjust = adjust))

    private val bounds = LayoutRect(100f, 200f, 300f, 300f)
    private val unit = 1f

    @Test
    fun `solo las formas con punto amarillo se ajustan`() {
        assertTrue(ShapeAdjustGeometry.adjustable(shape("ROUNDED")))
        assertTrue(ShapeAdjustGeometry.adjustable(shape("STAR_6")))
        assertFalse(ShapeAdjustGeometry.adjustable(shape("OVAL")))
        assertFalse(ShapeAdjustGeometry.adjustable(Image("m", 10, 10)))
        assertNull(ShapeAdjustGeometry.handle(Image("m", 10, 10), bounds, unit, 0.2f))
        assertNull(ShapeAdjustGeometry.valueAt(shape("OVAL"), bounds, unit, 150f, 250f))
    }

    @Test
    fun `el punto de una esquina está sobre el lado de arriba, dentro del contorno`() {
        // Sin contorno el margen es (2 + 2) = 4; el cuadro interior mide 192 × 92 y empieza en (104, 204).
        val point = assertNotNull(ShapeAdjustGeometry.handle(shape("ROUNDED"), bounds, unit, 0.2f))
        assertEquals(204f, point.y, 0.001f)
        // Esquina de 0,2 del lado corto (92): 18,4, medidos desde el borde interior.
        assertEquals(104f + 18.4f, point.x, 0.001f)
    }

    @Test
    fun `el contorno y la sombra empujan el punto hacia dentro`() {
        val plain = assertNotNull(ShapeAdjustGeometry.handle(shape("ROUNDED"), bounds, unit, 0.2f))
        val thick = assertNotNull(ShapeAdjustGeometry.handle(shape("ROUNDED", strokeWidth = 20), bounds, unit, 0.2f))
        val shadowed = assertNotNull(ShapeAdjustGeometry.handle(shape("ROUNDED", shadow = true), bounds, unit, 0.2f))
        assertTrue(thick.y > plain.y)
        assertTrue(shadowed.y > plain.y)
    }

    @Test
    fun `soltar el dedo en el punto da el mismo ajuste`() {
        for (kind in listOf("ROUNDED", "SNIP_ONE", "ROUND_TOP", "STAR", "STAR_8")) {
            for (rotation in listOf(0, 30, 90, 180, 270)) {
                val image = shape(kind, rotation, strokeWidth = 14, shadow = rotation == 30)
                val point = assertNotNull(ShapeAdjustGeometry.handle(image, bounds, unit, 0.31f), "$kind $rotation")
                val back = assertNotNull(ShapeAdjustGeometry.valueAt(image, bounds, unit, point.x, point.y), "$kind $rotation")
                assertEquals(0.31f, back, 0.011f, "$kind $rotation")
            }
        }
    }

    @Test
    fun `un cuarto de vuelta lleva el punto al otro lado de la figura`() {
        // Sin girar el punto está en el lado de arriba; con un cuarto de vuelta, a la derecha del hueco.
        val upright = assertNotNull(ShapeAdjustGeometry.handle(shape("ROUNDED"), bounds, unit, 0.2f))
        val turned = assertNotNull(ShapeAdjustGeometry.handle(shape("ROUNDED", rotation = 90), bounds, unit, 0.2f))
        val centerX = (bounds.left + bounds.right) / 2f
        assertTrue(upright.x < centerX)
        assertTrue(turned.x > centerX)
        // Y queda dentro del cuadro de la figura.
        assertTrue(turned.x in bounds.left..bounds.right)
        assertTrue(turned.y in bounds.top..bounds.bottom)
    }

    @Test
    fun `sin ajuste guardado el rectángulo redondeado parte de sus noventa píxeles de diseño`() {
        val value = assertNotNull(ShapeAdjustGeometry.valueOf(shape("ROUNDED"), bounds, unit))
        // El lado corto interior mide 92 y 90 píxeles de diseño no caben: se queda en la mitad del lado.
        assertEquals(0.5f, value, 0.0001f)
        val saved = assertNotNull(ShapeAdjustGeometry.valueOf(shape("ROUNDED", adjust = 0.25f), bounds, unit))
        assertEquals(0.25f, saved, 0.0001f)
        assertEquals(0.42f, assertNotNull(ShapeAdjustGeometry.valueOf(shape("STAR"), bounds, unit)), 0.0001f)
    }

    @Test
    fun `una figura sin sitio para dibujarse no tiene punto`() {
        val tiny = LayoutRect(0f, 0f, 6f, 6f)
        assertNull(ShapeAdjustGeometry.handle(shape("ROUNDED"), tiny, unit, 0.2f))
        assertNull(ShapeAdjustGeometry.valueAt(shape("ROUNDED"), tiny, unit, 3f, 3f))
        assertNull(ShapeAdjustGeometry.valueOf(shape("ROUNDED"), tiny, unit))
    }
}
