package com.amaranto.core.model.block

import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShapeGeometryTest {
    @Test
    fun `todas las formas tienen silueta dentro de su cuadro`() {
        for (kind in ShapeKind.entries) {
            val paths = ShapeGeometry.outline(kind, 100f, 60f)
            assertTrue(paths.isNotEmpty(), "${kind.name} sin trazos")
            for (path in paths) {
                assertTrue(path.points.size >= 2, "${kind.name} con un trazo de un punto")
                for (p in path.points) {
                    assertTrue(p.x.isFinite() && p.y.isFinite(), "${kind.name} con un punto inválido")
                    assertTrue(p.x in -0.01f..100.01f && p.y in -0.01f..60.01f, "${kind.name} se sale: $p")
                }
            }
        }
    }

    @Test
    fun `las formas con relleno tienen cuerpo y las líneas no`() {
        for (kind in ShapeKind.entries) {
            val bodies = ShapeGeometry.outline(kind, 100f, 60f).count { it.isBody }
            if (kind.isLine) assertEquals(0, bodies, kind.name) else assertTrue(bodies >= 1, kind.name)
        }
    }

    @Test
    fun `los nombres antiguos de las formas se conservan`() {
        val old = listOf("RECTANGLE", "ROUNDED", "OVAL", "TRIANGLE", "LINE", "ARROW", "DOUBLE_ARROW", "DIAMOND", "PENTAGON", "HEXAGON", "STAR", "CROSS")
        for (name in old) assertEquals(name, ShapeKind.named(name).name)
        assertEquals(ShapeKind.RECTANGLE, ShapeKind.named("FORMA_DEL_FUTURO"))
    }

    @Test
    fun `hay formas en todas las categorías y muchas en total`() {
        for (category in ShapeCategory.entries) assertTrue(ShapeKind.inCategory(category).isNotEmpty(), category.name)
        assertTrue(ShapeKind.entries.size >= 90, "${ShapeKind.entries.size}")
    }

    @Test
    fun `las flechas de línea dibujan su punta`() {
        val withHead = ShapeGeometry.outline(ShapeKind.ARROW, 100f, 10f, head = 5f)
        val without = ShapeGeometry.outline(ShapeKind.ARROW, 100f, 10f)
        assertEquals(without.size + 1, withHead.size)
        assertEquals(3, ShapeGeometry.outline(ShapeKind.DOUBLE_ARROW, 100f, 10f, head = 5f).size)
    }

    @Test
    fun `el círculo de 4 cm mide lo que dice la geometría`() {
        val size = ShapeMeasures.size(ShapeKind.CIRCLE, 4.0, 4.0)
        assertEquals(4 * PI, size.perimeter, 1e-9)
        assertEquals(4 * PI, size.area, 1e-9)
    }

    @Test
    fun `un rectángulo y un marco se miden bien`() {
        val rect = ShapeMeasures.size(ShapeKind.RECTANGLE, 5.0, 3.0)
        assertEquals(16.0, rect.perimeter, 1e-4)
        assertEquals(15.0, rect.area, 1e-4)
        // Marco de 4 × 4: el hueco mide (4 - 2×0,15×4)² = 2,8².
        val frame = ShapeMeasures.size(ShapeKind.FRAME, 4.0, 4.0)
        assertEquals(16.0 - 2.8 * 2.8, frame.area, 1e-3)
    }

    @Test
    fun `un polígono regular y un óvalo dan áreas razonables`() {
        val hexagon = ShapeMeasures.size(ShapeKind.HEXAGON, 4.0, 4.0)
        // Hexágono regular de radio 2 cm.
        assertEquals(3.0 * Math.sqrt(3.0) / 2 * 4.0, hexagon.area, 1e-3)
        val oval = ShapeMeasures.size(ShapeKind.OVAL, 6.0, 4.0)
        assertEquals(PI * 3 * 2, oval.area, 1e-9)
        assertTrue(abs(oval.perimeter - 15.865) < 0.01)
    }

    @Test
    fun `las líneas miden su largo y no tienen área`() {
        val line = ShapeMeasures.size(ShapeKind.LINE, 6.0, 1.0)
        assertEquals(6.0, line.perimeter, 1e-4)
        assertEquals(0.0, line.area, 0.0)
    }

    @Test
    fun `la descripción cambia según la forma`() {
        val twips = { cm: Double -> (cm * 1440 / 2.54).toInt() }
        val circle = ShapeMeasures.describe(ShapeKind.CIRCLE, twips(4.0), twips(4.0))
        assertEquals("Diámetro", circle[0].label)
        assertEquals("4 cm", circle[0].value)
        assertEquals("12,57 cm", circle.first { it.label == "Circunferencia" }.value)
        assertEquals("Lado", ShapeMeasures.describe(ShapeKind.SQUARE, twips(3.0), twips(3.0))[0].label)
        assertEquals("Eje horizontal", ShapeMeasures.describe(ShapeKind.OVAL, twips(6.0), twips(4.0))[0].label)
        assertEquals("Diámetro", ShapeMeasures.describe(ShapeKind.OVAL, twips(4.0), twips(4.0))[0].label)
    }

    @Test
    fun `el tamaño de nacimiento respeta las proporciones y el ancho pedido`() {
        val (w, h) = ShapeMeasures.startingSize(ShapeKind.CIRCLE, 4.0)
        assertTrue(abs(w - h) <= 1)
        assertTrue(abs(w - 2268) <= 1)
        val (w2, h2) = ShapeMeasures.startingSize(ShapeKind.RECTANGLE, null)
        assertTrue(abs(w2.toDouble() / h2 - 5.0 / 3.5) < 0.01)
    }
}
