package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** El reparto diferido de las tablas debe dar exactamente lo mismo que el completo. */
class LazyTablesTest {

    private fun table(rows: Int, header: Boolean = false, columns: Int = 2, text: (Int, Int) -> String = { r, c -> "f$r c$c" }) =
        Table(
            List(columns) { 1000 },
            List(rows) { r ->
                TableRow(List(columns) { c -> TableCell(listOf(p(text(r, c)))) }, isHeader = header && r == 0)
            },
        )

    /** Una descripción comparable de cada fragmento de una página. */
    private fun describe(layout: DocumentLayout): List<List<String>> = layout.pages.map { page ->
        page.fragments.map { fragment ->
            when (fragment) {
                is TextFragment -> "T ${fragment.position} ${fragment.firstLine}-${fragment.lastLine} ${fragment.bounds} ${fragment.x} ${fragment.text}"
                is CellFragment -> "C ${fragment.position} ${fragment.bounds} ${fragment.shading}"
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

    @Test
    fun `una tabla larga da las mismas paginas y fragmentos`() = same(documentOf(table(40)))

    @Test
    fun `una tabla con texto antes y despues`() =
        same(documentOf(p("antes"), table(25), p("despues"), p("y mas")))

    @Test
    fun `varias tablas en la misma pagina conservan su orden`() =
        same(documentOf(table(1), p("x"), table(1), table(30), p("fin")))

    @Test
    fun `el encabezado de la tabla se repite igual en cada pagina`() =
        same(documentOf(table(30, header = true)))

    @Test
    fun `filas con varias lineas y alturas distintas`() =
        same(documentOf(table(20, text = { r, c -> "palabra ".repeat((r % 4 + 1) * (c + 1)) })))

    @Test
    fun `una celda combinada en vertical`() {
        val rows = listOf(
            TableRow(listOf(TableCell(listOf(p("a")), verticalMerge = VerticalMerge.RESTART), TableCell(listOf(p("b"))))),
            TableRow(listOf(TableCell(listOf(p("")), verticalMerge = VerticalMerge.CONTINUE), TableCell(listOf(p("c"))))),
        ) + List(15) { TableRow(listOf(TableCell(listOf(p("x$it"))), TableCell(listOf(p("y$it"))))) }
        same(documentOf(Table(listOf(1000, 1000), rows)))
    }

    @Test
    fun `una tabla con salto de pagina entre dos`() =
        same(documentOf(table(10), PageBreak, table(12, header = true)))

    @Test
    fun `una fila mas alta que la pagina`() =
        same(documentOf(table(3, text = { _, _ -> "palabra ".repeat(60) })))

    @Test
    fun `el cursor y la seleccion en tablas diferidas coinciden con el reparto completo`() {
        val document = documentOf(p("antes"), table(30, header = true), p("despues"))
        val eager = LayoutEngine(MonoMeasurer).also { it.lazyTables = false }.layout(document)
        val lazy = LayoutEngine(MonoMeasurer).layout(document)
        for (row in listOf(0, 7, 29)) {
            val position = DocPosition(1, 2, CellAddress(row, 1, 0))
            assertEquals(eager.caret(position), lazy.caret(position), "cursor en la fila $row")
        }
        val after = DocPosition(2, 3)
        assertEquals(eager.caret(after), lazy.caret(after))
        val before = DocPosition(1, 0)
        assertEquals(eager.caret(before), lazy.caret(before))
        val end = DocPosition(1, 1)
        assertEquals(eager.caret(end), lazy.caret(end))
        for (page in 0 until eager.pages.size) {
            assertEquals(eager.positionAt(page, 120f, 50f), lazy.positionAt(page, 120f, 50f), "punto en la página $page")
        }
    }

    @Test
    fun `una segunda pasada con la misma tabla no mide ninguna fila otra vez`() {
        var calls = 0
        val counting = ParagraphMeasurer { request -> calls++; MonoMeasurer.measure(request) }
        val document = documentOf(table(60))
        val engine = LayoutEngine(counting)
        engine.layout(document)
        val first = calls
        assertTrue(first >= 120, "se midieron las celdas la primera vez")
        calls = 0
        val layout = engine.layout(document)
        assertEquals(0, calls, "la segunda pasada no vuelve a medir")
        assertNotNull(layout.caret(DocPosition(0, 0, CellAddress(30, 0, 0))))
    }

    @Test
    fun `solo se miden las paginas que se piden y al editar otra fila no cambia el resto`() {
        var calls = 0
        val counting = ParagraphMeasurer { request -> calls++; MonoMeasurer.measure(request) }
        val rows = List(80) { r -> TableRow(listOf(TableCell(listOf(p("fila $r"))), TableCell(listOf(p("dato $r"))))) }
        val engine = LayoutEngine(counting)
        engine.layout(documentOf(Table(listOf(1000, 1000), rows)))
        calls = 0
        // Se cambia una sola fila: el resto conserva su altura sin medirse de nuevo.
        val edited = rows.toMutableList().also {
            it[40] = TableRow(listOf(TableCell(listOf(p("otra"))), TableCell(listOf(p("dato 40")))))
        }
        val layout = engine.layout(documentOf(Table(listOf(1000, 1000), edited)))
        assertTrue(calls in 1..4, "se midió solo la fila nueva, no $calls párrafos")
        assertTrue(layout.pages.size > 10)
    }

    @Test
    fun `con listas numeradas dentro de la tabla se reparte por el camino completo`() {
        val numbered = com.amaranto.core.model.style.ParagraphProperties(
            numbering = com.amaranto.core.model.style.NumberingRef(1),
        )
        // Sin definición de lista no hay etiqueta: debe dar igual por cualquiera de los dos caminos.
        val rows = List(12) { TableRow(listOf(TableCell(listOf(p("n$it", numbered))))) }
        same(documentOf(Table(listOf(2000), rows)))
    }
}
