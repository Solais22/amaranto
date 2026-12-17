package com.amaranto.core.engine.table

import com.amaranto.core.engine.EditorState
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.Alignment

/** Si el cursor está dentro de una tabla que se puede llevar a otro lugar del documento. */
fun EditorState.canReanchorTable(): Boolean {
    val anchor = selection.anchor
    val focus = selection.focus
    if (anchor.cell == null || focus.cell == null || anchor.blockIndex != focus.blockIndex) return false
    return document.blockCount >= 2 && document.block(focus.blockIndex) is Table
}

/**
 * La tabla donde está el cursor pasa al lugar [dest] (su índice final entre los bloques). A un
 * lado ([Alignment.START] o [Alignment.END]) queda con el texto alrededor; si no, centrada y sola.
 * El cursor sigue en su celda. Devuelve null si no se puede o si no cambiaría nada.
 */
fun EditorState.tableReanchored(dest: Int, align: Alignment): EditorState? {
    if (!canReanchorTable()) return null
    val from = selection.focus.blockIndex
    val table = document.block(from) as Table
    val moved = when (align) {
        Alignment.START -> table.copy(alignment = TableAlignment.START, wrapAround = true)
        Alignment.END -> table.copy(alignment = TableAlignment.END, wrapAround = true)
        else -> table.copy(alignment = TableAlignment.CENTER, wrapAround = false)
    }
    val target = dest.coerceIn(0, document.blockCount - 1)
    if (target == from && moved == table) return null
    val without = document.replaceBlocks(from, from + 1, emptyList())
    val placed = without.replaceBlocks(target, target, listOf(moved))
    fun DocPosition.moved() = copy(blockIndex = target)
    return copy(
        document = placed,
        selection = Selection(selection.anchor.moved(), selection.focus.moved()),
        typingFormat = null,
    )
}
