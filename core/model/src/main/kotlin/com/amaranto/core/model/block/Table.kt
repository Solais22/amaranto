package com.amaranto.core.model.block

enum class VerticalMerge { NONE, RESTART, CONTINUE }

/** Dónde queda el contenido de una celda más alta que él. */
enum class VerticalAlign { TOP, CENTER, BOTTOM }

/** Dónde queda una tabla más estrecha que el texto de la página. */
enum class TableAlignment { START, CENTER, END }

enum class BorderStyle { NONE, SINGLE, DOUBLE, DASHED }

/**
 * Una línea de borde. [sides] solo cuenta en el marco de un párrafo: qué lados se dibujan (suma de
 * [TOP], [START], [BOTTOM] y [END]); por omisión, los cuatro.
 */
data class Border(
    val style: BorderStyle = BorderStyle.SINGLE,
    val widthEighthPoints: Int = 4,
    val color: Int? = null,
    val sides: Int = ALL_SIDES,
    /** Si el lado de abajo de un marco de párrafo se dibuja distinto del resto (por ejemplo, más fino), cómo. */
    val bottom: Border? = null,
) {
    init {
        require(sides in 1..ALL_SIDES) { "Lados del borde no válidos" }
    }

    fun has(side: Int): Boolean = sides and side != 0

    companion object {
        const val TOP = 1
        const val START = 2
        const val BOTTOM = 4
        const val END = 8
        const val ALL_SIDES = 15
    }
}

data class CellBorders(
    val top: Border = Border(),
    val bottom: Border = Border(),
    val start: Border = Border(),
    val end: Border = Border(),
) {
    companion object {
        fun all(border: Border) = CellBorders(border, border, border, border)
    }
}

/** Celda. Puede contener párrafos e imágenes; no admite tablas anidadas. */
data class TableCell(
    val blocks: List<Block> = listOf(Paragraph()),
    val gridSpan: Int = 1,
    val verticalMerge: VerticalMerge = VerticalMerge.NONE,
    val borders: CellBorders = CellBorders(),
    val shading: Int? = null,
    val verticalAlign: VerticalAlign = VerticalAlign.TOP,
) {
    init {
        require(gridSpan >= 1) { "gridSpan debe ser al menos 1" }
        require(blocks.isNotEmpty()) { "Una celda necesita al menos un bloque" }
        require(blocks.none { it is Table || it is PageBreak }) { "La celda no admite tablas ni saltos de página" }
    }
}

/** [minHeight] es el alto mínimo en twips; 0 deja que lo decida el contenido. */
data class TableRow(val cells: List<TableCell>, val isHeader: Boolean = false, val minHeight: Int = 0) {
    init {
        require(minHeight >= 0) { "El alto de fila no puede ser negativo" }
    }

    /** Columna de la cuadrícula donde empieza la celda [cellIndex]. */
    fun gridStart(cellIndex: Int): Int {
        var column = 0
        for (i in 0 until cellIndex) column += cells[i].gridSpan
        return column
    }

    /** Índice de la celda que cubre la columna [column], o -1. */
    fun cellIndexAt(column: Int): Int {
        var start = 0
        cells.forEachIndexed { index, cell ->
            if (column >= start && column < start + cell.gridSpan) return index
            start += cell.gridSpan
        }
        return -1
    }

    /** Celda que empieza exactamente en [column] y ocupa [span] columnas, o null. */
    fun cellMatching(column: Int, span: Int): TableCell? {
        val index = cellIndexAt(column)
        if (index < 0 || gridStart(index) != column) return null
        return cells[index].takeIf { it.gridSpan == span }
    }
}

/** Cómo se dibujan las líneas de un estilo de tabla. */
enum class TablePattern { GRID, LIST, PLAIN }

/**
 * Estilo de una tabla (como los de Word): [pattern] decide las líneas, [accent] el color de
 * líneas y rellenos, y las opciones cuáles filas y columnas se destacan. Se guarda con la
 * tabla para poder cambiar una opción sin perder el estilo.
 */
data class TableLook(
    val pattern: TablePattern,
    val accent: Int,
    val header: Boolean = true,
    val total: Boolean = false,
    val firstColumn: Boolean = false,
    val lastColumn: Boolean = false,
    val bandedRows: Boolean = true,
    val bandedColumns: Boolean = false,
)

/** Tabla con cuadrícula de columnas. El constructor garantiza que las combinaciones son coherentes. */
data class Table(
    val columnWidths: List<Int>,
    val rows: List<TableRow>,
    val alignment: TableAlignment = TableAlignment.START,
    val look: TableLook? = null,
    /** El texto rodea la tabla: queda a un lado y el texto sigue a su lado (solo con alineación izquierda o derecha). */
    val wrapAround: Boolean = false,
    /** Descripción de la tabla para lectores de pantalla. */
    val altText: String = "",
    /** Espacio, en twips, entre el texto y los lados izquierdo y derecho de cada celda. */
    val cellMargin: Int = DefaultCellMargin,
    /** Radio, en twips, de las cuatro esquinas de fuera de la tabla; 0 las deja rectas. */
    val cornerRadius: Int = 0,
) : Block {
    val columnCount: Int get() = columnWidths.size

    init {
        require(columnWidths.isNotEmpty() && columnWidths.all { it > 0 }) { "Columnas no válidas" }
        require(rows.isNotEmpty()) { "La tabla necesita filas" }
        require(cellMargin in 0..MaxCellMargin) { "Margen interno no válido" }
        require(cornerRadius in 0..MaxCornerRadius) { "Esquinas redondeadas no válidas" }
        rows.forEachIndexed { r, row ->
            require(row.cells.sumOf { it.gridSpan } == columnCount) { "La fila $r no cubre la cuadrícula" }
            row.cells.forEachIndexed { c, cell ->
                if (cell.verticalMerge == VerticalMerge.CONTINUE) {
                    val above = if (r == 0) null else rows[r - 1].cellMatching(row.gridStart(c), cell.gridSpan)
                    require(above != null && above.verticalMerge != VerticalMerge.NONE) {
                        "Combinación vertical sin origen en fila $r, celda $c"
                    }
                }
            }
        }
    }

    fun cell(row: Int, cell: Int): TableCell = rows[row].cells[cell]

    /** La misma tabla con otras columnas y filas, conservando su posición en la página. */
    fun rebuilt(widths: List<Int>, newRows: List<TableRow>): Table = copy(columnWidths = widths, rows = newRows)

    companion object {
        /** Alto de las filas de una tabla nueva (unos 8 mm): se pueden tocar con el dedo. */
        const val NewRowHeight = 440

        /** El margen interno de Word cuando no se dice otro. */
        const val DefaultCellMargin = 108
        const val MaxCellMargin = 1440

        /** Lo más redondas que pueden ser las esquinas: unos 12,7 mm. */
        const val MaxCornerRadius = 720

        fun create(rowCount: Int, columnCount: Int, totalWidth: Int): Table {
            require(rowCount in 1..500 && columnCount in 1..63) { "Tamaño de tabla no válido" }
            val width = maxOf(1, totalWidth / columnCount)
            return Table(
                columnWidths = List(columnCount) { width },
                rows = List(rowCount) {
                    TableRow(List(columnCount) { TableCell() }, minHeight = NewRowHeight)
                },
            )
        }
    }
}
