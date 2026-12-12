package com.amaranto.core.layout

import com.amaranto.core.model.style.ParagraphProperties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DropCapTest {

    @Test
    fun `el tamano de la capital cubre las lineas pedidas`() {
        // Con 3 líneas de 48 y letra de 40: 2 saltos de línea más una mayúscula del cuerpo.
        val size = DropCap.letterSize(bodySize = 40f, lineHeight = 48f, lines = 3)
        assertEquals((2 * 48f + 0.7f * 40f) / 0.7f, size, 0.001f)
        // Una mayúscula de ese tamaño mide justo lo que va de la parte alta de la primera línea a la base de la tercera.
        assertEquals(2 * 48f + 0.7f * 40f, size * DropCap.CapHeightRatio, 0.001f)
    }

    @Test
    fun `mas lineas piden una letra mas grande`() {
        assertTrue(DropCap.letterSize(40f, 48f, 4) > DropCap.letterSize(40f, 48f, 2))
    }

    @Test
    fun `solo una letra o un numero admite capital`() {
        assertTrue(DropCap.eligible("Hola"))
        assertTrue(DropCap.eligible("Ñandú"))
        assertTrue(DropCap.eligible("1984"))
        assertFalse(DropCap.eligible(""))
        assertFalse(DropCap.eligible("¿Qué?"))
        assertFalse(DropCap.eligible(" hola"))
    }

    @Test
    fun `la peticion de maquetacion lleva las lineas de la capital`() {
        val seen = ArrayList<Int>()
        val spy = object : ParagraphMeasurer {
            override fun measure(request: ParagraphRequest): MeasuredParagraph {
                seen.add(request.dropCapLines)
                return MonoMeasurer.measure(request)
            }
        }
        LayoutEngine(spy).layout(documentOf(p("Hola", ParagraphProperties(dropCap = 3)), p("Otro")))
        assertEquals(listOf(3, 0), seen)
    }
}
