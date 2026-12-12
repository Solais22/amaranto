package com.amaranto.core.layout

import com.amaranto.core.model.block.VerticalAlign
import kotlin.test.Test
import kotlin.test.assertEquals

class VerticalAlignTest {

    /** Hoja de 400 × 100 unidades de contenido, con un párrafo de una sola línea de 40. */
    private fun top(align: VerticalAlign): Float {
        val layout = layoutOf(documentOf(p("hola"), setup = smallPage.copy(verticalAlign = align)))
        return layout.pages[0].fragments.filterIsInstance<TextFragment>().single().bounds.top
    }

    @Test
    fun `arriba deja el texto donde estaba`() {
        assertEquals(40f, top(VerticalAlign.TOP))
    }

    @Test
    fun `centrado reparte el espacio sobrante`() {
        // Contenido de 40 a 140: sobran 60, la mitad (30) va arriba.
        assertEquals(70f, top(VerticalAlign.CENTER))
    }

    @Test
    fun `abajo pega el texto al margen inferior`() {
        assertEquals(100f, top(VerticalAlign.BOTTOM))
    }

    @Test
    fun `el cursor sigue al texto desplazado`() {
        val layout = layoutOf(documentOf(p("hola"), setup = smallPage.copy(verticalAlign = VerticalAlign.BOTTOM)))
        val caret = layout.caret(com.amaranto.core.model.position.DocPosition(0, 0))!!
        assertEquals(100f, caret.top)
    }
}
