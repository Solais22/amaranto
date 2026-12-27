package com.amaranto.core.engine.daily

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.review.removeComment

/** Bloques que toca la selección, dentro de un mismo contenedor y de una misma sección. */
private fun EditorState.selectedBlocks(): IntRange? {
    val start = selection.start
    val end = selection.end
    if (!start.inSameContainer(end)) return null
    val range = start.localIndex..end.localIndex
    if (start.cell == null && document.sectionIndexOf(range.first) != document.sectionIndexOf(range.last)) return null
    return range
}

private fun DocPosition.shifted(by: Int): DocPosition {
    val address = cell ?: return copy(blockIndex = blockIndex + by)
    return copy(cell = address.copy(block = address.block + by))
}

/** Sube (-1) o baja (+1) los párrafos seleccionados saltando por encima del bloque vecino. */
private fun move(state: EditorState, step: Int): CommandResult? {
    val range = state.selectedBlocks() ?: return null
    if (state.trackChanges) return null
    val at = state.selection.start
    val neighbor = if (step < 0) range.first - 1 else range.last + 1
    if (neighbor < 0 || neighbor >= state.document.containerSize(at)) return null
    if (at.cell == null && state.document.sectionIndexOf(neighbor) != state.document.sectionIndexOf(range.first)) return null
    val moved: List<Block> = range.map { state.document.containerBlock(at, it) }
    val other = state.document.containerBlock(at, neighbor)
    val reordered = if (step < 0) moved + other else listOf(other) + moved
    val document = state.document.replaceInContainer(
        at, minOf(neighbor, range.first), maxOf(neighbor, range.last) + 1, reordered,
    )
    val selection = Selection(state.selection.anchor.shifted(step), state.selection.focus.shifted(step))
    return CommandResult(state.copy(document = document, selection = selection, typingFormat = null))
}

private fun removeComments(state: EditorState, onlyResolved: Boolean): CommandResult? {
    val ids = state.document.comments.values.filter { !onlyResolved || it.resolved }.map { it.id }
    if (ids.isEmpty()) return null
    val document = ids.fold(state.document) { current, id -> current.removeComment(id) }
    return CommandResult(state.copy(document = document))
}

internal fun dailyCommands(): List<Command> = listOf(
    command("parrafo.subir", "Subir párrafo") { state, _ -> move(state, -1) },
    command("parrafo.bajar", "Bajar párrafo") { state, _ -> move(state, 1) },
    command("revision.borrarTodosComentarios", "Eliminar todos los comentarios") { state, _ -> removeComments(state, false) },
    command("revision.borrarResueltos", "Eliminar comentarios resueltos") { state, _ -> removeComments(state, true) },
)
