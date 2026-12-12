package com.amaranto.core.layout

import kotlin.test.Test
import kotlin.test.assertEquals

class HyphenationRequestTest {

    /** Guarda las peticiones que recibe el medidor para ver con qué opciones se midió el cuerpo. */
    private class Spy : ParagraphMeasurer {
        val requests = ArrayList<ParagraphRequest>()
        override fun measure(request: ParagraphRequest): MeasuredParagraph {
            requests.add(request)
            return MonoMeasurer.measure(request)
        }
    }

    private fun hyphenated(on: Boolean): Set<Boolean> {
        val spy = Spy()
        LayoutEngine(spy).layout(documentOf(p("palabra"), setup = smallPage.copy(hyphenation = on)))
        return spy.requests.map { it.hyphenate }.toSet()
    }

    @Test
    fun `los guiones de la seccion llegan al medidor`() {
        assertEquals(setOf(true), hyphenated(true))
        assertEquals(setOf(false), hyphenated(false))
    }
}
