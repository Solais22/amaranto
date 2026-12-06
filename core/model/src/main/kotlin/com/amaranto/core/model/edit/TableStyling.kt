package com.amaranto.core.model.edit

import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableLook
import com.amaranto.core.model.block.TablePattern
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.style.Alignment

/** Qué lados de la selección reciben el borde. */
enum class BorderPreset { ALL, NONE, OUTER, INNER, TOP, BOTTOM, START, END }

/** Estilos de tabla predefinidos: reescriben bordes y sombreado de toda la tabla. */
enum class TableStyle { GRID, HEADER_COLOR, BANDED, HORIZONTAL_LINES, NO_BORDERS }

private val NoBorder = Border(BorderStyle.NONE)
private const val HeaderShade = 0xFFD9E2F3.toInt()
private const val BandShade = 0xFFF2F2F2.toInt()
private val Thin = Border(BorderStyle.SINGLE, 4, 0xFF808080.toInt())

/** Aplica [border] según [preset] a las celdas de [region]; los lados interiores no tocan el exterior. */
fun Table.withBorders(region: CellRegion, preset: BorderPreset, border: Border): Table {
    val targets = cellsIn(region).toSet()
    val none = border.copy(style = BorderStyle.NONE)
    return copy(rows = rows.mapIndexed { r, row ->
        row.copy(cells = row.cells.mapIndexed { c, cell ->
            if ((r to c) !in targets) return@mapIndexed cell
            val start = row.gridStart(c)
            val end = start + cell.gridSpan - 1
            val atTop = r == region.top
            val atBottom = r == region.bottom
            val atStart = start == region.left
            val atEnd = end == region.right
            var b = cell.borders
            when (preset) {
                BorderPreset.ALL -> b = CellBorders.all(border)
                BorderPreset.NONE -> b = CellBorders.all(none)
                BorderPreset.OUTER -> b = b.copy(
                    top = if (atTop) border else b.top,
                    bottom = if (atBottom) border else b.bottom,
                    start = if (atStart) border else b.start,
                    end = if (atEnd) border else b.end,
                )
                BorderPreset.INNER -> b = b.copy(
                    top = if (!atTop) border else b.top,
                    bottom = if (!atBottom) border else b.bottom,
                    start = if (!atStart) border else b.start,
                    end = if (!atEnd) border else b.end,
                )
                BorderPreset.TOP -> if (atTop) b = b.copy(top = border)
                BorderPreset.BOTTOM -> if (atBottom) b = b.copy(bottom = border)
                BorderPreset.START -> if (atStart) b = b.copy(start = border)
                BorderPreset.END -> if (atEnd) b = b.copy(end = border)
            }
            cell.copy(borders = b)
        })
    })
}

/** Reescribe bordes, sombreado y fila de encabezado según [style]. El contenido no cambia. */
fun Table.styled(style: TableStyle): Table = styledPlain(style).copy(look = null)

private fun Table.styledPlain(style: TableStyle): Table {
    val grid = CellBorders.all(Thin)
    val lines = CellBorders(top = Thin, bottom = Thin, start = NoBorder, end = NoBorder)
    return copy(rows = rows.mapIndexed { r, row ->
        val header = r == 0 && (style == TableStyle.HEADER_COLOR || style == TableStyle.BANDED)
        row.copy(
            isHeader = if (r == 0) header else row.isHeader,
            cells = row.cells.map { cell ->
                val shade = when {
                    header -> HeaderShade
                    style == TableStyle.BANDED && r % 2 == 0 -> BandShade
                    else -> null
                }
                cell.copy(
                    shading = shade,
                    borders = when (style) {
                        TableStyle.NO_BORDERS -> CellBorders.all(NoBorder)
                        TableStyle.HORIZONTAL_LINES -> lines
                        else -> grid
                    },
                )
            },
        )
    })
}

fun Table.withVerticalAlign(region: CellRegion, align: VerticalAlign): Table =
    mapCells(region) { it.copy(verticalAlign = align) }

/** Número de filas iniciales de encabezado (que no se ordenan). */
private fun Table.firstBodyRow(): Int {
    var r = 0
    while (r < rows.size && rows[r].isHeader) r++
    return r
}

private fun TableCell.plainText(): String =
    blocks.filterIsInstance<Paragraph>().joinToString("\n") { it.text }.trim()

/** Si se puede ordenar: hay al menos dos filas de datos y ninguna combinación vertical. */
fun Table.canSort(): Boolean =
    rows.size - firstBodyRow() >= 2 &&
        rows.none { row -> row.cells.any { it.verticalMerge != VerticalMerge.NONE } }

/** Ordena las filas de datos por la columna [column]. Números como números; el resto, sin distinguir mayúsculas. */
fun Table.sortedByColumn(column: Int, ascending: Boolean): Table? {
    if (!canSort() || column !in 0 until columnCount) return null
    val first = firstBodyRow()
    fun key(row: TableRow): String {
        val index = row.cellIndexAt(column)
        return if (index < 0) "" else row.cells[index].plainText()
    }
    val body = rows.subList(first, rows.size)
    val numbers = body.map { key(it).replace(',', '.').toDoubleOrNull() }
    val comparator: Comparator<Int> = if (numbers.all { it != null }) {
        compareBy { numbers[it]!! }
    } else {
        Comparator { a, b -> key(body[a]).compareTo(key(body[b]), ignoreCase = true) }
    }
    val order = body.indices.sortedWith(if (ascending) comparator else comparator.reversed())
    return copy(rows = rows.subList(0, first) + order.map { body[it] })
}

/** Parte la tabla antes de la fila [row]; null si no se puede (primera fila o combinación vertical). */
fun Table.splitBefore(row: Int): Pair<Table, Table>? {
    if (row !in 1..rows.lastIndex) return null
    if (rows[row].cells.any { it.verticalMerge == VerticalMerge.CONTINUE }) return null
    return rebuilt(columnWidths, rows.subList(0, row)) to rebuilt(columnWidths, rows.subList(row, rows.size))
}

/** Mezcla [color] con blanco: [amount] es cuánto color queda (de 0 a 1). */
private fun tint(color: Int, amount: Float): Int {
    fun channel(shift: Int): Int {
        val value = (color shr shift) and 0xFF
        return (255 + (value - 255) * amount).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private const val HeaderTint = 0.45f
private const val TotalTint = 0.30f
private const val EdgeColumnTint = 0.30f
private const val BandTint = 0.14f

/**
 * Aplica [look] a toda la tabla: reescribe líneas y rellenos de cada celda según el patrón y
 * las opciones. Lo pintado a mano antes se pierde, como al cambiar de estilo en Word.
 */
fun Table.withLook(look: TableLook): Table {
    val lineColor = look.accent
    val line = Border(BorderStyle.SINGLE, 4, lineColor)
    val borders = when (look.pattern) {
        TablePattern.GRID -> CellBorders.all(line)
        TablePattern.LIST -> CellBorders(top = line, bottom = line, start = NoBorder, end = NoBorder)
        TablePattern.PLAIN -> CellBorders.all(NoBorder)
    }
    val last = rows.lastIndex
    val firstData = if (look.header) 1 else 0
    return copy(
        look = look,
        rows = rows.mapIndexed { r, row ->
            val header = look.header && r == 0
            val total = look.total && r == last && last > 0 && !header
            row.copy(
                isHeader = if (r == 0) header else row.isHeader,
                cells = row.cells.mapIndexed { c, cell ->
                    val start = row.gridStart(c)
                    val edgeFirst = look.firstColumn && start == 0
                    val edgeLast = look.lastColumn && start + cell.gridSpan == columnCount
                    val shade = when {
                        header -> tint(look.accent, HeaderTint)
                        total -> tint(look.accent, TotalTint)
                        edgeFirst || edgeLast -> tint(look.accent, EdgeColumnTint)
                        look.bandedRows && (r - firstData) % 2 == 0 -> tint(look.accent, BandTint)
                        look.bandedColumns && start % 2 == 0 -> tint(look.accent, BandTint)
                        else -> null
                    }
                    cell.copy(shading = shade, borders = borders)
                },
            )
        },
    )
}


/** Alinea horizontalmente el texto de todos los párrafos de las celdas de [region]. */
fun Table.withTextAlignment(region: CellRegion, alignment: Alignment): Table =
    mapCells(region) { cell ->
        cell.copy(
            blocks = cell.blocks.map { block ->
                if (block is Paragraph) block.copy(properties = block.properties.copy(alignment = alignment)) else block
            },
        )
    }

/** Vacía las celdas de [region]: cada una queda con un solo párrafo en blanco. */
fun Table.cleared(region: CellRegion): Table =
    mapCells(region) { cell -> cell.copy(blocks = listOf(Paragraph())) }

/** Alto mínimo máximo que admite una fila (22 pulgadas, como Word). */
const val MaxRowMinHeight = 31680

/** Ancho mínimo de una columna, para que nunca desaparezca. */
const val MinColumnWidth = 200

/** Suma [delta] twips al alto mínimo de las filas [rows]; nunca baja de 0 (alto automático). */
fun Table.withRowHeightChanged(rows: IntRange, delta: Int): Table =
    copy(
        rows = this.rows.mapIndexed { index, row ->
            if (index in rows) row.copy(minHeight = (row.minHeight + delta).coerceIn(0, MaxRowMinHeight)) else row
        },
    )

/** Suma [delta] twips al ancho de las columnas [columns]; ninguna baja de [MinColumnWidth]. */
fun Table.withColumnWidthChanged(columns: IntRange, delta: Int): Table =
    copy(
        columnWidths = columnWidths.mapIndexed { index, width ->
            if (index in columns) maxOf(MinColumnWidth, width + delta) else width
        },
    )
