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

    @Test
    fun `un degradado reparte sus colores del primero al último`() {
        val spec = ShapeSpec("OVAL", 0, 1, fillEnd = 4, middle = listOf(2, 3))
        assertEquals(listOf(1, 2, 3, 4), spec.gradientColors)
        assertEquals(emptyList(), ShapeSpec("OVAL", 0, 1).gradientColors)
        assertEquals(emptyList(), ShapeSpec("OVAL", 0, null, fillEnd = 4).gradientColors)
    }

    @Test
    fun `un degradado admite como mucho tres colores intermedios`() {
        assertFailsWith<IllegalArgumentException> { ShapeSpec("OVAL", 0, 1, fillEnd = 5, middle = listOf(1, 2, 3, 4)) }
        assertEquals(3, ShapeSpec("OVAL", 0, 1, fillEnd = 5, middle = listOf(1, 2, 3)).middle.size)
    }

    @Test
    fun `el ajuste de la forma va de 0 a 1`() {
        assertFailsWith<IllegalArgumentException> { ShapeSpec("ROUNDED", 0, null, adjust = 1.2f) }
        assertFailsWith<IllegalArgumentException> { ShapeSpec("ROUNDED", 0, null, adjust = -0.1f) }
    }

    @Test
    fun `invertir un degradado cambia los extremos y da la vuelta a los intermedios`() {
        val spec = ShapeSpec("OVAL", 0, 1, fillEnd = 4, middle = listOf(2, 3))
        val back = ShapePaint.reversed(spec)
        assertEquals(listOf(4, 3, 2, 1), back.gradientColors)
        assertEquals(spec, ShapePaint.reversed(back))
        // Un relleno liso no se toca.
        val plain = ShapeSpec("OVAL", 0, 1)
        assertEquals(plain, ShapePaint.reversed(plain))
    }

    @Test
    fun `el ángulo gira de quince en quince y da la vuelta`() {
        assertEquals(105, ShapePaint.turned(90, 15))
        assertEquals(0, ShapePaint.turned(345, 15))
        assertEquals(345, ShapePaint.turned(0, -15))
        assertEquals(0, ShapePaint.turned(0, 360))
    }

    @Test
    fun `el color medio promedia todos los canales`() {
        // Los canales se promedian con división entera: (0 + 255) / 2 = 127.
        assertEquals(0xFF7F7F7F.toInt(), ShapePaint.averageColor(listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())))
        assertEquals(0xFF0A0A0A.toInt(), ShapePaint.averageColor(listOf(0xFF0A0A0A.toInt())))
        assertEquals(0, ShapePaint.averageColor(emptyList()))
    }

    @Test
    fun `el texto sobre un degradado de tres colores cuenta por el color medio`() {
        val dark = ShapeSpec("OVAL", 0, 0xFF000033.toInt(), fillEnd = 0xFF330000.toInt(), middle = listOf(0xFF003300.toInt()))
        assertEquals(ShapePaint.White, ShapePaint.labelColor(dark))
        val light = ShapeSpec("OVAL", 0, 0xFFFFFFFF.toInt(), fillEnd = 0xFFEEEEEE.toInt(), middle = listOf(0xFFDDDDDD.toInt()))
        assertEquals(ShapePaint.Black, ShapePaint.labelColor(light))
    }

    @Test
    fun `un degradado radial se aplasta hasta llegar a los bordes de un cuadro ancho o alto`() {
        assertEquals(0.5f, ShapePaint.radialScaleY(200f, 100f), 0.0001f)
        assertEquals(2f, ShapePaint.radialScaleY(100f, 200f), 0.0001f)
        assertEquals(1f, ShapePaint.radialScaleY(0f, 100f))
    }

    @Test
    fun `los degradados nuevos son de varios colores y los radiales están marcados`() {
        val rainbow = ShapePaint.Presets.first { it.label == "Arcoíris" }
        assertEquals(2, rainbow.middle.size)
        assertTrue(ShapePaint.Presets.any { it.radial })
        assertTrue(ShapePaint.Presets.size >= 14)
        // Cada preset cabe en una forma sin que el modelo lo rechace y no repite nombre.
        for (preset in ShapePaint.Presets) {
            val spec = ShapeSpec("OVAL", 0, preset.start, fillEnd = preset.end, middle = preset.middle, radial = preset.radial, gradientAngle = preset.angle)
            assertTrue(spec.isGradient, preset.label)
        }
        assertEquals(ShapePaint.Presets.size, ShapePaint.Presets.map { it.label }.toSet().size)
    }

    @Test
    fun `el cuadro de una forma pierde el contorno y la sombra`() {
        val plain = ShapeSpec("RECTANGLE", 0, null, strokeWidth = 14)
        assertEquals((7f + 2f) * 2f, ShapePaint.inset(plain, 2f), 0.0001f)
        // Sin contorno queda un margen mínimo para que el borde no se corte.
        assertEquals((2f + 2f) * 2f, ShapePaint.inset(plain.copy(strokeWidth = 0), 2f), 0.0001f)
        assertEquals((7f + 2f + ShapePaint.ShadowReach) * 2f, ShapePaint.inset(plain.copy(shadow = true), 2f), 0.0001f)
    }
}
