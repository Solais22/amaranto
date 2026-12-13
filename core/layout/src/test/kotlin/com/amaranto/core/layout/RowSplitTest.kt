package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalMerge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Una fila más alta que lo que queda de página se parte por líneas de texto. */
class RowSplitTest {

    private val long = "uno dos tres cuatro cinco seis siete ocho nueve diez once doce"

    private fun describe(layout: DocumentLayout): List<List<String>> = layout.pages.map { page ->
        page.fragments.map { fragment ->
            when (fragment) {
                is TextFragment -> "T ${fragment.position} ${fragment.firstLine}-${fragment.lastLine} ${fragment.bounds} ${fragment.text}"
                is CellFragment -> "C ${fragment.position} ${fragment.bounds}"
                is ImageFragment -> "I ${fragment.position} ${fragment.bounds}"
                is BreakFragment -> "B ${fragment.position} ${fragment.bounds}"
            }
        }
    }

    private fun same(document: Document) {
        val eager = LayoutEngine(MonoMeasurer).also { it.lazyTables = false }.layout(document)
        val lazy = LayoutEngine(MonoMeasurer).layout(document)
        assertEquals(eager.pages.size, lazy.pages.size, "número de páginas")
        assertEquals(describe(eager), describe(lazy))
    }

    private fun oneRow(left: String, right: String = "x") =
        Table(listOf(1000, 1000), listOf(TableRow(listOf(TableCell(listOf(p(left))), TableCell(listOf(p(right)))))))

    @Test
    fun `una fila alta se parte entre paginas sin perder texto`() {
        val layout = layoutOf(documentOf(oneRow(long)))
        assertTrue(layout.pages.size > 1, "debe ocupar varias páginas")
        val seen = layout.pages.indices.flatMap { page ->
            layout.pages[page].fragments.filterIsInstance<TextFragment>()
                .filter { it.position.cell?.cell == 0 }
                .map { fragment ->
                    val lines = fragment.measured.lines
                    val from = fragment.text.offsetByCodePoints(0, lines[fragment.firstLine].start)
                    val to = fragment.text.offsetByCodePoints(0, lines[fragment.lastLine].end)
                    fragment.text.substring(from, to)
                }
        }
        assertEquals(long, seen.joinToString(""))
    }

    @Test
    fun `cada parte cabe en su pagina`() {
        val layout = layoutOf(documentOf(oneRow(long)))
        layout.pages.forEach { page ->
            page.fragments.filterIsInstance<CellFragment>().forEach { cell ->
                assertTrue(cell.bounds.bottom <= 140f + 1f, "la celda sobresale: ${cell.bounds}")
            }
        }
    }

    @Test
    fun `una fila que cabe no se parte`() {
        val layout = layoutOf(documentOf(oneRow("uno dos")))
        assertEquals(1, layout.pages.size)
    }

    @Test
    fun `el reparto diferido da lo mismo que el completo`() {
        same(documentOf(oneRow(long)))
        same(documentOf(p("antes"), oneRow(long), p("despues")))
    }

    @Test
    fun `varias filas con una alta en medio`() {
        val rows = listOf("a", long, "b", "c").map { text ->
            TableRow(listOf(TableCell(listOf(p(text))), TableCell(listOf(p("y")))))
        }
        same(documentOf(Table(listOf(1000, 1000), rows)))
    }

    @Test
    fun `con celdas combinadas en vertical la fila no se parte`() {
        val rows = listOf(
            TableRow(listOf(TableCell(listOf(p(long)), verticalMerge = VerticalMerge.RESTART), TableCell(listOf(p("x"))))),
            TableRow(listOf(TableCell(listOf(p("")), verticalMerge = VerticalMerge.CONTINUE), TableCell(listOf(p("y"))))),
        )
        same(documentOf(Table(listOf(1000, 1000), rows)))
    }
}
