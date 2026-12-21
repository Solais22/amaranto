package com.amaranto.core.engine.table

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.command.toggleOf
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.edit.CellRegion
import com.amaranto.core.model.edit.CellSeparator
import com.amaranto.core.model.edit.TableConversion
import com.amaranto.core.model.edit.TableFormula
import com.amaranto.core.model.edit.withCellText
import com.amaranto.core.model.edit.canSort
import com.amaranto.core.model.edit.withTextAlignment
import com.amaranto.core.model.edit.withRowHeightChanged
import com.amaranto.core.model.edit.withColumnWidthChanged
import com.amaranto.core.model.edit.cleared
import com.amaranto.core.model.edit.cellsIn
import com.amaranto.core.model.edit.sortedByColumn
import com.amaranto.core.model.edit.splitBefore
import com.amaranto.core.model.edit.styled
import com.amaranto.core.model.edit.withBorders
import com.amaranto.core.model.edit.withLook
import com.amaranto.core.model.edit.withVerticalAlign
import com.amaranto.core.model.edit.deleteColumn
import com.amaranto.core.model.edit.deleteRow
import com.amaranto.core.model.edit.distributeColumns
import com.amaranto.core.model.edit.fitWithin
import com.amaranto.core.model.edit.insertColumnLeft
import com.amaranto.core.model.edit.insertColumnRight
import com.amaranto.core.model.edit.insertRowAbove
import com.amaranto.core.model.edit.insertRowBelow
import com.amaranto.core.model.edit.mapCells
import com.amaranto.core.model.edit.merge
import com.amaranto.core.model.edit.originOf
import com.amaranto.core.model.edit.placeBlock
import com.amaranto.core.model.edit.regionOf
import com.amaranto.core.model.edit.scaledTo
import com.amaranto.core.model.edit.splitCell
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection

private class TableContext(val table: Table, val blockIndex: Int, val anchor: CellAddress, val region: CellRegion)

/** Tabla y celdas seleccionadas, si la selección está dentro de una sola tabla. */
private fun EditorState.tableContext(): TableContext? {
    val anchor = selection.anchor
    val focus = selection.focus
    val from = anchor.cell ?: return null
    val to = focus.cell ?: return null
    if (anchor.blockIndex != focus.blockIndex) return null
    val table = document.block(anchor.blockIndex) as? Table ?: return null
    return TableContext(table, anchor.blockIndex, from, table.regionOf(from, to))
}

private fun tableCommand(
    id: String,
    title: String,
    enabled: (TableContext) -> Boolean = { true },
    execute: (EditorState, TableContext, CommandArgs) -> CommandResult?,
): Command = command(id, title, enabled = { state -> state.tableContext()?.let(enabled) == true }) { state, args ->
    state.tableContext()?.let { execute(state, it, args) }
}

/** Coloca el cursor en la celda que cubre (fila, columna), ajustando a los límites. */
private fun EditorState.inCell(document: Document, index: Int, row: Int, column: Int): CommandResult {
    val table = document.block(index) as Table
    val r = row.coerceIn(0, table.rows.lastIndex)
    val c = table.rows[r].cellIndexAt(column.coerceIn(0, table.columnCount - 1))
    val position = DocPosition(index, 0, CellAddress(r, c, 0))
    return CommandResult(copy(document = document, selection = Selection(position), typingFormat = null))
}

private fun EditorState.withTable(context: TableContext, table: Table, row: Int, column: Int) =
    inCell(document.replaceBlock(context.blockIndex, table), context.blockIndex, row, column)

private fun EditorState.removeTable(context: TableContext): CommandResult {
    val updated = document.replaceBlock(context.blockIndex, Paragraph())
    val position = DocPosition(context.blockIndex, 0)
    return CommandResult(copy(document = updated, selection = Selection(position), typingFormat = null))
}

/** Alto máximo que admite Word para una fila (22 pulgadas). */
private const val MaxRowHeight = 31680

/** Ancho de texto de la página donde está la tabla. */
private fun EditorState.pageWidthFor(context: TableContext): Int =
    document.sections[document.sectionIndexOf(context.blockIndex)].pageSetup.contentWidth

/** Al añadir columnas, la tabla no crece más allá del ancho de la página (o del que ya tenía). */
private fun EditorState.keptOnPage(context: TableContext, table: Table): Table =
    table.fitWithin(maxOf(context.table.columnWidths.sum(), pageWidthFor(context)))

/** Cambia la forma de la tabla sin mover el cursor; null si no cambia nada. */
private fun EditorState.reshaped(context: TableContext, table: Table): CommandResult? {
    if (table == context.table) return null
    return CommandResult(copy(document = document.replaceBlock(context.blockIndex, table)))
}

/** Cambia la tabla de sitio con el bloque vecino; el cursor la sigue. */
private fun EditorState.movedTable(context: TableContext, step: Int): CommandResult? {
    val target = context.blockIndex + step
    if (target !in 0 until document.blockCount) return null
    val first = minOf(target, context.blockIndex)
    val swapped = listOf(document.block(first + 1), document.block(first))
    val updated = document.replaceBlocks(first, first + 2, swapped)
    fun DocPosition.moved() = copy(blockIndex = target)
    val moved = Selection(selection.anchor.moved(), selection.focus.moved())
    return CommandResult(copy(document = updated, selection = moved, typingFormat = null))
}

private fun resizeTable(state: EditorState, context: TableContext, args: CommandArgs): CommandResult? {
    val shape = args.expect<CommandArgs.TableShape>()
    val table = context.table
    // Puede llegar tarde: la tabla pudo cambiar mientras se arrastraba.
    if (shape.columnWidths.size != table.columnCount || shape.columnWidths.any { it <= 0 }) return null
    val rows = table.rows.mapIndexed { r, row ->
        val height = shape.rowHeights[r]?.coerceIn(0, MaxRowHeight)
        if (height == null) row else row.copy(minHeight = height)
    }
    return state.reshaped(context, table.rebuilt(shape.columnWidths, rows))
}

/** Las columnas elegidas; con una sola, todas. */
private fun TableContext.columnsToDistribute(): IntRange =
    if (region.left == region.right) 0 until table.columnCount else region.left..region.right

/** Selección que abarca todo el contenido de las celdas de [region]. */
private fun TableContext.selectionOf(region: CellRegion): Selection {
    val first = table.originOf(region.top, region.left)
    val last = table.originOf(region.bottom, region.right)
    val blocks = table.cell(last.row, last.cell).blocks
    val end = when (val block = blocks.last()) {
        is Paragraph -> block.length
        is Image -> 1
        else -> 0
    }
    return Selection(
        DocPosition(blockIndex, 0, first),
        DocPosition(blockIndex, end, last.copy(block = blocks.lastIndex)),
    )
}

/** Comando que selecciona una parte de la tabla; apagado si no cambiaría nada. */
private fun selectCommand(id: String, title: String, region: (TableContext) -> CellRegion): Command {
    fun selection(state: EditorState): Selection? = state.tableContext()
        ?.let { it.selectionOf(region(it)) }
        // Una sola celda vacía no tiene nada que resaltar.
        ?.takeIf { !it.isCollapsed && it != state.selection }
    return command(id, title, enabled = { selection(it) != null }) { state, _ ->
        selection(state)?.let { CommandResult(state.copy(selection = it, typingFormat = null)) }
    }
}

private fun insertTable(state: EditorState, args: CommandArgs): CommandResult? {
    val size = args.expect<CommandArgs.TableSize>()
    val base = state.deleteSelection()
    val position = base.selection.start
    if (position.cell != null) return null
    val section = base.document.sections[base.document.sectionIndexOf(position.blockIndex)]
    val table = Table.create(size.rows, size.columns, section.pageSetup.contentWidth)
    val placed = base.document.placeBlock(position, table)
    return base.inCell(placed.document, placed.position.blockIndex - 1, 0, 0)
}

/** Escribe en la celda activa el resultado de la fórmula; null si la fórmula no es válida. */
private fun applyFormula(state: EditorState, context: TableContext, args: CommandArgs): CommandResult? {
    val formula = args.expect<CommandArgs.Text>().value
    val row = context.anchor.row
    val cell = context.anchor.cell
    val tableRow = context.table.rows[row]
    if (cell !in tableRow.cells.indices) return null
    val result = TableFormula.evaluate(context.table, row, tableRow.gridStart(cell), formula) ?: return null
    return state.reshaped(context, context.table.withCellText(row, cell, result))
}

/** Convierte los párrafos seleccionados en una tabla; el separador dice dónde empieza cada celda. */
private fun textToTable(state: EditorState, args: CommandArgs): CommandResult? {
    val separator = CellSeparator.of(args.expect<CommandArgs.Text>().value) ?: return null
    val start = state.selection.start
    val end = state.selection.end
    if (start.cell != null || end.cell != null) return null
    val blocks = (start.blockIndex..end.blockIndex).map { state.document.block(it) }
    if (blocks.any { it !is Paragraph }) return null
    val width = state.document.sections[state.document.sectionIndexOf(start.blockIndex)].pageSetup.contentWidth
    val table = TableConversion.fromLines(blocks.map { (it as Paragraph).text }, separator, width) ?: return null
    val document = state.document.replaceBlocks(start.blockIndex, end.blockIndex + 1, listOf(table))
    return state.inCell(document, start.blockIndex, 0, 0)
}

/** Convierte la tabla en párrafos, uno por fila, con las celdas unidas por el separador. */
private fun tableToText(state: EditorState, context: TableContext, args: CommandArgs): CommandResult? {
    val separator = CellSeparator.of(args.expect<CommandArgs.Text>().value) ?: return null
    val paragraphs = TableConversion.toLines(context.table, separator).map { line ->
        if (line.isEmpty()) Paragraph() else Paragraph(listOf(com.amaranto.core.model.block.Run(line)))
    }
    val document = state.document.replaceBlocks(context.blockIndex, context.blockIndex + 1, paragraphs)
    val position = DocPosition(context.blockIndex, 0)
    return CommandResult(state.copy(document = document, selection = Selection(position), typingFormat = null))
}

/** Estilos listos del cuadro de texto: borde de los cuatro lados (o solo del inicio) y fondo. */
private fun textBoxCell(preset: String, content: List<com.amaranto.core.model.block.Block>): com.amaranto.core.model.block.TableCell? {
    val none = com.amaranto.core.model.block.Border(com.amaranto.core.model.block.BorderStyle.NONE)
    fun line(width: Int, color: Int) =
        com.amaranto.core.model.block.Border(com.amaranto.core.model.block.BorderStyle.SINGLE, width, color)
    val (borders, fill) = when (preset) {
        "frame" -> com.amaranto.core.model.block.CellBorders.all(line(12, 0xFF8E2A4A.toInt())) to 0xFFF7EEF1.toInt()
        "plain" -> com.amaranto.core.model.block.CellBorders.all(none) to null
        "note" -> com.amaranto.core.model.block.CellBorders.all(line(8, 0xFFE0B100.toInt())) to 0xFFFFF6CC.toInt()
        "quote" -> com.amaranto.core.model.block.CellBorders(none, none, line(24, 0xFF8E2A4A.toInt()), none) to 0xFFF3F3F3.toInt()
        "highlight" -> com.amaranto.core.model.block.CellBorders.all(line(8, 0xFF8E2A4A.toInt())) to 0xFFEBD2DA.toInt()
        else -> return null
    }
    return com.amaranto.core.model.block.TableCell(blocks = content, borders = borders, shading = fill)
}

/** Un cuadro de texto es una tabla de una celda con borde y fondo: se edita igual y viaja bien a Word. */
private fun insertTextBox(state: EditorState, @Suppress("UNUSED_PARAMETER") args: CommandArgs): CommandResult? {
    val base = state.deleteSelection()
    val position = base.selection.start
    if (position.cell != null) return null
    val section = base.document.sections[base.document.sectionIndexOf(position.blockIndex)]
    val width = section.pageSetup.contentWidth * 3 / 4
    val box = Table(
        columnWidths = listOf(width),
        rows = listOf(com.amaranto.core.model.block.TableRow(listOf(textBoxCell("frame", listOf(Paragraph()))!!), minHeight = 720)),
        alignment = com.amaranto.core.model.block.TableAlignment.CENTER,
    )
    val placed = base.document.placeBlock(position, box)
    return base.inCell(placed.document, placed.position.blockIndex - 1, 0, 0)
}

/** Un cuadro de texto es una tabla de una sola celda. */
private val Table.isTextBox: Boolean get() = columnCount == 1 && rows.size == 1

private fun textBoxCommand(
    id: String,
    title: String,
    execute: (EditorState, TableContext, Table, CommandArgs) -> CommandResult?,
): Command = tableCommand(id, title, enabled = { it.table.isTextBox }) { state, context, args ->
    execute(state, context, context.table, args)
}

private fun textBoxCommands(): List<Command> = listOf(
    textBoxCommand("cuadro.modelo", "Estilo del cuadro de texto") { state, context, table, args ->
        val cell = table.rows[0].cells[0]
        val styled = textBoxCell(args.expect<CommandArgs.Text>().value, cell.blocks) ?: return@textBoxCommand null
        state.reshaped(context, table.copy(rows = listOf(table.rows[0].copy(cells = listOf(styled)))))
    },
    textBoxCommand("cuadro.tipoBorde", "Tipo de borde del cuadro") { state, context, table, args ->
        val style = runCatching {
            com.amaranto.core.model.block.BorderStyle.valueOf(args.expect<CommandArgs.Text>().value)
        }.getOrNull() ?: return@textBoxCommand null
        val cell = table.rows[0].cells[0]
        fun restyled(border: com.amaranto.core.model.block.Border) =
            if (style == com.amaranto.core.model.block.BorderStyle.NONE) border.copy(style = style)
            else border.copy(style = style, color = border.color ?: 0xFF8E2A4A.toInt())
        val b = cell.borders
        val borders = com.amaranto.core.model.block.CellBorders(restyled(b.top), restyled(b.bottom), restyled(b.start), restyled(b.end))
        state.reshaped(context, table.copy(rows = listOf(table.rows[0].copy(cells = listOf(cell.copy(borders = borders))))))
    },
    textBoxCommand("cuadro.grosorBorde", "Ancho del cuadro") { state, context, table, args ->
        val limit = state.pageWidthFor(context)
        val width = args.expect<CommandArgs.Number>().value.coerceIn(minOf(1440, limit), limit)
        state.reshaped(context, table.copy(columnWidths = listOf(width)))
    },
)

internal fun tableCommands(): List<Command> = textBoxCommands() + listOf(
    command(
        "insertar.cuadroTexto",
        "Cuadro de texto",
        enabled = { it.selection.start.cell == null && it.selection.end.cell == null },
        execute = ::insertTextBox,
    ),
    command(
        "insertar.tabla",
        "Insertar tabla",
        enabled = { it.selection.start.cell == null && it.selection.end.cell == null },
        execute = ::insertTable,
    ),
    command(
        "tabla.textoATabla",
        "Convertir texto en tabla",
        enabled = { it.selection.start.cell == null && it.selection.end.cell == null },
        execute = ::textToTable,
    ),
    tableCommand("tabla.tablaATexto", "Convertir tabla en texto", execute = ::tableToText),
    tableCommand("tabla.formula", "Fórmula de la celda", execute = ::applyFormula),
    tableCommand("tabla.filaArriba", "Insertar fila encima") { state, context, _ ->
        val row = context.region.top
        state.withTable(context, context.table.insertRowAbove(row), row, context.region.left)
    },
    tableCommand("tabla.filaAbajo", "Insertar fila debajo") { state, context, _ ->
        val row = context.region.bottom
        state.withTable(context, context.table.insertRowBelow(row), row + 1, context.region.left)
    },
    tableCommand("tabla.columnaIzquierda", "Insertar columna a la izquierda") { state, context, _ ->
        val column = context.region.left
        val table = state.keptOnPage(context, context.table.insertColumnLeft(column))
        state.withTable(context, table, context.region.top, column)
    },
    tableCommand("tabla.columnaDerecha", "Insertar columna a la derecha") { state, context, _ ->
        val column = context.region.right
        val table = state.keptOnPage(context, context.table.insertColumnRight(column))
        state.withTable(context, table, context.region.top, column + 1)
    },
    tableCommand("tabla.borrarFila", "Eliminar filas") { state, context, _ ->
        var table: Table? = context.table
        for (row in context.region.bottom downTo context.region.top) table = table?.deleteRow(row)
        table?.let { state.withTable(context, it, context.region.top, context.region.left) }
            ?: state.removeTable(context)
    },
    tableCommand("tabla.borrarColumna", "Eliminar columnas") { state, context, _ ->
        var table: Table? = context.table
        for (column in context.region.right downTo context.region.left) table = table?.deleteColumn(column)
        table?.let { state.withTable(context, it, context.region.top, context.region.left) }
            ?: state.removeTable(context)
    },
    tableCommand("tabla.eliminar", "Eliminar tabla") { state, context, _ -> state.removeTable(context) },
    tableCommand(
        "tabla.combinarCeldas",
        "Combinar celdas",
        enabled = { context ->
            context.table.cellsIn(context.region)
                .count { (r, c) -> context.table.cell(r, c).verticalMerge != VerticalMerge.CONTINUE } > 1
        },
    ) { state, context, _ ->
        val region = context.region
        state.withTable(context, context.table.merge(region), region.top, region.left)
    },
    tableCommand("tabla.dividirCelda", "Dividir celda") { state, context, _ ->
        val cell = context.anchor
        val column = context.table.rows[cell.row].gridStart(cell.cell)
        state.withTable(context, context.table.splitCell(cell.row, cell.cell), cell.row, column)
    },
    tableCommand("tabla.redimensionar", "Cambiar tamaño de la tabla", execute = ::resizeTable),
    tableCommand(
        "tabla.igualarColumnas",
        "Igualar columnas",
        enabled = { context ->
            val widths = context.table.columnWidths.slice(context.columnsToDistribute())
            // Un twip de diferencia es solo redondeo.
            widths.max() - widths.min() > 1
        },
    ) { state, context, _ ->
        state.reshaped(context, context.table.distributeColumns(context.columnsToDistribute()))
    },
    command(
        "tabla.ajustarPagina",
        "Ajustar tabla al ancho de la página",
        enabled = { state ->
            state.tableContext()?.let { it.table.columnWidths.sum() != state.pageWidthFor(it) } == true
        },
    ) { state, _ ->
        state.tableContext()?.let { state.reshaped(it, it.table.scaledTo(state.pageWidthFor(it))) }
    },
    selectCommand("tabla.seleccionarCelda", "Seleccionar celda") { context ->
        context.table.regionOf(context.anchor, context.anchor)
    },
    selectCommand("tabla.seleccionarFila", "Seleccionar fila") { context ->
        context.region.copy(left = 0, right = context.table.columnCount - 1)
    },
    selectCommand("tabla.seleccionarColumna", "Seleccionar columna") { context ->
        context.region.copy(top = 0, bottom = context.table.rows.lastIndex)
    },
    selectCommand("tabla.seleccionarTabla", "Seleccionar tabla") { context ->
        CellRegion(0, context.table.rows.lastIndex, 0, context.table.columnCount - 1)
    },
    tableCommand("tabla.sombreadoCelda", "Sombreado de celda") { state, context, args ->
        val color = args.expect<CommandArgs.Color>().argb
        val table = context.table.mapCells(context.region) { it.copy(shading = color) }
        CommandResult(state.copy(document = state.document.replaceBlock(context.blockIndex, table)))
    },
    tableCommand("tabla.bordes", "Bordes de celda") { state, context, args ->
        val borders = args.expect<CommandArgs.Borders>().borders
        val table = context.table.mapCells(context.region) { it.copy(borders = borders) }
        CommandResult(state.copy(document = state.document.replaceBlock(context.blockIndex, table)))
    },
    tableCommand("tabla.modeloBordes", "Bordes") { state, context, args ->
        val choice = args.expect<CommandArgs.BorderChoice>()
        state.reshaped(context, context.table.withBorders(context.region, choice.preset, choice.border))
    },
    tableCommand("tabla.estiloTabla", "Estilo de tabla") { state, context, args ->
        state.reshaped(context, context.table.styled(args.expect<CommandArgs.StyleChoice>().style))
    },
    tableCommand("tabla.opcionesEstilo", "Estilo de tabla") { state, context, args ->
        state.reshaped(context, context.table.withLook(args.expect<CommandArgs.LookChoice>().look))
    },
    tableCommand("tabla.alineacionVertical", "Alineación vertical de celda") { state, context, args ->
        state.reshaped(context, context.table.withVerticalAlign(context.region, args.expect<CommandArgs.CellAlign>().align))
    },
    tableCommand("tabla.alinearCelda", "Alineación del texto de la celda") { state, context, args ->
        state.reshaped(context, context.table.withTextAlignment(context.region, args.expect<CommandArgs.CellTextAlign>().alignment))
    },
    tableCommand("tabla.vaciarCeldas", "Borrar el contenido de las celdas") { state, context, _ ->
        val table = context.table.cleared(context.region)
        if (table == context.table) null else state.withTable(context, table, context.region.top, context.region.left)
    },
    tableCommand("tabla.altoFila", "Alto de fila") { state, context, args ->
        val rows = context.region.top..context.region.bottom
        state.reshaped(context, context.table.withRowHeightChanged(rows, args.expect<CommandArgs.Number>().value))
    },
    tableCommand("tabla.anchoColumna", "Ancho de columna") { state, context, args ->
        val columns = context.region.left..context.region.right
        val table = state.keptOnPage(context, context.table.withColumnWidthChanged(columns, args.expect<CommandArgs.Number>().value))
        state.reshaped(context, table)
    },
    tableCommand("tabla.textoAlrededor", "Texto alrededor de la tabla") { state, context, _ ->
        // Al activarlo una tabla centrada pasa a la izquierda: solo flota junto a un borde.
        val table = context.table
        val aligned = if (table.alignment == TableAlignment.CENTER) TableAlignment.START else table.alignment
        state.reshaped(context, table.copy(wrapAround = !table.wrapAround, alignment = if (table.wrapAround) table.alignment else aligned))
    },
    tableCommand("tabla.alineacion", "Posición de la tabla") { state, context, args ->
        state.reshaped(context, context.table.copy(alignment = args.expect<CommandArgs.TableAlign>().alignment))
    },
    tableCommand("tabla.ordenarAscendente", "Ordenar A-Z", enabled = { it.table.canSort() }) { state, context, _ ->
        state.reshaped(context, context.table.sortedByColumn(context.region.left, true) ?: return@tableCommand null)
    },
    tableCommand("tabla.ordenarDescendente", "Ordenar Z-A", enabled = { it.table.canSort() }) { state, context, _ ->
        state.reshaped(context, context.table.sortedByColumn(context.region.left, false) ?: return@tableCommand null)
    },
    tableCommand("tabla.margenInterno", "Margen interno de la tabla") { state, context, args ->
        val margin = args.expect<CommandArgs.Number>().value.coerceIn(0, Table.MaxCellMargin)
        state.reshaped(context, context.table.copy(cellMargin = margin))
    },
    tableCommand("tabla.esquinas", "Esquinas redondeadas de la tabla") { state, context, args ->
        val radius = args.expect<CommandArgs.Number>().value.coerceIn(0, Table.MaxCornerRadius)
        state.reshaped(context, context.table.copy(cornerRadius = radius))
    },
    tableCommand("tabla.textoAlternativo", "Texto alternativo de la tabla") { state, context, args ->
        state.reshaped(context, context.table.copy(altText = args.expect<CommandArgs.Text>().value.trim()))
    },
    command("tabla.reanclar", "Mover tabla", enabled = { it.canReanchorTable() }) { state, args ->
        val move = args.expect<CommandArgs.Reanchor>()
        state.tableReanchored(move.dest, move.align)?.let { CommandResult(it) }
    },
    tableCommand("tabla.subir", "Subir tabla", enabled = { it.blockIndex > 0 }) { state, context, _ ->
        state.movedTable(context, -1)
    },
    tableCommand("tabla.bajar", "Bajar tabla") { state, context, _ ->
        state.movedTable(context, 1)
    },
    tableCommand("tabla.dividirTabla", "Dividir tabla", enabled = { it.anchor.row > 0 }) { state, context, _ ->
        val (top, bottom) = context.table.splitBefore(context.anchor.row) ?: return@tableCommand null
        val document = state.document.replaceBlocks(context.blockIndex, context.blockIndex + 1, listOf(top, Paragraph(), bottom))
        state.inCell(document, context.blockIndex + 2, 0, context.region.left)
    },
    command(
        "tabla.filaEncabezado",
        "Repetir como fila de encabezado",
        enabled = { it.tableContext() != null },
        toggle = { state ->
            val context = state.tableContext()!!
            context.table.rows.subList(context.region.top, context.region.bottom + 1).toggleOf { it.isHeader }
        },
    ) { state, _ ->
        state.tableContext()?.let { context ->
            val range = context.region.top..context.region.bottom
            val header = !range.all { context.table.rows[it].isHeader }
            val rows = context.table.rows.mapIndexed { r, row ->
                if (r in range) row.copy(isHeader = header) else row
            }
            val table = context.table.copy(rows = rows)
            CommandResult(state.copy(document = state.document.replaceBlock(context.blockIndex, table)))
        }
    },
)
