package com.amaranto.core.model

import com.amaranto.core.model.block.Table
import com.amaranto.core.model.edit.CellSeparator
import com.amaranto.core.model.edit.TableConversion
import com.amaranto.core.model.edit.TableFormula
import com.amaranto.core.model.edit.withCellText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TableFormulaTest {

    /** Cuatro filas: encabezado, dos de datos y una vacía para el total. */
    private fun sample(): Table {
        var table = Table.create(4, 3, 9000)
        val data = listOf(
            listOf("Concepto", "Cantidad", "Precio"),
            listOf("Lápiz", "3", "$1.50"),
            listOf("Cuaderno", "2", "12"),
            listOf("Total", "", ""),
        )
        data.forEachIndexed { r, row -> row.forEachIndexed { c, text -> table = table.withCellText(r, c, text) } }
        return table
    }

    private fun eval(row: Int, column: Int, formula: String) = TableFormula.evaluate(sample(), row, column, formula)

    @Test
    fun `suma lo que hay arriba hasta el primer texto`() {
        assertEquals("5", eval(3, 1, "=SUMA(ARRIBA)"))
        assertEquals("13.5", eval(3, 2, "=SUMA(ARRIBA)"))
        assertEquals("5", eval(3, 1, "=SUM(ABOVE)"))
    }

    @Test
    fun `suma a la izquierda y calcula promedio maximo minimo y contar`() {
        // A la izquierda de C2 está B2 (3) y luego el texto «Lápiz», que corta la cuenta.
        assertEquals("3", eval(1, 2, "=SUMA(IZQUIERDA)"))
        assertEquals("2.5", eval(3, 1, "=PROMEDIO(B2:B3)"))
        assertEquals("12", eval(3, 2, "=MAX(C2:C3)"))
        assertEquals("1.5", eval(3, 2, "=MIN(C2:C3)"))
        assertEquals("2", eval(3, 2, "=CONTAR(C2:C3)"))
    }

    @Test
    fun `opera con referencias numeros y parentesis`() {
        assertEquals("4.5", eval(3, 1, "=B2*C2"))
        assertEquals("27", eval(3, 1, "=(B2+B3)*C3/2-3"))
        assertEquals("7", eval(3, 1, "=1+2*3"))
        assertEquals("-2", eval(3, 1, "=-B3"))
    }

    @Test
    fun `una celda vacia vale cero y una de texto es un error`() {
        assertEquals("2", eval(3, 1, "=B3+B4"))
        assertNull(eval(3, 1, "=A2+1"))
    }

    @Test
    fun `las formulas mal escritas devuelven null`() {
        assertNull(eval(3, 1, ""))
        assertNull(eval(3, 1, "=SUMA(ARRIBA"))
        assertNull(eval(3, 1, "=B2/0"))
        assertNull(eval(3, 1, "=Z99"))
        assertNull(eval(3, 1, "=RAIZ(4)"))
        assertNull(eval(3, 1, "=1+"))
        assertNull(eval(3, 1, "=2 3"))
    }

    @Test
    fun `los numeros se leen con coma o punto y simbolos de moneda`() {
        assertEquals(1234.5, TableFormula.parseNumber("1,234.50"))
        assertEquals(1234.5, TableFormula.parseNumber("1.234,50"))
        assertEquals(1.5, TableFormula.parseNumber("1,5"))
        assertEquals(1500000.0, TableFormula.parseNumber("1,500,000"))
        assertEquals(12.0, TableFormula.parseNumber(" $12 "))
        assertNull(TableFormula.parseNumber("doce"))
        assertNull(TableFormula.parseNumber(""))
    }

    @Test
    fun `el resultado no lleva ceros sobrantes`() {
        assertEquals("12", TableFormula.format(12.0))
        assertEquals("3.5", TableFormula.format(3.5))
        assertEquals("0.3333", TableFormula.format(1.0 / 3))
        assertEquals("0", TableFormula.format(-0.00001))
        assertEquals("100000", TableFormula.format(100000.0))
    }

    @Test
    fun `las columnas se nombran con letras`() {
        assertEquals("A", TableFormula.columnName(0))
        assertEquals("Z", TableFormula.columnName(25))
        assertEquals("AA", TableFormula.columnName(26))
        assertEquals("AB", TableFormula.columnName(27))
    }

    @Test
    fun `el texto se convierte en tabla con el separador pedido`() {
        val table = TableConversion.fromLines(listOf("a;b;c", "d;e", ""), CellSeparator.SEMICOLON, 9000)!!
        assertEquals(3, table.rowCount())
        assertEquals(3, table.columnCount)
        assertEquals(listOf("a;b;c", "d;e;", ";;"), TableConversion.toLines(table, CellSeparator.SEMICOLON))
        assertNull(TableConversion.fromLines(listOf("", "  "), CellSeparator.TAB, 9000))
        assertNull(TableConversion.fromLines(emptyList(), CellSeparator.TAB, 9000))
        assertEquals(1, TableConversion.fromLines(listOf("sin separador"), CellSeparator.COMMA, 9000)!!.columnCount)
    }

    private fun Table.rowCount() = rows.size
}
