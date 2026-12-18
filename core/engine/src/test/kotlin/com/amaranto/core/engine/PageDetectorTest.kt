package com.amaranto.core.engine

import com.amaranto.core.engine.insert.PageDetector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PageDetectorTest {
    private fun scene(width: Int, height: Int, paper: IntRange, paperY: IntRange): IntArray =
        IntArray(width * height) { i -> if (i % width in paper && i / width in paperY) 220 else 30 }

    @Test
    fun `encuentra una hoja clara sobre un fondo oscuro`() {
        val crop = assertNotNull(PageDetector.find(scene(100, 100, 20..79, 10..89), 100, 100))
        assertEquals(0.2f, crop.left, 0.02f)
        assertEquals(0.2f, crop.right, 0.02f)
        assertEquals(0.1f, crop.top, 0.02f)
        assertEquals(0.1f, crop.bottom, 0.02f)
    }

    @Test
    fun `si todo es hoja no recorta nada`() {
        assertNull(PageDetector.find(IntArray(100 * 100) { 220 }, 100, 100))
    }

    @Test
    fun `una mancha pequena no es una hoja`() {
        assertNull(PageDetector.find(scene(100, 100, 45..55, 45..55), 100, 100))
    }

    @Test
    fun `una foto diminuta se rechaza`() {
        assertNull(PageDetector.find(IntArray(16) { 200 }, 4, 4))
    }
}
