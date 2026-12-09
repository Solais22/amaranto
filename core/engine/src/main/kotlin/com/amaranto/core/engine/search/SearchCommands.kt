package com.amaranto.core.engine.search

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.Document
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.search.SearchMatch
import com.amaranto.core.model.search.TextSearch

private fun matches(document: Document, find: CommandArgs.Find): List<SearchMatch> {
    val regex = TextSearch.compile(find.query, find.options) ?: return emptyList()
    return TextSearch.find(document, regex)
}

/** Sustituye una coincidencia conservando el formato de su primer carácter. */
private fun Document.replaceMatch(match: SearchMatch, find: CommandArgs.Find): Document {
    val start = match.range.start
    val paragraph = paragraphAt(start)!!
    val text = TextSearch.expand(find.replacement, match, find.options).replace('\n', ' ')
    val source = paragraph.runsBetween(start.offset, match.range.end.offset).first()
    val updated = paragraph.replaceRange(
        start.offset,
        match.range.end.offset,
        listOf(source.copy(text = text, field = null)),
    )
    return replaceParagraph(start, updated)
}

/** Selecciona la primera coincidencia desde [from], volviendo al principio si hace falta. */
private fun EditorState.selectNext(find: CommandArgs.Find, from: DocPosition): CommandResult? {
    val all = matches(document, find)
    val next = all.firstOrNull { it.range.start >= from } ?: all.firstOrNull() ?: return null
    return CommandResult(copy(selection = Selection.of(next.range), typingFormat = null))
}

private fun findNext(state: EditorState, args: CommandArgs): CommandResult? =
    state.selectNext(args.expect<CommandArgs.Find>(), state.selection.end)

/** Reemplaza la coincidencia seleccionada y salta a la siguiente; si no hay, busca. */
private fun replaceOne(state: EditorState, args: CommandArgs): CommandResult? {
    val find = args.expect<CommandArgs.Find>()
    val current = matches(state.document, find).firstOrNull { it.range == state.selection.range }
        ?: return state.selectNext(find, state.selection.start)
    val start = current.range.start
    val before = state.document.paragraphAt(start)!!.length
    val document = state.document.replaceMatch(current, find)
    val length = current.range.end.offset - start.offset + document.paragraphAt(start)!!.length - before
    val end = start.copy(offset = start.offset + length)
    val replaced = state.copy(document = document, selection = Selection(end), typingFormat = null)
    val next = matches(document, find).firstOrNull { it.range.start >= end }
    return CommandResult(if (next == null) replaced else replaced.copy(selection = Selection.of(next.range)))
}

private fun replaceAll(state: EditorState, args: CommandArgs): CommandResult? {
    val find = args.expect<CommandArgs.Find>()
    val all = matches(state.document, find)
    if (all.isEmpty()) return null
    // De atrás hacia delante para que los offsets anteriores sigan siendo válidos.
    val document = all.asReversed().fold(state.document) { current, match -> current.replaceMatch(match, find) }
    return CommandResult(state.copy(document = document, typingFormat = null))
}

internal fun searchCommands(): List<Command> = listOf(
    command("edicion.buscarSiguiente", "Buscar siguiente", "Ctrl+F", execute = ::findNext),
    command("edicion.reemplazar", "Reemplazar", "Ctrl+H", execute = ::replaceOne),
    command("edicion.reemplazarTodo", "Reemplazar todo", execute = ::replaceAll),
)
