package com.amaranto.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OutlineNavigationTest {
    private val headings = listOf(
        Heading(0, "Uno", at(1, 0)),
        Heading(1, "Uno punto uno", at(4, 0)),
        Heading(0, "Dos", at(7, 0)),
    )

    @Test
    fun `el titulo vigente es el ultimo que empezo`() {
        assertEquals(-1, Outline.indexAt(headings, 0))
        assertEquals(0, Outline.indexAt(headings, 1))
        assertEquals(0, Outline.indexAt(headings, 3))
        assertEquals(1, Outline.indexAt(headings, 4))
        assertEquals(2, Outline.indexAt(headings, 99))
        assertEquals(-1, Outline.indexAt(emptyList(), 5))
    }

    @Test
    fun `siguiente y anterior se mueven entre titulos`() {
        assertEquals("Uno", Outline.next(headings, 0)?.text)
        assertEquals("Dos", Outline.next(headings, 4)?.text)
        assertNull(Outline.next(headings, 7))
        assertNull(Outline.previous(headings, 1))
        assertEquals("Uno", Outline.previous(headings, 2)?.text)
        // Estando dentro de un título, el anterior es el que va antes de ese.
        assertEquals("Uno", Outline.previous(headings, 4)?.text)
        assertEquals("Dos", Outline.previous(headings, 50)?.text)
    }

    @Test
    fun `el tiempo de lectura se redondea hacia arriba`() {
        assertEquals(0, ReadingTime.minutes(0))
        assertEquals(1, ReadingTime.minutes(1))
        assertEquals(1, ReadingTime.minutes(200))
        assertEquals(2, ReadingTime.minutes(201))
        assertEquals(5, ReadingTime.minutes(1000))
    }
}
