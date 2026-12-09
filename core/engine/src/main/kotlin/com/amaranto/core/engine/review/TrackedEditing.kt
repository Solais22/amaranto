package com.amaranto.core.engine.review

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.Grouping
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.text.type
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.review.nextRevisionId
import com.amaranto.core.model.text.Graphemes

/**
 * Escribir y borrar con el control de cambios activo: lo escrito queda como inserción y lo
 * borrado se tacha en lugar de desaparecer (salvo lo que el propio autor acababa de escribir).
 * Solo cubre ediciones dentro de un párrafo; lo demás se hace como una edición normal.
 */
internal object TrackedEditing {

    val Ids = setOf("edicion.escribirTexto", "edicion.sustituirTexto", "edicion.borrarAtras", "edicion.borrarAdelante")

    /** El resultado, o null si esta edición no se puede controlar y debe hacerse normal. */
    fun run(id: String, args: CommandArgs, state: EditorState): CommandResult? = when (id) {
        "edicion.escribirTexto" -> {
            val text = args.expect<CommandArgs.Text>().value
            if (text.isEmpty()) {
                null
            } else {
                val ready = if (state.selection.isCollapsed) state else state.eraseSelection()
                ready?.insert(text)?.let { CommandResult(it, Grouping.Typing(text)) }
            }
        }
        "edicion.sustituirTexto" -> {
            val request = args.expect<CommandArgs.Replace>()
            val selected = state.copy(selection = Selection(request.range.start, request.range.end))
            val ready = if (selected.selection.isCollapsed) selected else selected.eraseSelection()
            val done = if (request.text.isEmpty()) ready else ready?.insert(request.text)
            done?.let { CommandResult(it, Grouping.Typing(request.text)) }
        }
        "edicion.borrarAtras" -> backward(state)
        "edicion.borrarAdelante" -> forward(state)
        else -> null
    }

    private fun backward(state: EditorState): CommandResult? {
        if (!state.selection.isCollapsed) {
            // Con Retroceso el cursor queda antes del texto tachado.
            val erased = state.eraseSelection() ?: return null
            return CommandResult(erased.copy(selection = Selection(state.selection.start)), Grouping.Deleting)
        }
        val position = state.selection.start
        val paragraph = state.document.paragraphAt(position) ?: return null
        if (position.offset == 0) return null
        val from = Graphemes.previousBoundary(paragraph.text, position.offset)
        if (paragraph.runsBetween(from, position.offset).all { it.annotations.deletion != null }) {
            // Ya estaba tachado: el cursor lo atraviesa.
            return CommandResult(state.copy(selection = Selection(position.copy(offset = from))), recordsHistory = false)
        }
        val erased = state.erase(position.copy(offset = from), position) ?: return null
        return CommandResult(erased.copy(selection = Selection(position.copy(offset = from))), Grouping.Deleting)
    }

    private fun forward(state: EditorState): CommandResult? {
        if (!state.selection.isCollapsed) return state.eraseSelection()?.let { CommandResult(it, Grouping.Deleting) }
        val position = state.selection.start
        val paragraph = state.document.paragraphAt(position) ?: return null
        if (position.offset >= paragraph.length) return null
        val to = Graphemes.nextBoundary(paragraph.text, position.offset)
        return state.erase(position, position.copy(offset = to))?.let { CommandResult(it, Grouping.Deleting) }
    }

    private fun EditorState.eraseSelection(): EditorState? {
        val range = selection.range
        return erase(range.start, range.end)
    }

    /**
     * Tacha el tramo [from, to) y deja el cursor después de él. Lo que el propio autor había
     * insertado se borra de verdad. Devuelve null si el tramo no está dentro de un párrafo.
     */
    private fun EditorState.erase(from: DocPosition, to: DocPosition): EditorState? {
        if (from.copy(offset = 0) != to.copy(offset = 0) || from.offset >= to.offset) return null
        val paragraph = document.paragraphAt(from) ?: return null
        val revision = reusable(paragraph, from.offset) { it.deletion } ?: newRevision()
        val pieces = paragraph.runsBetween(from.offset, to.offset)
        val own = { run: com.amaranto.core.model.block.Run ->
            run.annotations.insertion?.author == reviewer && run.annotations.deletion == null
        }
        val replacement = pieces.filterNot(own).map { run ->
            if (run.annotations.deletion != null) run else run.copy(annotations = run.annotations.copy(deletion = revision))
        }
        val dropped = pieces.filter(own).sumOf { it.length }
        val updated = paragraph.replaceRange(from.offset, to.offset, replacement)
        return copy(
            document = document.replaceParagraph(from, updated),
            selection = Selection(from.copy(offset = to.offset - dropped)),
            typingFormat = null,
        )
    }

    /** Escribe [text] en el cursor y lo marca como inserción. */
    private fun EditorState.insert(text: String): EditorState? {
        if ('\n' in text || '\r' in text) return null
        val start = selection.start
        val typed = type(text)
        val end = typed.selection.start
        if (start.copy(offset = 0) != end.copy(offset = 0) || end.offset <= start.offset) return typed
        val paragraph = typed.document.paragraphAt(start) ?: return typed
        val revision = reusable(paragraph, start.offset) { it.insertion } ?: newRevision()
        val updated = paragraph.mapRuns(start.offset, end.offset) { run ->
            run.copy(annotations = run.annotations.copy(insertion = revision))
        }
        return typed.copy(document = typed.document.replaceParagraph(start, updated))
    }

    private fun EditorState.newRevision() = Revision(document.nextRevisionId(), reviewer, System.currentTimeMillis())

    /** La revisión del texto justo antes de [offset], si es del mismo autor: así una frase es un solo cambio. */
    private fun EditorState.reusable(
        paragraph: Paragraph,
        offset: Int,
        pick: (com.amaranto.core.model.review.RunAnnotations) -> Revision?,
    ): Revision? {
        if (offset == 0) return null
        val run = paragraph.runAt(offset) ?: return null
        return pick(run.annotations)?.takeIf { it.author == reviewer }
    }
}
