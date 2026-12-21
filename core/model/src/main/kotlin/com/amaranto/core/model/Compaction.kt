package com.amaranto.core.model

import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow

/**
 * Reduce lo que ocupa un documento en memoria sin cambiarlo: los formatos, bordes y propiedades
 * que son iguales se guardan una sola vez y se comparten entre todos los párrafos y celdas que
 * los usan, y las listas de un solo elemento usan la forma más pequeña.
 *
 * Un documento de cientos de miles de celdas repite el mismo formato en cada una; compartirlo
 * recorta su tamaño a casi la mitad. Cada [ModelPool] conserva solo los valores distintos y se
 * descarta al terminar de leer el documento. No es seguro entre hilos: un hilo, un pool.
 */
class ModelPool {
    private val shared = HashMap<Any, Any>()

    /** La copia compartida de [value]: la primera que se vio igual a él. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> share(value: T): T = shared.getOrPut(value) { value } as T

    private fun <T : Any> shareOrNull(value: T?): T? = if (value == null) null else share(value)

    /** Una lista con lo mismo y el menor tamaño posible. */
    private fun <T> tight(list: List<T>): List<T> = when (list.size) {
        0 -> emptyList()
        1 -> listOf(list[0])
        else -> list
    }

    fun block(block: Block): Block = when (block) {
        is Paragraph -> paragraph(block)
        is Table -> table(block)
        else -> block
    }

    /** El párrafo con sus valores compartidos; el mismo objeto si ya los tenía compartidos. */
    fun paragraph(value: Paragraph): Paragraph {
        val styleId = share(value.styleId)
        val properties = share(value.properties)
        val markFormat = share(value.markFormat)
        val insertion = shareOrNull(value.markInsertion)
        val deletion = shareOrNull(value.markDeletion)
        var same = styleId === value.styleId && properties === value.properties &&
            markFormat === value.markFormat && insertion === value.markInsertion && deletion === value.markDeletion
        val runs = ArrayList<Run>(value.runs.size)
        for (original in value.runs) {
            val shared = run(original)
            if (shared !== original) same = false
            runs.add(shared)
        }
        if (same && value.runs.size > 1) return value
        return Paragraph(tight(runs), styleId, properties, markFormat, insertion, deletion)
    }

    private fun run(value: Run): Run {
        val format = share(value.format)
        val styleId = shareOrNull(value.styleId)
        val annotations = share(value.annotations)
        if (format === value.format && styleId === value.styleId && annotations === value.annotations) return value
        return Run(value.text, format, styleId, annotations, value.field, value.note)
    }

    fun table(value: Table): Table = Table(
        columnWidths = share(value.columnWidths),
        rows = value.rows.map { row ->
            TableRow(tight(row.cells.map { cell(it) }), row.isHeader, row.minHeight)
        },
        alignment = value.alignment,
        look = shareOrNull(value.look),
        wrapAround = value.wrapAround,
        altText = value.altText,
        cellMargin = value.cellMargin,
        cornerRadius = value.cornerRadius,
    )

    private fun cell(value: TableCell): TableCell = TableCell(
        blocks = tight(value.blocks.map { block(it) }),
        gridSpan = value.gridSpan,
        verticalMerge = value.verticalMerge,
        borders = share(value.borders),
        shading = value.shading,
        verticalAlign = value.verticalAlign,
    )
}
