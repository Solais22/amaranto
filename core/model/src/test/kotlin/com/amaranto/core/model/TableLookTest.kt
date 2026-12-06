package com.amaranto.core.model

import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableLook
import com.amaranto.core.model.block.TablePattern
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.edit.styled
import com.amaranto.core.model.edit.TableStyle
import com.amaranto.core.model.edit.withLook
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TableLookTest {
    private fun table(rows: Int, columns: Int) = Table(
        List(columns) { 1000 },
        List(rows) { TableRow(List(columns) { TableCell() }) },
    )

    private val blue = 0xFF4472C4.toInt()

    @Test
    fun elEncabezadoYLasFilasAlternasSePintan() {
        val result = table(4, 3).withLook(TableLook(TablePattern.GRID, blue))
        assertTrue(result.rows[0].isHeader)
        assertNotNull(result.rows[0].cells[0].shading)
        // La primera fila de datos lleva banda; la siguiente no.
        assertNotNull(result.rows[1].cells[0].shading)
        assertNull(result.rows[2].cells[0].shading)
        assertNotEquals(result.rows[0].cells[0].shading, result.rows[1].cells[0].shading)
    }

    @Test
    fun sinEncabezadoLaPrimeraFilaEsDeDatos() {
        val result = table(3, 2).withLook(TableLook(TablePattern.GRID, blue, header = false))
        assertTrue(!result.rows[0].isHeader)
        assertNotNull(result.rows[0].cells[0].shading)
        assertNull(result.rows[1].cells[0].shading)
    }

    @Test
    fun laFilaDeTotalesYLasColumnasDeLosExtremosSeDestacan() {
        val result = table(4, 3).withLook(TableLook(TablePattern.GRID, blue, total = true, firstColumn = true, lastColumn = true, bandedRows = false))
        assertNotNull(result.rows[3].cells[1].shading)
        assertNotNull(result.rows[2].cells[0].shading)
        assertNotNull(result.rows[2].cells[2].shading)
        assertNull(result.rows[2].cells[1].shading)
    }

    @Test
    fun elPatronDecideLasLineas() {
        val list = table(2, 2).withLook(TableLook(TablePattern.LIST, blue)).rows[1].cells[0].borders
        assertEquals(BorderStyle.SINGLE, list.top.style)
        assertEquals(BorderStyle.NONE, list.start.style)
        val plain = table(2, 2).withLook(TableLook(TablePattern.PLAIN, blue)).rows[1].cells[0].borders
        assertEquals(BorderStyle.NONE, plain.top.style)
    }

    @Test
    fun elEstiloSeRecuerdaYUnEstiloClasicoLoOlvida() {
        val look = TableLook(TablePattern.GRID, blue)
        val styled = table(2, 2).withLook(look)
        assertEquals(look, styled.look)
        assertNull(styled.styled(TableStyle.GRID).look)
    }
}
