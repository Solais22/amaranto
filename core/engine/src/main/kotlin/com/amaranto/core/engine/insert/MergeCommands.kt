package com.amaranto.core.engine.insert

import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.edit.insertText
import com.amaranto.core.model.merge.MergeFields
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.CharFormat

/** Escribe el campo de combinación «nombre» en el cursor, con el formato con que se está escribiendo. */
private fun insertField(state: com.amaranto.core.engine.EditorState, args: CommandArgs): CommandResult? {
    val name = args.expect<CommandArgs.Text>().value.filter { it !in MergeFields.Reserved }.trim()
    if (name.isEmpty()) return null
    val format = state.caretFormat()
    val inserted = state.document.insertText(
        state.selection.start,
        MergeFields.token(name),
        format?.format ?: CharFormat(),
        format?.styleId,
    )
    return CommandResult(state.copy(document = inserted.document, selection = Selection(inserted.position), typingFormat = null))
}

internal fun mergeCommands(): List<Command> = listOf(
    command("correspondencia.insertarCampo", "Insertar campo de combinación", execute = ::insertField),
)
