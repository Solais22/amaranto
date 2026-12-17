package com.amaranto.core.layout

import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.edit.CellRegion
import com.amaranto.core.model.edit.merge
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TableGeometryTest {
    /** Contenido de 6000 × 4000 twips (1200 × 800 unidades), con margen de 40 unidades. */
    private val setup = PageSetup(
        size = PageSize(width = 6400, height = 4400),
        margins = Margins(top = 200, bottom = 200, start = 200, end = 200),
    )

    private fun table(widths: List<Int> = listOf(2000, 2000, 2000), rows: Int = 3, height: Int = 500) = Table(
        widths,
        List(rows) { TableRow(List(widths.size) { TableCell() }, minHeight = height) },
    )

    private fun geometry(table: Table) = layoutOf(documentOf(table, p(""), setup = setup)).tableGeometry(0)!!

    @Test
    fun `lineas y filas en unidades de pagina`() {
        val geometry = geometry(table())
        assertEquals(listOf(40f, 440f, 840f, 1240f), geometry.edges)
        assertEquals(listOf(40f, 140f, 240f), geometry.rows.map { it.top })
        assertTrue(geometry.rows.all { it.height == 100f && it.contentHeight == 40f })
        assertNull(layoutOf(documentOf(p("a"))).tableGeometry(0))
        assertNull(layoutOf(documentOf(p("a"))).tableGeometry(7))
    }

    @Test
    fun `una linea interior reparte entre sus dos columnas`() {
        val geometry = geometry(table())
        val resize = geometry.drag(TableGrip.Column(1), 100f, 30f)
        assertEquals(listOf(2500, 1500, 2000), resize.columnWidths)
        assertEquals(listOf(40f, 540f, 840f, 1240f), resize.edges)
        assertTrue(resize.rowHeights.isEmpty())
        // Ninguna de las dos baja del mínimo.
        assertEquals(listOf(3640, 360, 2000), geometry.drag(TableGrip.Column(1), 900f, 0f).columnWidths)
        assertEquals(listOf(360, 3640, 2000), geometry.drag(TableGrip.Column(1), -900f, 0f).columnWidths)
    }

    @Test
    fun `el borde derecho cambia el ancho sin salirse de la pagina`() {
        val geometry = geometry(table(listOf(1000, 1000)))
        assertEquals(listOf(1000, 2000), geometry.drag(TableGrip.Column(2), 200f, 0f).columnWidths)
        assertEquals(listOf(1000, 5000), geometry.drag(TableGrip.Column(2), 5000f, 0f).columnWidths)
        assertEquals(listOf(1000, 360), geometry.drag(TableGrip.Column(2), -5000f, 0f).columnWidths)
    }

    @Test
    fun `una tabla mas ancha que la pagina se mide como se ve`() {
        val geometry = geometry(table(listOf(6000, 6000)))
        assertEquals(listOf(40f, 640f, 1240f), geometry.edges)
        assertEquals(listOf(3500, 2500), geometry.drag(TableGrip.Column(1), 100f, 0f).columnWidths)
        assertEquals(listOf(3000, 3000), geometry.drag(TableGrip.Column(2), 100f, 0f).columnWidths)
    }

    @Test
    fun `arrastrar una fila cambia su alto sin recortar el contenido`() {
        val geometry = geometry(table())
        assertEquals(mapOf(1 to 750), geometry.drag(TableGrip.Row(1), 0f, 50f).rowHeights)
        assertEquals(listOf(100f, 150f, 100f), geometry.drag(TableGrip.Row(1), 0f, 50f).heights)
        assertEquals(mapOf(1 to 200), geometry.drag(TableGrip.Row(1), 0f, -500f).rowHeights)
        assertTrue(geometry.drag(TableGrip.Row(1), 40f, 0f).rowHeights.isEmpty())
    }

    @Test
    fun `la esquina escala toda la tabla`() {
        val geometry = geometry(table())
        val resize = geometry.drag(TableGrip.Corner, -600f, 150f)
        assertEquals(listOf(1000, 1000, 1000), resize.columnWidths)
        assertEquals(mapOf(0 to 750, 1 to 750, 2 to 750), resize.rowHeights)
        // Solo en horizontal no toca las filas, y no crece más que la página.
        val wider = geometry.drag(TableGrip.Corner, 500f, 0f)
        assertEquals(listOf(2000, 2000, 2000), wider.columnWidths)
        assertTrue(wider.rowHeights.isEmpty())
        assertEquals(listOf(360, 360, 360), geometry.drag(TableGrip.Corner, -5000f, 0f).columnWidths)
    }

    @Test
    fun `puntos y lineas que se pueden tocar`() {
        val geometry = geometry(table())
        fun hit(x: Float, y: Float) = geometry.hitAt(0, x, y, offset = 30f, dotReach = 25f, lineReach = 20f)
        assertEquals(TableHit(TableGrip.Column(1), onDot = true), hit(445f, 12f))
        assertEquals(TableHit(TableGrip.Row(1), onDot = true), hit(12f, 238f))
        assertEquals(TableHit(TableGrip.Corner, onDot = true), hit(1270f, 370f))
        assertEquals(TableHit(TableGrip.Column(2), onDot = false), hit(850f, 90f))
        assertEquals(TableHit(TableGrip.Row(0), onDot = false), hit(200f, 145f))
        // En medio de una celda, o fuera de la tabla, no hay nada.
        assertNull(hit(200f, 90f))
        assertNull(hit(850f, 700f))
        assertEquals(3 + 3 + 2, geometry.dots(0, 30f).size)
        assertTrue(geometry.dots(1, 30f).isEmpty())
    }

    @Test
    fun `el asa de mover esta solo donde empieza la tabla`() {
        val geometry = geometry(table())
        assertEquals(
            TableHit(TableGrip.Move, onDot = true),
            geometry.hitAt(0, 12f, 12f, offset = 30f, dotReach = 25f, lineReach = 20f),
        )
        val split = TableGeometry(
            0, table(), listOf(40f, 440f, 840f, 1240f),
            listOf(
                TableRowBox(0, 0, 640f, 740f, 40f),
                TableRowBox(1, 1, 40f, 140f, 40f),
                TableRowBox(2, 1, 140f, 240f, 40f),
            ),
            pageWidthTwips = 6000, pageHeight = 800f,
        )
        assertTrue(split.dots(0, 30f).any { it.first == TableGrip.Move })
        assertTrue(split.dots(1, 30f).none { it.first == TableGrip.Move })
    }

    @Test
    fun `en una celda combinada no hay linea que agarrar`() {
        val geometry = geometry(table().merge(CellRegion(0, 1, 0, 1)))
        fun hit(x: Float, y: Float) = geometry.hitAt(0, x, y, offset = 30f, dotReach = 25f, lineReach = 20f)
        assertNull(hit(440f, 90f))
        assertNull(hit(200f, 140f))
        assertNotNull(hit(440f, 290f))
        assertNotNull(hit(1000f, 140f))
    }

    @Test
    fun `igualar filas reparte el alto que ocupan`() {
        val uneven = table().let { t ->
            t.copy(rows = t.rows.mapIndexed { r, row -> row.copy(minHeight = 500 * (r + 1)) })
        }
        assertEquals(mapOf(0 to 1000, 1 to 1000, 2 to 1000), geometry(uneven).distributedHeights(0..2))
        assertEquals(mapOf(1 to 1250, 2 to 1250), geometry(uneven).distributedHeights(1..2))
        assertNull(geometry(table()).distributedHeights(0..2))
        assertNull(geometry(uneven).distributedHeights(1..1))
    }

    @Test
    fun `entre celdas se resalta el rectangulo y no el orden de lectura`() {
        val layout = layoutOf(documentOf(table(), p(""), setup = setup))
        val rects = layout.selectionRects(
            0,
            DocPosition(0, 0, CellAddress(0, 1, 0)),
            DocPosition(0, 0, CellAddress(2, 1, 0)),
        )
        assertEquals(listOf(440f, 440f, 440f), rects.map { it.left })
        assertEquals(listOf(40f, 140f, 240f), rects.map { it.top })
    }

    @Test
    fun `ajustar al contenido da a cada columna lo que pide`() {
        // Letra de 40 unidades: cada carácter mide 20.
        val short = Table(
            listOf(3000, 3000),
            listOf(TableRow(listOf(TableCell(listOf(p("abcdefghij"))), TableCell(listOf(p("a")))))),
        )
        val document = documentOf(short, setup = setup)
        val widths = autofitWidths(document, 0, MonoMeasurer)!!
        // 200 de texto más márgenes y holgura; la corta se queda en el mínimo.
        val padding = 2 * 108 + 10
        assertEquals(listOf(1000 + padding, 360), widths)
        assertNull(autofitWidths(documentOf(p("a")), 0, MonoMeasurer))
    }

    @Test
    fun `ajustar al contenido no pasa del ancho de la pagina`() {
        val long = "palabra ".repeat(40)
        val table = Table(
            listOf(1000, 1000),
            listOf(TableRow(listOf(TableCell(listOf(p(long))), TableCell(listOf(p("dos palabras")))))),
        )
        val widths = autofitWidths(documentOf(table, setup = setup), 0, MonoMeasurer)!!
        assertTrue(widths.sum() in 5990..6000, "$widths")
        assertTrue(widths[0] > widths[1] * 3, "$widths")
        // Ni la columna corta parte su palabra más larga.
        assertTrue(widths[1] >= 8 * 100 + 2 * 108, "$widths")
    }

    @Test
    fun `ajustar al contenido reparte lo que pide una celda ancha`() {
        val table = Table(
            listOf(1000, 1000),
            listOf(TableRow(listOf(TableCell(listOf(p("abcdefghijklmnopqrst")), gridSpan = 2)))),
        )
        val widths = autofitWidths(documentOf(table, setup = setup), 0, MonoMeasurer)!!
        assertEquals(widths[0], widths[1])
        assertTrue(widths.sum() in 2226..2230, "$widths")
    }
}
