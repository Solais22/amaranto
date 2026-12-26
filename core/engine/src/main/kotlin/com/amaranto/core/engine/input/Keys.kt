package com.amaranto.core.engine.input

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.text.Boundaries
import com.amaranto.core.model.text.Graphemes

/** Teclas de un teclado físico que el editor atiende. Las demás escriben texto. */
enum class EditorKey {
    A, B, C, E, F, I, J, L, P, R, S, U, V, X, Y, Z,
    PLUS, MINUS, ZERO,
    ENTER, TAB, BACKSPACE, DELETE, LEFT, RIGHT, UP, DOWN, HOME, END,
}

data class KeyStroke(val key: EditorKey, val ctrl: Boolean = false, val shift: Boolean = false)

/** [FIND], [SAVE], [PRINT] y los zooms los resuelve la interfaz. */
enum class KeyOutcome { HANDLED, IGNORED, FIND, SAVE, PRINT, ZOOM_IN, ZOOM_OUT, ZOOM_RESET }

/** Posición alcanzada al moverse en vertical y la columna que hay que recordar. */
data class LineMove(val position: DocPosition, val goalX: Float)

/** Movimientos que dependen de dónde se cortaron las líneas. */
interface LineNavigator {
    fun lineStart(position: DocPosition): DocPosition

    fun lineEnd(position: DocPosition): DocPosition

    /** [direction] es -1 hacia arriba y 1 hacia abajo; null en la primera o última línea. */
    fun vertical(position: DocPosition, direction: Int, goalX: Float?): LineMove?
}

fun EditorSession.press(stroke: KeyStroke, clipboard: PlainClipboard, lines: LineNavigator? = null): KeyOutcome {
    if (stroke.ctrl) return pressWithControl(stroke, clipboard)
    when (stroke.key) {
        EditorKey.ENTER -> execute(if (stroke.shift) "edicion.saltoLinea" else "edicion.nuevoParrafo")
        EditorKey.TAB -> tab(backwards = stroke.shift)
        EditorKey.BACKSPACE -> execute("edicion.borrarAtras")
        EditorKey.DELETE -> execute("edicion.borrarAdelante")
        EditorKey.LEFT -> moveHorizontally(-1, byWord = false, extend = stroke.shift)
        EditorKey.RIGHT -> moveHorizontally(1, byWord = false, extend = stroke.shift)
        EditorKey.UP -> moveByLine(-1, stroke.shift, lines)
        EditorKey.DOWN -> moveByLine(1, stroke.shift, lines)
        EditorKey.HOME -> state.selection.focus.let {
            moveTo(lines?.lineStart(it) ?: it.copy(offset = 0), stroke.shift)
        }
        EditorKey.END -> state.selection.focus.let { moveTo(lines?.lineEnd(it) ?: paragraphEnd(it), stroke.shift) }
        else -> return KeyOutcome.IGNORED
    }
    return KeyOutcome.HANDLED
}

private fun EditorSession.pressWithControl(stroke: KeyStroke, clipboard: PlainClipboard): KeyOutcome {
    val shift = stroke.shift
    when (stroke.key) {
        EditorKey.A -> execute("seleccion.todo")
        EditorKey.B -> execute("formato.negrita")
        EditorKey.I -> execute("formato.cursiva")
        EditorKey.U -> execute("formato.subrayado")
        EditorKey.Z -> execute(if (shift) "edicion.rehacer" else "edicion.deshacer")
        EditorKey.Y -> execute("edicion.rehacer")
        EditorKey.C -> if (shift) execute("formato.copiarFormato") else copy(clipboard)
        EditorKey.X -> if (shift) execute("formato.tachado") else cut(clipboard)
        EditorKey.V -> if (shift) execute("formato.pegarFormato") else paste(clipboard)
        EditorKey.E -> execute("parrafo.centrar")
        EditorKey.L -> execute(if (shift) "parrafo.vinetas" else "parrafo.alinearIzquierda")
        EditorKey.R -> execute("parrafo.alinearDerecha")
        EditorKey.J -> execute("parrafo.justificar")
        EditorKey.F -> return KeyOutcome.FIND
        EditorKey.S -> return KeyOutcome.SAVE
        EditorKey.P -> return KeyOutcome.PRINT
        EditorKey.PLUS -> return KeyOutcome.ZOOM_IN
        EditorKey.MINUS -> return KeyOutcome.ZOOM_OUT
        EditorKey.ZERO -> return KeyOutcome.ZOOM_RESET
        EditorKey.ENTER -> execute("insertar.saltoPagina")
        EditorKey.LEFT -> moveHorizontally(-1, byWord = true, extend = shift)
        EditorKey.RIGHT -> moveHorizontally(1, byWord = true, extend = shift)
        EditorKey.HOME -> moveTo(state.document.startPosition, shift)
        EditorKey.END -> moveTo(state.document.endPosition, shift)
        EditorKey.BACKSPACE -> deleteWord(-1)
        EditorKey.DELETE -> deleteWord(1)
        else -> return KeyOutcome.IGNORED
    }
    return KeyOutcome.HANDLED
}

private fun EditorSession.moveTo(position: DocPosition, extend: Boolean, keepColumn: Boolean = false) {
    external(keepColumn) {
        val selection = if (extend) Selection(state.selection.anchor, position) else Selection(position)
        selectInternal(selection)
    }
}

private fun EditorSession.paragraphEnd(position: DocPosition): DocPosition =
    position.copy(offset = state.document.blockAt(position).positionLength)

private fun EditorSession.moveHorizontally(direction: Int, byWord: Boolean, extend: Boolean) {
    val selection = state.selection
    // Sin Mayúsculas, una flecha sobre una selección salta a su borde.
    if (!extend && !byWord && !selection.isCollapsed) {
        moveTo(if (direction < 0) selection.start else selection.end, false)
        return
    }
    moveTo(neighbour(selection.focus, direction, byWord), extend)
}

private fun EditorSession.neighbour(position: DocPosition, direction: Int, byWord: Boolean): DocPosition {
    val paragraph = state.document.paragraphAt(position)
    if (paragraph != null) {
        val text = paragraph.text
        if (direction < 0 && position.offset > 0) {
            val offset = if (byWord) {
                previousWordStart(text, position.offset)
            } else {
                Graphemes.previousBoundary(text, position.offset)
            }
            return position.copy(offset = offset)
        }
        if (direction > 0 && position.offset < paragraph.length) {
            val offset = if (byWord) {
                nextWordEnd(text, position.offset)
            } else {
                Graphemes.nextBoundary(text, position.offset)
            }
            return position.copy(offset = offset)
        }
    }
    val current = index.offsetOf(position)
    val target = current + direction
    return if (target in 0..index.length) index.positionOf(target) else position
}

private fun previousWordStart(text: String, offset: Int): Int {
    val codePoints = text.codePoints().toArray()
    var result = offset
    while (result > 0 && !Boundaries.isWordCodePoint(codePoints[result - 1])) result--
    while (result > 0 && Boundaries.isWordCodePoint(codePoints[result - 1])) result--
    return result
}

private fun nextWordEnd(text: String, offset: Int): Int {
    val codePoints = text.codePoints().toArray()
    var result = offset
    while (result < codePoints.size && !Boundaries.isWordCodePoint(codePoints[result])) result++
    while (result < codePoints.size && Boundaries.isWordCodePoint(codePoints[result])) result++
    return result
}

private fun EditorSession.moveByLine(direction: Int, extend: Boolean, lines: LineNavigator?) {
    if (lines == null) return
    val selection = state.selection
    val from = when {
        extend || selection.isCollapsed -> selection.focus
        direction < 0 -> selection.start
        else -> selection.end
    }
    val move = lines.vertical(from, direction, goalX)
    if (move != null) {
        moveTo(move.position, extend, keepColumn = true)
        goalX = move.goalX
    } else {
        moveTo(if (direction < 0) lines.lineStart(from) else lines.lineEnd(from), extend)
    }
}

private fun EditorSession.deleteWord(direction: Int) {
    val cursor = state.selection.focus
    val command = if (direction < 0) "edicion.borrarAtras" else "edicion.borrarAdelante"
    val target = neighbour(cursor, direction, byWord = true)
    if (!state.selection.isCollapsed || target.copy(offset = 0) != cursor.copy(offset = 0)) {
        execute(command)
        return
    }
    val range = DocRange(minOf(cursor, target), maxOf(cursor, target))
    execute("edicion.sustituirTexto", CommandArgs.Replace(range, ""))
}

/** En listas cambia de nivel; en tablas salta de celda; en el resto escribe un tabulador. */
private fun EditorSession.tab(backwards: Boolean) {
    val cursor = state.selection.focus
    val paragraph = state.document.paragraphAt(cursor)
    when {
        paragraph != null && isInList(paragraph) ->
            execute(if (backwards) "parrafo.reducirSangria" else "parrafo.aumentarSangria")
        cursor.cell != null -> nextCell(cursor, if (backwards) -1 else 1)
        backwards -> execute("parrafo.reducirSangria")
        else -> type("\t")
    }
}

/** Selecciona el contenido de la celda vecina. En los extremos de la tabla no hace nada. */
private fun EditorSession.nextCell(position: DocPosition, direction: Int) {
    val table = state.document.block(position.blockIndex) as? Table ?: return
    val address = position.cell ?: return
    val cells = table.rows.indices.flatMap { r -> table.rows[r].cells.indices.map { c -> r to c } }
    val target = cells.indexOf(address.row to address.cell) + direction
    val (row, cell) = cells.getOrNull(target) ?: return
    val blocks = table.cell(row, cell).blocks
    val start = DocPosition(position.blockIndex, 0, CellAddress(row, cell, 0))
    val end = DocPosition(
        position.blockIndex,
        blocks.last().positionLength,
        CellAddress(row, cell, blocks.lastIndex),
    )
    select(Selection(start, end))
}
