package com.amaranto.core.model.merge

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.merge.MailMerge.withoutAnchors
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section

/** Cuántas etiquetas caben por fila y por hoja. Las medidas salen de repartir la hoja a partes iguales. */
data class LabelLayout(val name: String, val columns: Int, val rows: Int) {
    val perPage: Int get() = columns * rows

    init {
        require(columns in 1..6 && rows in 1..20) { "Cuadrícula de etiquetas no válida" }
    }
}

/** Hojas de etiquetas: una tabla sin bordes por hoja, con un registro en cada celda. */
object Labels {
    val Presets = listOf(
        LabelLayout("30 por hoja (3 × 10)", 3, 10),
        LabelLayout("21 por hoja (3 × 7)", 3, 7),
        LabelLayout("14 por hoja (2 × 7)", 2, 7),
        LabelLayout("10 por hoja (2 × 5)", 2, 5),
        LabelLayout("8 por hoja (2 × 4)", 2, 4),
        LabelLayout("6 por hoja (2 × 3)", 2, 3),
    )

    private val Page = Margins(top = 720, bottom = 720, start = 450, end = 450)
    private const val Gap = 150

    /** Twips que se restan al alto de cada fila para que una hoja entera no se desborde por redondeos. */
    private const val Slack = 10

    fun build(
        template: Document,
        table: DataTable,
        chosen: List<Int>,
        layout: LabelLayout,
        paper: PageSize,
        skip: Int = 0,
    ): Document {
        require(skip in 0 until layout.perPage) { "Solo se pueden saltar etiquetas de la primera hoja" }
        val setup = PageSetup(paper, Orientation.PORTRAIT, Page)
        val gap = if (layout.columns > 1) Gap else 0
        val labelWidth = (setup.contentWidth - gap * (layout.columns - 1)) / layout.columns
        val widths = buildList {
            repeat(layout.columns) { column ->
                if (column > 0 && gap > 0) add(gap)
                add(labelWidth)
            }
        }
        val rowHeight = setup.contentHeight / layout.rows - Slack
        val plain = CellBorders.all(Border(BorderStyle.NONE))

        val labels: List<List<Block>?> = List(skip) { null } + chosen.map { index ->
            val filled = MailMerge.fill(template, table.record(index)).withoutAnchors()
            filled.blocks.filter { it is Paragraph || it is Image }.ifEmpty { listOf(Paragraph()) }
        }

        val blocks = ArrayList<Block>()
        labels.chunked(layout.perPage).forEachIndexed { page, onPage ->
            if (page > 0) blocks.add(PageBreak)
            val rows = onPage.chunked(layout.columns).map { line ->
                val cells = ArrayList<TableCell>()
                repeat(layout.columns) { column ->
                    if (column > 0 && gap > 0) cells.add(TableCell(borders = plain))
                    cells.add(TableCell(line.getOrNull(column) ?: listOf(Paragraph()), borders = plain))
                }
                TableRow(cells, minHeight = rowHeight)
            }
            blocks.add(Table(widths, rows))
        }
        return template.copy(sections = listOf(Section(blocks, setup)), comments = emptyMap())
    }
}
