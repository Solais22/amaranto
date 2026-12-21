package com.amaranto.core.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CellCornersTest {
    @Test
    fun `sin radio ninguna esquina se redondea`() {
        assertFalse(CellCorners.of(0f, 0, 3, 0, 2).isRound)
    }

    @Test
    fun `solo las esquinas de fuera de la tabla se redondean`() {
        // Tabla de 3 filas y 2 columnas.
        assertEquals(CellCorners(topStart = 10f), CellCorners.of(10f, 0, 3, 0, 2))
        assertEquals(CellCorners(topEnd = 10f), CellCorners.of(10f, 0, 3, 1, 2))
        assertEquals(CellCorners(bottomStart = 10f), CellCorners.of(10f, 2, 3, 0, 2))
        assertEquals(CellCorners(bottomEnd = 10f), CellCorners.of(10f, 2, 3, 1, 2))
        assertFalse(CellCorners.of(10f, 1, 3, 0, 2).isRound)
    }

    @Test
    fun `una tabla de una celda redondea las cuatro`() {
        assertEquals(CellCorners(10f, 10f, 10f, 10f), CellCorners.of(10f, 0, 1, 0, 1))
    }

    @Test
    fun `el radio no pasa de la mitad del lado corto`() {
        val fitted = CellCorners(50f, 50f, 50f, 50f).fitted(200f, 30f)
        assertEquals(15f, fitted.topStart)
        assertTrue(fitted.isRound)
    }

    @Test
    fun `la maquetación pone el radio en las celdas de las esquinas`() {
        val row = com.amaranto.core.model.block.TableRow(
            listOf(
                com.amaranto.core.model.block.TableCell(listOf(p("a"))),
                com.amaranto.core.model.block.TableCell(listOf(p("b"))),
            ),
        )
        val table = com.amaranto.core.model.block.Table(listOf(1000, 1000), listOf(row), cornerRadius = 240)
        val cells = layoutOf(documentOf(table)).pages[0].fragments.filterIsInstance<CellFragment>()
        val radius = LayoutUnits.fromTwips(240)
        assertEquals(CellCorners(radius, 0f, 0f, radius), cells[0].corners)
        assertEquals(CellCorners(0f, radius, radius, 0f), cells[1].corners)
    }
}
