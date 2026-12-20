package com.amaranto.core.model.block

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShapePaintTest {
    @Test
    fun `el degradado a 0 grados va de izquierda a derecha`() {
        val line = ShapePaint.gradientLine(0, 200f, 100f)
        assertEquals(0f, line[0], 0.01f)
        assertEquals(50f, line[1], 0.01f)
        assertEquals(200f, line[2], 0.01f)
        assertEquals(50f, line[3], 0.01f)
    }

    @Test
    fun `el degradado a 90 grados va de arriba abajo`() {
        val line = ShapePaint.gradientLine(90, 200f, 100f)
        assertEquals(100f, line[0], 0.01f)
        assertEquals(0f, line[1], 0.01f)
        assertEquals(100f, line[2], 0.01f)
        assertEquals(100f, line[3], 0.01f)
    }

    @Test
    fun `el degradado en diagonal toca las esquinas opuestas de un cuadrado`() {
        val line = ShapePaint.gradientLine(45, 100f, 100f)
        assertEquals(0f, line[0], 0.01f)
        assertEquals(0f, line[1], 0.01f)
        assertEquals(100f, line[2], 0.01f)
        assertEquals(100f, line[3], 0.01f)
    }

    @Test
    fun `el texto se escribe en blanco sobre fondos oscuros y en negro sobre claros`() {
        assertEquals(ShapePaint.White, ShapePaint.readableOn(0xFF1A237E.toInt()))
        assertEquals(ShapePaint.Black, ShapePaint.readableOn(0xFFFFE082.toInt()))
        // Sin relleno se ve sobre la hoja blanca.
        assertEquals(ShapePaint.Black, ShapePaint.readableOn(null))
        // Un relleno muy translúcido deja ver la hoja.
        assertEquals(ShapePaint.Black, ShapePaint.readableOn(0x10000000))
        // Un degradado de blanco a gris cuenta por su color medio.
        assertEquals(ShapePaint.Black, ShapePaint.readableOn(0xFFFFFFFF.toInt(), 0xFF808080.toInt()))
    }

    @Test
    fun `el color del texto propio manda sobre el automático`() {
        val spec = ShapeSpec("OVAL", 0, 0xFF000000.toInt(), labelColor = 0xFFFF0000.toInt())
        assertEquals(0xFFFF0000.toInt(), ShapePaint.labelColor(spec))
        assertEquals(ShapePaint.White, ShapePaint.labelColor(spec.copy(labelColor = null)))
    }

    @Test
    fun `una forma valida sus degradados y su texto`() {
        assertFailsWith<IllegalArgumentException> { ShapeSpec("OVAL", 0, null, gradientAngle = 360) }
        assertFailsWith<IllegalArgumentException> { ShapeSpec("OVAL", 0, null, label = "x".repeat(ShapeSpec.MaxLabel + 1)) }
        assertTrue(ShapeSpec("OVAL", 0, 1, fillEnd = 2).isGradient)
        assertFalse(ShapeSpec("OVAL", 0, null, fillEnd = 2).isGradient)
    }

    @Test
    fun `el texto se encoge para caber y nunca baja del mínimo`() {
        val short = ShapePaint.fitTextSize("Hola", 400f, 100f, 6f)
        val long = ShapePaint.fitTextSize("Un texto bastante más largo que el anterior", 400f, 100f, 6f)
        assertTrue(long < short)
        assertEquals(6f, ShapePaint.fitTextSize("x".repeat(500), 40f, 10f, 6f))
        val twoLines = ShapePaint.fitTextSize("a\nb\nc\nd", 400f, 100f, 6f)
        assertTrue(twoLines <= 100f / (4 * 1.2f) + 0.01f)
    }

    @Test
    fun `hay degradados predefinidos y cada forma tiene un cuadro para su texto`() {
        assertTrue(ShapePaint.Presets.size >= 6)
        for (kind in ShapeKind.entries) {
            val box = ShapePaint.textBox(kind)
            assertTrue(box[0] < box[2] && box[1] < box[3] && box.all { it in 0f..1f }, kind.name)
        }
    }
}
