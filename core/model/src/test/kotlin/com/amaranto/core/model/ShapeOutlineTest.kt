package com.amaranto.core.model

import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePoint
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShapeOutlineTest {

    private val triangle = listOf(ShapePoint(0f, 1f), ShapePoint(0.5f, 0f), ShapePoint(1f, 1f))

    @Test
    fun unaSiluetaVuelveComoSeGuardoYSeEstiraAlCuadro() {
        val text = ShapeOutline.encode(listOf(triangle))!!
        val path = ShapeOutline.decode(text, 200f, 100f).single()
        assertEquals(listOf(0f, 100f, 200f), path.points.map { it.x })
        assertEquals(listOf(100f, 0f, 100f), path.points.map { it.y })
        assertTrue(path.isBody)
    }

    @Test
    fun variosTrazosYTrazosConMenosDeTresPuntos() {
        val text = ShapeOutline.encode(listOf(triangle, triangle.take(2), triangle))!!
        assertEquals(2, ShapeOutline.decode(text, 10f, 10f).size)
        assertNull(ShapeOutline.encode(listOf(triangle.take(2))))
    }

    @Test
    fun unTextoDanadoNoDaError() {
        assertTrue(ShapeOutline.decode("basura|1,2 3", 10f, 10f).isEmpty())
    }
}
