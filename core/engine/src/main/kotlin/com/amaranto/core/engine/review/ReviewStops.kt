package com.amaranto.core.engine.review

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.review.RunAnnotations

/** Qué se busca al saltar por la revisión. */
enum class ReviewStop { CHANGE, COMMENT }

private fun RunAnnotations.marks(kind: ReviewStop): Any? = when (kind) {
    ReviewStop.CHANGE -> listOfNotNull(insertion?.id, deletion?.id).takeIf { it.isNotEmpty() }
        ?: formatChange
    ReviewStop.COMMENT -> commentIds.takeIf { it.isNotEmpty() }
}

/**
 * Dónde empieza cada cambio o cada comentario del cuerpo del documento, en orden de lectura.
 * Los trozos seguidos con la misma marca cuentan como una sola parada.
 */
fun Document.reviewStops(kind: ReviewStop): List<DocPosition> {
    val result = ArrayList<DocPosition>()
    fun visit(paragraph: Paragraph, at: (Int) -> DocPosition) {
        var offset = 0
        var previous: Any? = null
        for (run in paragraph.runs) {
            val mark = run.annotations.marks(kind)
            if (mark != null && mark != previous) result.add(at(offset))
            previous = mark
            offset += run.text.codePointCount(0, run.text.length)
        }
    }
    blocks.forEachIndexed { index, block ->
        when (block) {
            is Paragraph -> visit(block) { DocPosition(index, it) }
            is Table -> block.rows.forEachIndexed { row, tableRow ->
                tableRow.cells.forEachIndexed { cell, tableCell ->
                    tableCell.blocks.forEachIndexed { inner, child ->
                        if (child is Paragraph) visit(child) { DocPosition(index, it, CellAddress(row, cell, inner)) }
                    }
                }
            }
            else -> Unit
        }
    }
    return result
}

private fun DocPosition.isBefore(other: DocPosition): Boolean {
    if (blockIndex != other.blockIndex) return blockIndex < other.blockIndex
    val mine = cell
    val theirs = other.cell
    if (mine != null && theirs != null && mine != theirs) return mine < theirs
    return offset < other.offset
}

/** La parada que sigue a [from] (o la anterior), dando la vuelta al llegar al final. */
fun List<DocPosition>.stopAfter(from: DocPosition, forward: Boolean): DocPosition? =
    if (forward) {
        firstOrNull { from.isBefore(it) } ?: firstOrNull()
    } else {
        lastOrNull { it.isBefore(from) } ?: lastOrNull()
    }
