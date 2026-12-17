package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.edit.fitWithin
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.style.Alignment
import kotlin.math.ceil
import kotlin.math.floor

/** Ancho de sobra para medir un párrafo sin que se parta en líneas. */
private const val UnwrappedWidth = 20000f

/** Holgura para que el redondeo al medir no parta la última palabra. */
private const val Slack = 2f

/** Lo que pide el contenido: [min] sin partir palabras y [max] sin partir líneas. */
private class Need(val min: Float, val max: Float)

/**
 * Anchos, en twips, que ajustan cada columna a lo que contiene sin pasar del ancho de la
 * página. Null si el bloque [blockIndex] no es una tabla.
 */
fun autofitWidths(document: Document, blockIndex: Int, measurer: ParagraphMeasurer): List<Int>? {
    if (blockIndex !in 0 until document.blockCount) return null
    val table = document.block(blockIndex) as? Table ?: return null
    val setup = document.sections[document.sectionIndexOf(blockIndex)].pageSetup
    val available = LayoutUnits.fromTwips(setup.contentWidth)
    val labels = ListLabels.compute(document)
    val narrowest = LayoutUnits.fromTwips(MinColumnTwips)
    val min = FloatArray(table.columnCount) { narrowest }
    val max = FloatArray(table.columnCount) { narrowest }
    val wide = ArrayList<Pair<IntRange, Need>>()

    table.rows.forEachIndexed { r, row ->
        row.cells.forEachIndexed { c, cell ->
            if (cell.verticalMerge == VerticalMerge.CONTINUE) return@forEachIndexed
            var least = 0f
            var most = 0f
            cell.blocks.forEachIndexed { b, block ->
                val need = when (block) {
                    is Paragraph -> {
                        val position = DocPosition(blockIndex, 0, CellAddress(r, c, b))
                        paragraphNeed(document, block, labels[position], measurer)
                    }
                    // Una imagen se encoge con su columna: solo pide sitio, no lo exige.
                    is Image -> Need(narrowest, LayoutUnits.fromTwips(block.width))
                    else -> return@forEachIndexed
                }
                least = maxOf(least, need.min)
                most = maxOf(most, need.max)
            }
            val padding = 2 * LayoutUnits.fromTwips(table.cellMargin) + Slack
            val start = row.gridStart(c)
            val need = Need(least + padding, most + padding)
            if (cell.gridSpan == 1) {
                min[start] = maxOf(min[start], need.min)
                max[start] = maxOf(max[start], need.max)
            } else {
                wide.add(start until start + cell.gridSpan to need)
            }
        }
    }
    // Lo que a una celda ancha le falte se reparte entre sus columnas.
    for ((columns, need) in wide) {
        widen(min, columns, need.min)
        widen(max, columns, need.max)
    }
    for (i in max.indices) max[i] = maxOf(max[i], min[i])

    val least = min.sum()
    val most = max.sum()
    val widths = when {
        most <= available -> max.map { ceil(LayoutUnits.toTwipsExact(it)).toInt() }
        least >= available -> min.map { floor(LayoutUnits.toTwipsExact(it * available / least)).toInt() }
        else -> {
            val share = (available - least) / (most - least)
            min.indices.map { floor(LayoutUnits.toTwipsExact(min[it] + (max[it] - min[it]) * share)).toInt() }
        }
    }
    // El redondeo hacia arriba no debe sacar la tabla de la página.
    return Table(widths.map { maxOf(1, it) }, table.rows).fitWithin(setup.contentWidth).columnWidths
}

private fun widen(widths: FloatArray, columns: IntRange, needed: Float) {
    var sum = 0f
    for (i in columns) sum += widths[i]
    if (sum >= needed) return
    val extra = (needed - sum) / (columns.last - columns.first + 1)
    for (i in columns) widths[i] += extra
}

private fun paragraphNeed(
    document: Document,
    paragraph: Paragraph,
    label: String?,
    measurer: ParagraphMeasurer,
): Need {
    val plan = RequestBuilder.plan(document, paragraph, UnwrappedWidth, label, inCell = true)
    val request = plan.request.copy(alignment = Alignment.START)
    val measured = measurer.measure(request)
    val right = maxOf(0f, UnwrappedWidth - plan.left - plan.request.width)
    val indent = maxOf(request.firstLineIndent, request.otherLinesIndent, 0f)
    val text = request.text.codePoints().toArray()
    var line = 0f
    var word = 0f
    measured.lines.forEachIndexed { index, metrics ->
        line = maxOf(line, measured.caretX(index, metrics.end))
        var start = metrics.start
        while (start < metrics.end) {
            var end = start
            while (end < metrics.end && !Character.isWhitespace(text[end])) end++
            if (end > start) {
                word = maxOf(word, measured.caretX(index, end) - measured.caretX(index, start))
            }
            start = end + 1
        }
    }
    return Need(plan.left + indent + word + right, plan.left + line + right)
}
