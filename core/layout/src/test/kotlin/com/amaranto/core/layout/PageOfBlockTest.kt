package com.amaranto.core.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageOfBlockTest {

    @Test
    fun `cada bloque esta en la pagina donde empieza`() {
        // Dos líneas por página: un párrafo por página.
        val layout = layoutOf(documentOf(p("uno"), p("dos"), p("tres"), p("cuatro")))
        val pages = (0..3).map { layout.pageOfBlock(it) }
        assertEquals(pages.sortedBy { it }, pages)
        assertEquals(0, pages.first())
        assertNull(layout.pageOfBlock(99))
    }

    @Test
    fun `un parrafo partido cuenta en la pagina de su primera linea`() {
        val largo = p("uno dos tres cuatro cinco seis siete ocho nueve diez once doce")
        val layout = layoutOf(documentOf(largo, p("fin")))
        assertEquals(0, layout.pageOfBlock(0))
        assertEquals(layout.pages.size - 1, layout.pageOfBlock(1))
    }
}
