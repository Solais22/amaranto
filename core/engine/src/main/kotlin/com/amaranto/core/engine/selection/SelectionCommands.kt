package com.amaranto.core.engine.selection

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.text.Boundaries
import com.amaranto.core.model.text.TextSpan

private fun EditorState.select(selection: Selection) =
    CommandResult(copy(selection = selection, typingFormat = null))

private fun selectSpan(id: String, title: String, span: (String, Int) -> TextSpan): Command =
    command(id, title, enabled = { it.document.paragraphAt(it.selection.focus) != null }) { state, _ ->
        val focus = state.selection.focus
        val found = span(state.document.paragraphAt(focus)!!.text, focus.offset)
        state.select(Selection(focus.copy(offset = found.start), focus.copy(offset = found.end)))
    }

internal fun selectionCommands(): List<Command> = listOf(
    command("seleccion.fijar", "Mover el cursor o seleccionar") { state, args ->
        state.select(args.expect<CommandArgs.Select>().selection)
    },
    command("seleccion.todo", "Seleccionar todo", "Ctrl+A") { state, _ ->
        val last = state.document.blockCount - 1
        val end = DocPosition(last, state.document.block(last).positionLength)
        state.select(Selection(DocPosition(0, 0), end))
    },
    selectSpan("seleccion.palabra", "Seleccionar palabra", Boundaries::word),
    selectSpan("seleccion.frase", "Seleccionar oración", Boundaries::sentence),
    selectSpan("seleccion.parrafo", "Seleccionar párrafo") { text, _ ->
        TextSpan(0, text.codePointCount(0, text.length))
    },
)
