package com.amaranto.core.engine

import com.amaranto.core.engine.review.stopAfter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReviewStopsTest {
    private val stops = listOf(at(0, 3), at(2, 0), at(4, 5))

    @Test
    fun `salta a la siguiente y da la vuelta`() {
        assertEquals(at(2, 0), stops.stopAfter(at(0, 3), forward = true))
        assertEquals(at(0, 3), stops.stopAfter(at(4, 5), forward = true))
    }

    @Test
    fun `salta a la anterior y da la vuelta`() {
        assertEquals(at(0, 3), stops.stopAfter(at(2, 0), forward = false))
        assertEquals(at(4, 5), stops.stopAfter(at(0, 0), forward = false))
    }

    @Test
    fun `sin paradas no hay a donde ir`() {
        assertNull(emptyList<com.amaranto.core.model.position.DocPosition>().stopAfter(at(0, 0), true))
    }
}
