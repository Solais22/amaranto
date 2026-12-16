package com.amaranto.core.engine.insert

import com.amaranto.core.engine.EditorState
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition

/** Qué se hace con el orden de apilado de un objeto suelto. */
internal enum class ZMove { FORWARD, BACKWARD, FRONT, BACK }

/** Dónde está una imagen en el documento: en el cuerpo (row = -1) o en una celda de tabla. */
private class Slot(val blockIndex: Int, val row: Int, val cell: Int, val local: Int, val image: Image) {
    val free: Boolean get() = image.wrap == TextWrap.BEHIND || image.wrap == TextWrap.IN_FRONT

    val position: DocPosition
        get() = if (row < 0) DocPosition(blockIndex, 0) else DocPosition(blockIndex, 0, CellAddress(row, cell, local))

    fun at(other: DocPosition): Boolean =
        other.blockIndex == blockIndex && other.localIndex == local &&
            (other.cell?.row ?: -1) == row && (other.cell?.cell ?: -1) == cell
}

private fun Document.imageSlots(): List<Slot> {
    val slots = ArrayList<Slot>()
    blocks.forEachIndexed { index, block ->
        when (block) {
            is Image -> slots.add(Slot(index, -1, -1, index, block))
            is Table -> block.rows.forEachIndexed { r, row ->
                row.cells.forEachIndexed { c, cell ->
                    cell.blocks.forEachIndexed { b, inner -> if (inner is Image) slots.add(Slot(index, r, c, b, inner)) }
                }
            }
            else -> Unit
        }
    }
    return slots
}

/**
 * Sube o baja la imagen seleccionada en el orden de apilado, como hacen Word y LibreOffice: todos
 * los objetos sueltos del documento forman una sola pila con el texto en medio. Lo que queda por
 * debajo del texto está «detrás» y lo que queda por encima, «delante». Subir o bajar una capa es
 * un solo escalón y puede cruzar el texto; traer al frente y enviar atrás van a los extremos.
 *
 * Devuelve null si no hay nada que cambiar (ya está en el extremo, o no es un objeto suelto).
 */
internal fun EditorState.zMoved(move: ZMove): Document? {
    val slots = document.imageSlots()
    val mine = slots.indexOfFirst { it.at(selection.start) }
    if (mine < 0) return null
    val chosen = slots[mine]
    val toEnd = move == ZMove.FRONT || move == ZMove.BACK
    // Un solo escalón solo tiene sentido para un objeto que ya está en la pila.
    if (!chosen.free && !toEnd) return null

    fun inOrder(wrap: TextWrap) = slots.indices
        .filter { slots[it].free && slots[it].image.wrap == wrap }
        .sortedWith(compareBy({ slots[it].image.layer }, { it }))
    // Pila de abajo arriba; TEXT es el texto.
    val stack = ArrayList<Int>()
    stack.addAll(inOrder(TextWrap.BEHIND))
    stack.add(TEXT)
    stack.addAll(inOrder(TextWrap.IN_FRONT))
    // Una imagen que aún no flota entra en la pila al pedir los extremos.
    if (!chosen.free) stack.add(mine)

    val index = stack.indexOf(mine)
    when (move) {
        ZMove.FORWARD -> if (index == stack.lastIndex) return null else swap(stack, index, index + 1)
        ZMove.BACKWARD -> if (index == 0) return null else swap(stack, index, index - 1)
        ZMove.FRONT -> {
            stack.removeAt(index)
            stack.add(mine)
        }
        ZMove.BACK -> {
            stack.removeAt(index)
            stack.add(0, mine)
        }
    }

    val text = stack.indexOf(TEXT)
    var result = document
    stack.forEachIndexed { place, id ->
        if (id == TEXT) return@forEachIndexed
        val slot = slots[id]
        val updated = slot.image.copy(
            wrap = if (place < text) TextWrap.BEHIND else TextWrap.IN_FRONT,
            layer = (place - text).coerceIn(-Image.MaxLayer, Image.MaxLayer),
        )
        if (updated != slot.image) {
            val at = slot.position
            result = result.replaceInContainer(at, at.localIndex, at.localIndex + 1, listOf(updated))
        }
    }
    return result.takeIf { it != document }
}

private const val TEXT = -1

private fun swap(list: MutableList<Int>, a: Int, b: Int) {
    val kept = list[a]
    list[a] = list[b]
    list[b] = kept
}
