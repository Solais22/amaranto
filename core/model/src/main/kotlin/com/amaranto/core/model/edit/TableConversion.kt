package com.amaranto.core.model.edit

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalMerge

/** Lo que separa una celda de la siguiente en un texto. */
enum class CellSeparator(val id: String, val label: String, val symbol: Char) {
    TAB("tabulador", "Tabulador", '\t'),
    SEMICOLON("punto_y_coma", "Punto y coma", ';'),
    COMMA("coma", "Coma", ','),
    ;

    companion object {
        fun of(id: String): CellSeparator? = entries.firstOrNull { it.id == id }
    }
}

/** Convierte entre párrafos de texto y tablas. */
object TableConversion {
    private const val MaxRows = 500
    private const val MaxColumns = 63

    /**
     * Tabla con una fila por párrafo de [lines] y una columna por trozo separado por [separator].
     * Las filas cortas se completan con celdas vacías. Null si no hay texto o no cabe en una tabla.
     */
    fun fromLines(lines: List<String>, separator: CellSeparator, totalWidth: Int): Table? {
        if (lines.isEmpty() || lines.all { it.isBlank() } || lines.size > MaxRows) return null
        val split = lines.map { line -> line.split(separator.symbol).map { it.trim() } }
        val columns = split.maxOf { it.size }
        if (columns > MaxColumns) return null
        val base = Table.create(split.size, columns, totalWidth)
        val rows = split.mapIndexed { r, parts ->
            base.rows[r].copy(
                cells = List(columns) { c ->
                    val part = parts.getOrNull(c).orEmpty()
                    base.rows[r].cells[c].copy(blocks = listOf(if (part.isEmpty()) Paragraph() else Paragraph(listOf(Run(part)))))
                },
            )
        }
        return base.copy(rows = rows)
    }

    /** Un párrafo por fila, con las celdas unidas por [separator]. Las celdas combinadas hacia abajo quedan vacías. */
    fun toLines(table: Table, separator: CellSeparator): List<String> = table.rows.map { row ->
        row.cells.joinToString(separator.symbol.toString()) { cell -> cellText(cell) }
    }

    private fun cellText(cell: TableCell): String =
        if (cell.verticalMerge == VerticalMerge.CONTINUE) {
            ""
        } else {
            cell.blocks.filterIsInstance<Paragraph>().joinToString(" ") { it.text }
        }
}

/** La misma tabla con [text] en la celda ([row], [cell]); conserva el formato del primer texto que tuviera. */
fun Table.withCellText(row: Int, cell: Int, text: String): Table {
    val old = rows[row].cells[cell]
    val first = old.blocks.filterIsInstance<Paragraph>().firstOrNull()
    val format = first?.runs?.firstOrNull()
    val run = format?.copy(text = text, field = null, note = null) ?: Run(text)
    val paragraph = (first ?: Paragraph()).copy(runs = if (text.isEmpty()) emptyList() else listOf(run))
    return copy(
        rows = rows.mapIndexed { r, tableRow ->
            if (r != row) {
                tableRow
            } else {
                tableRow.copy(cells = tableRow.cells.mapIndexed { c, tableCell -> if (c == cell) tableCell.copy(blocks = listOf(paragraph)) else tableCell })
            }
        },
    )
}
