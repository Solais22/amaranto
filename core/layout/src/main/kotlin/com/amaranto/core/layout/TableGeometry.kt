package com.amaranto.core.layout

import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.edit.scaledTo
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ancho mínimo, en twips, al que se puede estrechar una columna arrastrando (un cuarto de pulgada). */
internal const val MinColumnTwips = 360

/** Parte del alto de una fila que, junto a su borde inferior, sirve para arrastrarlo. */
private const val RowReachRatio = 0.2f

/** Algo de una tabla que se puede arrastrar. */
sealed interface TableGrip {
    /** Línea vertical [line] de la cuadrícula: de 1 (primera línea interior) al borde derecho. */
    data class Column(val line: Int) : TableGrip

    /** Borde inferior de la fila [row]. */
    data class Row(val row: Int) : TableGrip

    /** Esquina inferior derecha: cambia el tamaño de toda la tabla. */
    data object Corner : TableGrip

    /** Esquina superior izquierda: lleva la tabla entera a otro lugar del documento. */
    data object Move : TableGrip
}

/** [onDot] distingue el punto dibujado de la propia línea de la tabla. */
data class TableHit(val grip: TableGrip, val onDot: Boolean)

data class LayoutPoint(val x: Float, val y: Float)

/** Una fila tal como quedó en la página. [contentHeight] es lo menos que puede medir. */
data class TableRowBox(val row: Int, val page: Int, val top: Float, val bottom: Float, val contentHeight: Float) {
    val height: Float get() = bottom - top
}

/**
 * Medidas que resultan de un arrastre: en twips para el comando ([rowHeights] solo trae las
 * filas que cambian) y en unidades para dibujar cómo va a quedar.
 */
data class TableResize(
    val columnWidths: List<Int>,
    val rowHeights: Map<Int, Int>,
    /** x de las líneas de la cuadrícula. */
    val edges: List<Float>,
    /** Alto de cada fila de la tabla. */
    val heights: List<Float>,
)

/** x, desde [left], de las líneas de la cuadrícula tal como se dibujan en un ancho de [maxWidth]. */
internal fun tableEdges(table: Table, left: Float, maxWidth: Float): List<Float> {
    val widths = table.columnWidths.map { LayoutUnits.fromTwips(it) }
    val scale = minOf(1f, maxWidth / widths.sum())
    return widths.runningFold(0f) { sum, width -> sum + width * scale }.map { left + it }
}

/** Desplazamiento a la derecha de una tabla más estrecha que [maxWidth], según su posición. */
internal fun tableOffset(table: Table, maxWidth: Float): Float {
    val widths = table.columnWidths.map { LayoutUnits.fromTwips(it) }
    val shown = widths.sum() * minOf(1f, maxWidth / widths.sum())
    val free = maxOf(0f, maxWidth - shown)
    return when (table.alignment) {
        TableAlignment.START -> 0f
        TableAlignment.CENTER -> free / 2
        TableAlignment.END -> free
    }
}

/** Dónde están las líneas, filas y puntos de arrastre de una tabla ya paginada. */
class TableGeometry(
    val blockIndex: Int,
    val table: Table,
    /** x de las líneas de la cuadrícula; son las mismas en todas las páginas. */
    val edges: List<Float>,
    /** Todas las filas, en orden. */
    val rows: List<TableRowBox>,
    private val pageWidthTwips: Int,
    private val pageHeight: Float,
) {
    /** Los anchos que se ven: una tabla más ancha que la página se dibuja encogida. */
    private val shownWidths: List<Int> =
        if (table.columnWidths.sum() <= pageWidthTwips) table.columnWidths else table.scaledTo(pageWidthTwips).columnWidths

    fun rowsOn(page: Int): List<TableRowBox> = rows.filter { it.page == page }

    /**
     * Puntos de arrastre de la página [page], separados [offset] de la tabla: uno sobre cada
     * línea vertical, uno a la izquierda de cada fila, la esquina al final de la tabla y, donde
     * empieza, el asa para moverla.
     */
    fun dots(page: Int, offset: Float): List<Pair<TableGrip, LayoutPoint>> {
        val shown = rowsOn(page)
        if (shown.isEmpty()) return emptyList()
        val result = ArrayList<Pair<TableGrip, LayoutPoint>>()
        val top = shown.first().top - offset
        if (shown.first().row == 0) result.add(TableGrip.Move to LayoutPoint(edges.first() - offset, top))
        for (line in 1..table.columnCount) result.add(TableGrip.Column(line) to LayoutPoint(edges[line], top))
        for (box in shown) result.add(TableGrip.Row(box.row) to LayoutPoint(edges.first() - offset, box.bottom))
        val last = shown.last()
        if (last.row == table.rows.lastIndex) {
            result.add(TableGrip.Corner to LayoutPoint(edges.last() + offset, last.bottom + offset))
        }
        return result
    }

    /**
     * Qué se toca en ([x], [y]). Los puntos se alcanzan a [dotReach] y las líneas a [lineReach];
     * en las filas bajas el alcance se reduce para que se pueda seguir desplazando la hoja.
     */
    fun hitAt(page: Int, x: Float, y: Float, offset: Float, dotReach: Float, lineReach: Float): TableHit? {
        val dot = dots(page, offset)
            .map { (grip, point) -> Triple(grip, abs(point.x - x), abs(point.y - y)) }
            .filter { it.second <= dotReach && it.third <= dotReach }
            // Las esquinas ganan: son la única forma de cambiar o mover toda la tabla.
            .minWithOrNull(
                compareBy<Triple<TableGrip, Float, Float>> { it.first != TableGrip.Corner && it.first != TableGrip.Move }
                    .thenBy { it.second * it.second + it.third * it.third },
            )
        if (dot != null) return TableHit(dot.first, onDot = true)
        return columnLineAt(page, x, y, lineReach) ?: rowLineAt(page, x, y, lineReach)
    }

    private fun columnLineAt(page: Int, x: Float, y: Float, reach: Float): TableHit? {
        val box = rowsOn(page).firstOrNull { y >= it.top && y < it.bottom } ?: return null
        val row = table.rows[box.row]
        // En una celda combinada no se ve línea, así que no hay nada que agarrar.
        val visible = row.cells.indices.map { row.gridStart(it) + row.cells[it].gridSpan }
        val line = visible.minByOrNull { abs(edges[it] - x) } ?: return null
        return if (abs(edges[line] - x) <= reach) TableHit(TableGrip.Column(line), onDot = false) else null
    }

    private fun rowLineAt(page: Int, x: Float, y: Float, reach: Float): TableHit? {
        if (x < edges.first() || x > edges.last()) return null
        val column = (edges.indexOfLast { it <= x }).coerceIn(0, table.columnCount - 1)
        val box = rowsOn(page)
            .filter { abs(it.bottom - y) <= minOf(reach, it.height * RowReachRatio) }
            .minByOrNull { abs(it.bottom - y) } ?: return null
        val below = table.rows.getOrNull(box.row + 1)
        val merged = below != null && below.cells[below.cellIndexAt(column)].verticalMerge == VerticalMerge.CONTINUE
        return if (merged) null else TableHit(TableGrip.Row(box.row), onDot = false)
    }

    /** Medidas que quedan al arrastrar [grip] una distancia de ([dx], [dy]) unidades. */
    fun drag(grip: TableGrip, dx: Float, dy: Float): TableResize = when (grip) {
        is TableGrip.Column -> result(dragColumn(grip.line, LayoutUnits.toTwips(dx)), emptyMap())
        is TableGrip.Row -> result(shownWidths, dragRow(grip.row, dy))
        TableGrip.Move -> result(shownWidths, emptyMap())
        TableGrip.Corner -> result(scaleWidth(LayoutUnits.toTwips(dx)), scaleHeight(dy))
    }

    /** Una línea interior reparte entre sus dos columnas; el borde derecho cambia el ancho total. */
    private fun dragColumn(line: Int, delta: Int): List<Int> {
        val widths = shownWidths.toMutableList()
        val before = line - 1
        // Una columna que ya es más estrecha que el mínimo no se obliga a crecer.
        val shrink = minOf(0, MinColumnTwips - widths[before])
        if (line < widths.size) {
            val grow = maxOf(0, widths[line] - MinColumnTwips)
            val change = delta.coerceIn(shrink, grow)
            widths[before] += change
            widths[line] -= change
        } else {
            val grow = maxOf(0, pageWidthTwips - widths.sum())
            widths[before] += delta.coerceIn(shrink, grow)
        }
        return widths
    }

    private fun minHeight(box: TableRowBox): Float = maxOf(box.contentHeight, LayoutEngine.MinRowHeight)

    private fun dragRow(row: Int, dy: Float): Map<Int, Int> {
        val box = rows.firstOrNull { it.row == row } ?: return emptyMap()
        val height = (box.height + dy).coerceIn(minHeight(box), maxOf(pageHeight, box.height))
        if (abs(height - box.height) < 1f) return emptyMap()
        return mapOf(row to LayoutUnits.toTwips(height))
    }

    private fun scaleWidth(delta: Int): List<Int> {
        if (delta == 0) return shownWidths
        val total = shownWidths.sum()
        // La columna más estrecha no baja del mínimo.
        val ratio = minOf(1f, MinColumnTwips.toFloat() / shownWidths.min())
        val smallest = minOf(total, (total * ratio).roundToInt())
        val width = (total + delta).coerceIn(smallest, maxOf(pageWidthTwips, total))
        return if (width == total) shownWidths else Table(shownWidths, table.rows).scaledTo(width).columnWidths
    }

    private fun scaleHeight(dy: Float): Map<Int, Int> {
        val total = rows.sumOf { it.height.toDouble() }.toFloat()
        if (abs(dy) < 1f || total <= 0f) return emptyMap()
        val factor = maxOf(0f, total + dy) / total
        return rows.mapNotNull { box ->
            val height = (box.height * factor).coerceIn(minHeight(box), maxOf(pageHeight, box.height))
            if (abs(height - box.height) < 1f) null else box.row to LayoutUnits.toTwips(height)
        }.toMap()
    }

    private fun result(widths: List<Int>, heights: Map<Int, Int>): TableResize {
        val edges = widths.runningFold(edges.first()) { x, width -> x + LayoutUnits.fromTwips(width) }
        val shown = rows.map { box -> heights[box.row]?.let { LayoutUnits.fromTwips(it) } ?: box.height }
        return TableResize(widths, heights, edges, shown)
    }

    /**
     * Alturas, en twips, que dejan iguales las filas de [range] repartiendo lo que ocupan juntas
     * (sin que ninguna recorte su contenido). Null si ya son iguales.
     */
    fun distributedHeights(range: IntRange): Map<Int, Int>? {
        val boxes = rows.filter { it.row in range }
        if (boxes.size < 2) return null
        if (boxes.maxOf { it.height } - boxes.minOf { it.height } < 1f) return null
        val average = boxes.sumOf { it.height.toDouble() }.toFloat() / boxes.size
        val height = maxOf(average, boxes.maxOf { minHeight(it) })
        return boxes.associate { it.row to LayoutUnits.toTwips(height) }
    }
}

/** La geometría de la tabla del bloque [blockIndex], o null si ese bloque no es una tabla. */
fun DocumentLayout.tableGeometry(blockIndex: Int): TableGeometry? {
    if (blockIndex !in 0 until document.blockCount) return null
    val table = document.block(blockIndex) as? Table ?: return null
    class Box(val page: Int, val top: Float, val bottom: Float) {
        var content = 0f
    }
    val boxes = arrayOfNulls<Box>(table.rows.size)
    pages.forEachIndexed { page, layout ->
        for (fragment in layout.fragments) {
            if (fragment is CellFragment && fragment.position.blockIndex == blockIndex) {
                val row = fragment.position.cell?.row ?: continue
                if (row in boxes.indices && boxes[row] == null) boxes[row] = Box(page, fragment.bounds.top, fragment.bounds.bottom)
                continue
            }
            val position = when (fragment) {
                is TextFragment -> fragment.position.takeIf { fragment.role != TextRole.HEADER && fragment.role != TextRole.FOOTER }
                is ImageFragment -> fragment.position
                else -> null
            } ?: continue
            val row = position.cell?.row ?: continue
            if (position.blockIndex != blockIndex) continue
            val box = boxes.getOrNull(row)?.takeIf { it.page == page } ?: continue
            box.content = maxOf(box.content, fragment.bounds.bottom - box.top)
        }
    }
    val rows = boxes.mapIndexed { row, box ->
        if (box == null) return null
        TableRowBox(row, box.page, box.top, box.bottom, box.content)
    }
    val section = document.sections[document.sectionIndexOf(blockIndex)]
    // La hoja de la página donde empieza la tabla: con márgenes simétricos cambia de una a otra.
    val setup = rows.firstOrNull()?.let { pages.getOrNull(it.page)?.setup } ?: section.pageSetup
    val contentWidth = LayoutUnits.fromTwips(setup.contentWidth)
    val edges = tableEdges(table, LayoutUnits.fromTwips(setup.margins.start) + tableOffset(table, contentWidth), contentWidth)
    return TableGeometry(blockIndex, table, edges, rows, setup.contentWidth, LayoutUnits.fromTwips(setup.contentHeight))
}
