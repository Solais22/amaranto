package com.amaranto.core.engine.text

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.TypingFormat
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.Grouping
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.paragraph.autoList
import com.amaranto.core.engine.paragraph.listRef
import com.amaranto.core.engine.paragraph.removeNumbering
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.edit.EditResult
import com.amaranto.core.model.edit.deleteRange
import com.amaranto.core.model.edit.insertText
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.edit.splitParagraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.text.Graphemes
import com.amaranto.core.model.text.substringByCodePoints

/** Escribe [text] sobre la selección; cada salto de línea crea un párrafo. */
internal fun EditorState.type(text: String): EditorState {
    val inherited = inheritedFormat()
    val base = deleteSelection()
    var result = EditResult(base.document, base.selection.start)
    text.replace("\r\n", "\n").split('\n').forEachIndexed { index, line ->
        if (index > 0) result = result.document.splitParagraph(result.position)
        if (line.isNotEmpty()) {
            result = result.document.insertText(result.position, line, inherited.format, inherited.styleId)
        }
    }
    return base.after(result)
}

/** Formato del texto nuevo; sobre una selección hereda el de su primer carácter. */
private fun EditorState.inheritedFormat(): TypingFormat {
    if (!selection.isCollapsed) {
        val span = document.paragraphSpans(selection.range).firstOrNull { it.start < it.end }
        val run = span?.paragraph?.runsBetween(span.start, span.end)?.firstOrNull()
        if (run != null) return TypingFormat(run.format, run.styleId)
    }
    return caretFormat() ?: TypingFormat()
}

private fun insertText(state: EditorState, args: CommandArgs): CommandResult? {
    val text = args.expect<CommandArgs.Text>().value
    if (text.isEmpty()) return null
    val next = state.type(text)
    val grouping = if ('\n' in text) Grouping.None else Grouping.Typing(text)
    val list = if (text == " " && state.selection.isCollapsed) next.autoList() else null
    return CommandResult(next, grouping, followUp = list)
}

/**
 * Sustituye un tramo por otro texto, que es lo que hace un teclado al componer o corregir.
 * Dentro de un párrafo solo cambia lo que de verdad es distinto, para conservar el formato
 * del resto.
 */
private fun replaceText(state: EditorState, args: CommandArgs): CommandResult? {
    val request = args.expect<CommandArgs.Replace>()
    var from = request.range.start
    var to = request.range.end
    var insert = request.text.replace("\r\n", "\n")
    var kept = 0
    val paragraph = state.document.paragraphAt(from)
    if (paragraph != null && '\n' !in insert && from.copy(offset = 0) == to.copy(offset = 0)) {
        val old = paragraph.text.substringByCodePoints(from.offset, to.offset).codePoints().toArray()
        val new = insert.codePoints().toArray()
        val shortest = minOf(old.size, new.size)
        var prefix = 0
        while (prefix < shortest && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < shortest - prefix && old[old.size - 1 - suffix] == new[new.size - 1 - suffix]) suffix++
        from = from.copy(offset = from.offset + prefix)
        to = to.copy(offset = to.offset - suffix)
        insert = String(new, prefix, new.size - prefix - suffix)
        kept = suffix
    }
    if (from == to && insert.isEmpty()) {
        val end = Selection(from.copy(offset = from.offset + kept))
        if (state.selection == end) return null
        return CommandResult(state.copy(selection = end, typingFormat = null))
    }
    // El formato elegido a mano solo vale si se escribe justo donde está el cursor.
    val typing = state.typingFormat.takeIf { state.selection == Selection(from) }
    val base = state.copy(selection = Selection(from, to), typingFormat = typing)
    var next = if (insert.isEmpty()) base.deleteSelection() else base.type(insert)
    if (kept > 0) {
        val cursor = next.selection.start
        next = next.copy(selection = Selection(cursor.copy(offset = cursor.offset + kept)))
    }
    val grouping = if ('\n' in insert) Grouping.None else Grouping.Typing(insert)
    val list = if (insert == " " && request.range.isEmpty) next.autoList() else null
    return CommandResult(next, grouping, followUp = list)
}

private fun newParagraph(state: EditorState): CommandResult {
    val base = state.deleteSelection()
    val cursor = base.selection.start
    val paragraph = base.document.paragraphAt(cursor)
    val ref = paragraph?.let { base.listRef(it) }
    // Enter en un elemento de lista vacío sube de nivel o sale de la lista.
    if (paragraph != null && paragraph.length == 0 && ref != null) {
        val updated = if (ref.level > 0) {
            paragraph.copy(properties = paragraph.properties.copy(numbering = ref.copy(level = ref.level - 1)))
        } else {
            base.removeNumbering(paragraph)
        }
        return CommandResult(base.copy(document = base.document.replaceParagraph(cursor, updated)))
    }
    val split = base.after(base.document.splitParagraph(cursor))
    // El formato elegido a mano sigue vigente en la línea nueva.
    return CommandResult(split.copy(typingFormat = base.typingFormat))
}

private fun EditorState.moveTo(position: DocPosition) =
    CommandResult(copy(selection = Selection(position), typingFormat = null))

private fun EditorState.erase(from: DocPosition, to: DocPosition, grouping: Grouping) =
    CommandResult(after(document.deleteRange(DocRange(from, to))), grouping)

/** Quita el bloque [index] del contenedor del cursor. */
private fun EditorState.removeBlock(index: Int, cursor: DocPosition): CommandResult {
    val updated = document.replaceInContainer(selection.start, index, index + 1, emptyList())
    return CommandResult(after(EditResult(updated, updated.clamp(cursor))))
}

private fun deleteBackward(state: EditorState): CommandResult? {
    if (!state.selection.isCollapsed) return CommandResult(state.deleteSelection())
    val document = state.document
    val position = state.selection.start
    val block = document.blockAt(position)
    val index = position.localIndex

    if (position.offset > 0) {
        return when (block) {
            is Paragraph -> {
                val from = Graphemes.previousBoundary(block.text, position.offset)
                state.erase(position.copy(offset = from), position, Grouping.Deleting)
            }
            is Table -> state.moveTo(document.positionAtEnd(position.blockIndex))
            else -> state.erase(position.copy(offset = 0), position, Grouping.None)
        }
    }
    if (block is Paragraph && block.properties.numbering.let { it != null && it.numId != 0 }) {
        val updated = state.removeNumbering(block)
        return CommandResult(state.copy(document = document.replaceParagraph(position, updated)))
    }
    if (index == 0) return null
    return when (val previous = document.containerBlock(position, index - 1)) {
        is Paragraph -> {
            val end = position.at(index - 1, previous.length)
            if (block is Paragraph) state.erase(end, position, Grouping.Deleting) else state.moveTo(end)
        }
        is Table -> {
            val inside = document.positionAtEnd(index - 1)
            val removable = block is Paragraph && block.length == 0 && index < document.blockCount - 1
            if (removable) state.removeBlock(index, inside) else state.moveTo(inside)
        }
        else -> state.removeBlock(index - 1, position.at(index - 1, 0))
    }
}

private fun deleteForward(state: EditorState): CommandResult? {
    if (!state.selection.isCollapsed) return CommandResult(state.deleteSelection())
    val document = state.document
    val position = state.selection.start
    val block = document.blockAt(position)
    val index = position.localIndex

    if (position.offset < block.positionLength) {
        return when (block) {
            is Paragraph -> {
                val to = Graphemes.nextBoundary(block.text, position.offset)
                state.erase(position, position.copy(offset = to), Grouping.Deleting)
            }
            is Table -> state.moveTo(document.positionAtStart(position.blockIndex))
            else -> state.erase(position, position.copy(offset = 1), Grouping.None)
        }
    }
    if (index >= document.containerSize(position) - 1) return null
    return when (val next = document.containerBlock(position, index + 1)) {
        is Paragraph -> {
            val start = position.at(index + 1, 0)
            if (block is Paragraph) state.erase(position, start, Grouping.Deleting) else state.moveTo(start)
        }
        is Table -> {
            if (block is Paragraph && block.length == 0) {
                val updated = document.replaceBlocks(index, index + 1, emptyList())
                CommandResult(state.after(EditResult(updated, updated.positionAtStart(index))))
            } else {
                state.moveTo(document.positionAtStart(index + 1))
            }
        }
        else -> state.removeBlock(index + 1, position)
    }
}

internal fun textCommands(): List<Command> = listOf(
    command("edicion.escribirTexto", "Escribir texto", execute = ::insertText),
    command("edicion.sustituirTexto", "Sustituir texto", execute = ::replaceText),
    command("edicion.nuevoParrafo", "Nuevo párrafo", "Enter") { state, _ -> newParagraph(state) },
    command("edicion.borrarAtras", "Borrar hacia atrás", "Backspace") { state, _ -> deleteBackward(state) },
    command("edicion.borrarAdelante", "Borrar hacia delante", "Delete") { state, _ -> deleteForward(state) },
)
