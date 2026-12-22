package com.amaranto.core.layout

import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalMerge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MergedRowsTest {
    private val tall = smallPage.copy(size = PageSize(width = 2400, height = 12000))

    /** Una tabla de dos columnas: la primera combina las dos filas y trae [lines] párrafos. */
    private fun table(lines: Int) = Table(
        listOf(1000, 1000),
        listOf(
            TableRow(
                listOf(
                    TableCell(List(lines) { p("a$it") }, verticalMerge = VerticalMerge.RESTART),
                    TableCell(listOf(p("b"))),
                ),
            ),
            TableRow(listOf(TableCell(listOf(p("")), verticalMerge = VerticalMerge.CONTINUE), TableCell(listOf(p("c"))))),
        ),
    )

    private fun rows(document: com.amaranto.core.model.Document, lazy: Boolean = true): List<LayoutRect> {
        val layout = LayoutEngine(MonoMeasurer).also { it.lazyTables = lazy }.layout(document)
        return layout.pages[0].fragments.filterIsInstance<CellFragment>()
            .filter { it.position.cell?.cell == 1 }
            .map { it.bounds }
    }

    @Test
    fun `el contenido de arriba no estira su propia fila sino la ultima de la combinacion`() {
        val (first, second) = rows(documentOf(table(3), setup = tall))
        val a = first.bottom - first.top
        val b = second.bottom - second.top
        // Tres párrafos de una línea: la primera fila mide lo que su otra celda y la segunda recibe el resto.
        assertTrue(a < b, "la primera fila debe ser más baja: $a y $b")
        assertEquals(3 * a, a + b, 0.01f)
    }

    @Test
    fun `una combinacion corta no cambia las alturas`() {
        val (first, second) = rows(documentOf(table(1), setup = tall))
        assertEquals(first.bottom - first.top, second.bottom - second.top, 0.01f)
    }

    @Test
    fun `la maquetacion perezosa da lo mismo que la completa`() {
        val document = documentOf(table(4), setup = tall)
        assertEquals(rows(document, lazy = false), rows(document, lazy = true))
    }
}
