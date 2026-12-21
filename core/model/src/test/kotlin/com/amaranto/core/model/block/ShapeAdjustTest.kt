package com.amaranto.core.model.block

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShapeAdjustTest {
    @Test
    fun `solo se ajustan las esquinas de los rectángulos y las puntas de las estrellas`() {
        assertEquals(ShapeAdjust.Role.CORNER, ShapeAdjust.role(ShapeKind.ROUNDED))
        assertEquals(ShapeAdjust.Role.CORNER, ShapeAdjust.role(ShapeKind.SNIP_DIAGONAL))
        assertEquals(ShapeAdjust.Role.STAR, ShapeAdjust.role(ShapeKind.STAR))
        assertEquals(ShapeAdjust.Role.STAR, ShapeAdjust.role(ShapeKind.STAR_32))
        assertNull(ShapeAdjust.role(ShapeKind.OVAL))
        assertFalse(ShapeAdjust.has(ShapeKind.LINE))
        // El terminador del diagrama de flujo es siempre media redondez: no se ajusta.
        assertFalse(ShapeAdjust.has(ShapeKind.FLOW_TERMINATOR))
    }

    @Test
    fun `cada forma ajustable tiene un valor de partida dentro de su rango`() {
        for (kind in ShapeKind.entries.filter(ShapeAdjust::has)) {
            val range = ShapeAdjust.range(kind)
            assertTrue(ShapeAdjust.default(kind) in range, kind.name)
            assertEquals(ShapeAdjust.default(kind), ShapeAdjust.clamp(kind, ShapeAdjust.default(kind)), 0.0001f)
        }
    }

    @Test
    fun `el valor se limita al rango y se redondea al centésimo`() {
        assertEquals(0.5f, ShapeAdjust.clamp(ShapeKind.ROUNDED, 3f), 0.0001f)
        assertEquals(0f, ShapeAdjust.clamp(ShapeKind.ROUNDED, -1f), 0.0001f)
        assertEquals(0.33f, ShapeAdjust.clamp(ShapeKind.ROUNDED, 0.3333f), 0.0001f)
        assertEquals(0.95f, ShapeAdjust.clamp(ShapeKind.STAR, 2f), 0.0001f)
        assertEquals(0.1f, ShapeAdjust.clamp(ShapeKind.STAR, 0f), 0.0001f)
    }

    @Test
    fun `el valor de partida coincide con lo que dibuja la silueta sin ajuste`() {
        // El ajuste de partida debe dar exactamente la misma silueta que no pasar ajuste.
        for (kind in ShapeKind.entries.filter(ShapeAdjust::has)) {
            val plain = ShapeGeometry.outline(kind, 120f, 80f)
            val same = ShapeGeometry.outline(kind, 120f, 80f, adjust = ShapeAdjust.default(kind))
            assertEquals(plain.size, same.size, kind.name)
            for (i in plain.indices) {
                assertEquals(plain[i].points.size, same[i].points.size, kind.name)
                for (j in plain[i].points.indices) {
                    assertEquals(plain[i].points[j].x, same[i].points[j].x, 0.0001f, kind.name)
                    assertEquals(plain[i].points[j].y, same[i].points[j].y, 0.0001f, kind.name)
                }
            }
        }
    }

    @Test
    fun `el punto de una esquina cuelga del lado de arriba a la distancia de la esquina`() {
        // En 100 × 50 el lado corto mide 50: una esquina de 0,2 mide 10, o sea 0,1 del ancho.
        val left = assertNotNull(ShapeAdjust.handle(ShapeKind.ROUNDED, 0.2f, 100f, 50f))
        assertEquals(0.1f, left.x, 0.0001f)
        assertEquals(0f, left.y, 0.0001f)
        // La esquina cortada sola está arriba a la derecha: el punto se mide desde ese lado.
        val right = assertNotNull(ShapeAdjust.handle(ShapeKind.SNIP_ONE, 0.2f, 100f, 50f))
        assertEquals(0.9f, right.x, 0.0001f)
    }

    @Test
    fun `arrastrar el punto de una esquina devuelve el valor que lo dejó ahí`() {
        for (kind in listOf(ShapeKind.ROUNDED, ShapeKind.SNIP_ONE, ShapeKind.ROUND_DIAGONAL)) {
            val point = assertNotNull(ShapeAdjust.handle(kind, 0.3f, 160f, 90f))
            assertEquals(0.3f, ShapeAdjust.valueAt(kind, point.x, point.y, 160f, 90f), 0.011f, kind.name)
        }
        // Más allá del medio lado corto el valor se queda en el tope.
        assertEquals(0.5f, ShapeAdjust.valueAt(ShapeKind.ROUNDED, 0.9f, 0f, 100f, 50f), 0.0001f)
        assertEquals(0f, ShapeAdjust.valueAt(ShapeKind.ROUNDED, -0.3f, 0f, 100f, 50f), 0.0001f)
    }

    @Test
    fun `el punto de una estrella cae justo en su primer vértice de dentro`() {
        for (kind in ShapeKind.entries.filter { ShapeAdjust.role(it) == ShapeAdjust.Role.STAR }) {
            val value = ShapeAdjust.default(kind)
            val point = assertNotNull(ShapeAdjust.handle(kind, value, 100f, 100f), kind.name)
            val body = ShapeGeometry.outline(kind, 100f, 100f).first { it.isBody }.points
            // El vértice 1 de la silueta es el primero de dentro.
            val inner = body[1]
            assertEquals(inner.x / 100f, point.x, 0.0005f, kind.name)
            assertEquals(inner.y / 100f, point.y, 0.0005f, kind.name)
        }
    }

    @Test
    fun `arrastrar el punto de una estrella devuelve su profundidad`() {
        val point = assertNotNull(ShapeAdjust.handle(ShapeKind.STAR, 0.6f, 100f, 100f))
        assertEquals(0.6f, ShapeAdjust.valueAt(ShapeKind.STAR, point.x, point.y, 100f, 100f), 0.011f)
        // En un cuadro alargado el valor sigue contando respecto al centro y a los bordes.
        val wide = assertNotNull(ShapeAdjust.handle(ShapeKind.STAR_6, 0.5f, 200f, 100f))
        assertEquals(0.5f, ShapeAdjust.valueAt(ShapeKind.STAR_6, wide.x, wide.y, 200f, 100f), 0.011f)
    }

    @Test
    fun `una estrella más honda tiene las puntas más pegadas al centro`() {
        fun innerReach(adjust: Float): Float {
            val body = ShapeGeometry.outline(ShapeKind.STAR, 100f, 100f, adjust = adjust).first { it.isBody }.points
            val inner = body[1]
            val dx = inner.x - 50f
            val dy = inner.y - 50f
            return kotlin.math.sqrt(dx * dx + dy * dy)
        }
        assertTrue(innerReach(0.3f) < innerReach(0.7f))
        assertEquals(15f, innerReach(0.3f), 0.01f)
    }

    @Test
    fun `una esquina mayor recorta más superficie`() {
        val small = ShapeMeasures.size(ShapeKind.ROUNDED, 10.0, 6.0, adjust = 0.1f)
        val big = ShapeMeasures.size(ShapeKind.ROUNDED, 10.0, 6.0, adjust = 0.5f)
        assertTrue(big.area < small.area)
        // Con el valor máximo la esquina es media altura: el rectángulo queda con extremos de media circunferencia.
        assertEquals(60.0 - (3.0 * 3.0) * (4.0 - Math.PI), big.area, 0.2)
    }

    @Test
    fun `el rectángulo redondeado de siempre parte de sus noventa píxeles de diseño`() {
        val spec = ShapeSpec("ROUNDED", 0, null)
        // Con un píxel de diseño de 1 unidad, en 400 × 300 la esquina de 90 es 0,3 del lado corto.
        assertEquals(0.3f, ShapeAdjust.effective(spec, 400f, 300f, 1f), 0.0001f)
        // En un cuadro pequeño la esquina no pasa de la mitad del lado.
        assertEquals(0.5f, ShapeAdjust.effective(spec, 100f, 100f, 1f), 0.0001f)
        // Un ajuste guardado manda.
        assertEquals(0.12f, ShapeAdjust.effective(spec.copy(adjust = 0.12f), 400f, 300f, 1f), 0.0001f)
        // Otra forma usa su valor de partida.
        assertEquals(0.42f, ShapeAdjust.effective(ShapeSpec("STAR", 0, null), 100f, 100f, 1f), 0.0001f)
    }

    @Test
    fun `una forma sin ajuste no tiene punto`() {
        assertNull(ShapeAdjust.handle(ShapeKind.OVAL, 0.5f, 100f, 100f))
        assertNull(ShapeAdjust.handle(ShapeKind.ROUNDED, 0.2f, 0f, 100f))
    }

    @Test
    fun `el marco, el bisel, el anillo, el arco, el cubo y la esquina doblada ajustan su grosor`() {
        for (kind in listOf(ShapeKind.FRAME, ShapeKind.BEVEL, ShapeKind.DONUT, ShapeKind.BLOCK_ARC, ShapeKind.CUBE, ShapeKind.FOLDED_CORNER)) {
            assertEquals(ShapeAdjust.Role.DEPTH, ShapeAdjust.role(kind), kind.name)
            val point = assertNotNull(ShapeAdjust.handle(kind, 0.2f, 200f, 100f), kind.name)
            // El punto vuelve al mismo valor al arrastrarlo hasta donde está.
            assertEquals(0.2f, ShapeAdjust.valueAt(kind, point.x, point.y, 200f, 100f), 0.011f, kind.name)
        }
    }

    @Test
    fun `un grosor más grande hace el hueco del marco más pequeño`() {
        fun innerWidth(adjust: Float): Float {
            val paths = ShapeGeometry.outline(ShapeKind.FRAME, 100f, 100f, adjust = adjust)
            val inner = paths.last().points
            return inner.maxOf { it.x } - inner.minOf { it.x }
        }
        assertTrue(innerWidth(0.3f) < innerWidth(0.1f))
    }
}
