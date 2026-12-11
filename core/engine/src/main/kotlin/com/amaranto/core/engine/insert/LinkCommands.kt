package com.amaranto.core.engine.insert

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.edit.insertText
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.link.Hyperlinks.linkAt
import com.amaranto.core.model.link.Hyperlinks.linkRangeAt
import com.amaranto.core.model.link.Hyperlinks.setLink
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.references.Bookmarks
import com.amaranto.core.model.position.Selection

/** El destino del enlace bajo el cursor, para mostrarlo o abrirlo. */
val EditorState.linkUnderCaret: String? get() = document.linkAt(selection.focus)

/** Dónde está el marcador al que lleva el enlace interno bajo el cursor, o null. */
private fun EditorState.internalLinkTarget(): DocPosition? {
    val name = Hyperlinks.internalTarget(linkUnderCaret) ?: return null
    return Bookmarks.find(document, name)
}

private fun addLink(state: EditorState, args: CommandArgs): CommandResult? {
    val typed = args.expect<CommandArgs.Text>().value.trim()
    val url = Hyperlinks.normalize(typed) ?: return null
    val selection = state.selection
    if (!selection.isCollapsed) {
        return CommandResult(state.copy(document = state.document.setLink(selection.range, url), typingFormat = null))
    }
    // Sin texto seleccionado, la propia dirección se escribe como el texto del enlace.
    val position = selection.start
    val format = state.caretFormat()
    val inserted = state.document.insertText(position, typed, format?.format ?: com.amaranto.core.model.style.CharFormat(), format?.styleId)
    val linked = inserted.document.setLink(DocRange(position, inserted.position), url)
    return CommandResult(state.copy(document = linked, selection = Selection(inserted.position), typingFormat = null))
}

internal fun linkCommands(): List<Command> = listOf(
    command("insertar.enlace", "Insertar enlace", execute = ::addLink),
    command(
        "insertar.irAlDestino",
        "Ir al destino del enlace",
        enabled = { state -> state.internalLinkTarget() != null },
    ) { state, _ ->
        val target = state.internalLinkTarget() ?: return@command null
        CommandResult(state.copy(selection = Selection(target), typingFormat = null))
    },
    command(
        "insertar.quitarEnlace",
        "Quitar enlace",
        enabled = { state ->
            !state.selection.isCollapsed &&
                state.document.paragraphSpans(state.selection.range).any { span ->
                    span.paragraph.runsBetween(span.start, span.end).any { it.annotations.link != null }
                } || state.linkUnderCaret != null
        },
    ) { state, _ ->
        val range = if (state.selection.isCollapsed) {
            state.document.linkRangeAt(state.selection.focus)
        } else {
            state.selection.range
        } ?: return@command null
        CommandResult(state.copy(document = state.document.setLink(range, null), typingFormat = null))
    },
)
