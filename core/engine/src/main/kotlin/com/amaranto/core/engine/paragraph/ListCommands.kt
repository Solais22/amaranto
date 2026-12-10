package com.amaranto.core.engine.paragraph

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.toggleOf
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.NumberFormat
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.StyleSheet

/** Referencia de lista efectiva del párrafo, o null si no está en una lista. */
internal fun EditorState.listRef(paragraph: Paragraph): NumberingRef? =
    effective(paragraph).numbering?.takeIf { it.numId != 0 }

/** Saca el párrafo de su lista, aunque la numeración venga del estilo. */
internal fun EditorState.removeNumbering(paragraph: Paragraph): Paragraph {
    val fromStyle = document.styles
        .resolveParagraphProperties(paragraph.properties.copy(numbering = null), paragraph.styleId)
        .numbering
    val value = if (fromStyle != null) NumberingRef(0) else null
    return paragraph.copy(properties = paragraph.properties.copy(numbering = value))
}

/** Convierte los párrafos seleccionados en lista, continuando la anterior si es del mismo tipo. */
private fun EditorState.applyList(kind: ListKind): CommandResult {
    val first = paragraphTargets().firstOrNull() ?: return CommandResult(this)
    val index = first.position.localIndex
    val previous = if (index == 0) null else document.containerBlock(first.position, index - 1) as? Paragraph
    val neighbour = previous?.let { listRef(it) }?.takeIf { document.numbering.kindOf(it.numId) == kind }
    val (numbering, numId) = if (neighbour != null) {
        document.numbering to neighbour.numId
    } else {
        document.numbering.addList(kind)
    }
    return copy(document = document.copy(numbering = numbering)).updateParagraphs { paragraph ->
        val level = listRef(paragraph)?.level ?: 0
        paragraph.copy(properties = paragraph.properties.copy(numbering = NumberingRef(numId, level)))
    }
}

/** Convierte "- ", "* ", "1. ", "1) " o "a) " al inicio de un párrafo Normal en una lista. */
internal fun EditorState.autoList(): EditorState? {
    val cursor = selection.start
    val paragraph = document.paragraphAt(cursor) ?: return null
    if (paragraph.styleId != StyleSheet.NORMAL || listRef(paragraph) != null) return null
    val typed = paragraph.text.substring(0, paragraph.text.offsetByCodePoints(0, cursor.offset))
    val kind = when (typed) {
        "- ", "* " -> ListKind.BULLET
        "1. ", "1) " -> ListKind.DECIMAL
        "a) " -> ListKind.LOWER_LETTER
        else -> return null
    }
    val start = cursor.copy(offset = 0)
    val trimmed = document.replaceParagraph(cursor, paragraph.deleteRange(0, cursor.offset))
    return copy(document = trimmed, selection = Selection(start), typingFormat = null).applyList(kind).state
}

private fun listToggle(id: String, title: String, kind: ListKind, shortcut: String? = null): Command {
    fun current(state: EditorState) = state.paragraphTargets().toggleOf { span ->
        state.listRef(span.paragraph)?.let { state.document.numbering.kindOf(it.numId) } == kind
    }
    return command(id, title, shortcut, toggle = ::current) { state, _ ->
        if (current(state) == ToggleState.ON) {
            state.updateParagraphs { state.removeNumbering(it) }
        } else {
            state.applyList(kind)
        }
    }
}

private fun EditorState.currentListRef(): NumberingRef? =
    paragraphTargets().firstOrNull()?.let { listRef(it.paragraph) }

/** Reinicia la numeración desde el párrafo actual (por defecto en 1). */
private fun restart(state: EditorState, args: CommandArgs): CommandResult? {
    val ref = state.currentListRef() ?: return null
    val value = (args as? CommandArgs.Number)?.value ?: 1
    require(value >= 0) { "El valor inicial no puede ser negativo" }
    val from: DocPosition = state.paragraphTargets().first().position
    val (numbering, numId) = state.document.numbering.restart(ref.numId, ref.level, value)
    val last = state.document.blockCount - 1
    val rest = state.document.paragraphSpans(
        DocRange(DocPosition(0, 0), DocPosition(last, state.document.block(last).positionLength)),
    ).filter { it.position >= from }
    var document = state.document.copy(numbering = numbering)
    for (span in rest) {
        val own = state.listRef(span.paragraph) ?: continue
        if (own.numId != ref.numId) continue
        val properties = span.paragraph.properties.copy(numbering = own.copy(numId = numId))
        document = document.replaceParagraph(span.position, span.paragraph.copy(properties = properties))
    }
    return CommandResult(state.copy(document = document))
}

/** Los formatos de numeración que se ofrecen: nombre → formato y texto (`%n` se cambia por el contador). */
object ListFormats {
    val all: Map<String, Pair<NumberFormat, String>> = linkedMapOf(
        "1." to (NumberFormat.DECIMAL to "%n."),
        "1)" to (NumberFormat.DECIMAL to "%n)"),
        "a)" to (NumberFormat.LOWER_LETTER to "%n)"),
        "A." to (NumberFormat.UPPER_LETTER to "%n."),
        "i." to (NumberFormat.LOWER_ROMAN to "%n."),
        "I." to (NumberFormat.UPPER_ROMAN to "%n."),
        "•" to (NumberFormat.BULLET to "•"),
        "–" to (NumberFormat.BULLET to "–"),
        "✓" to (NumberFormat.BULLET to "✓"),
        "➤" to (NumberFormat.BULLET to "➤"),
    )
}

/** Cambia cómo se numera el nivel donde está el cursor. El nombre es una clave de [ListFormats]. */
private fun levelFormat(state: EditorState, args: CommandArgs): CommandResult? {
    val ref = state.currentListRef() ?: return null
    val (format, pattern) = ListFormats.all[(args as? CommandArgs.Text)?.value] ?: return null
    val text = pattern.replace("%n", "%${ref.level + 1}")
    val numbering = state.document.numbering.withLevelFormat(ref.numId, ref.level, format, text) ?: return null
    return CommandResult(state.copy(document = state.document.copy(numbering = numbering)))
}

internal fun listCommands(): List<Command> = listOf(
    listToggle("parrafo.listaMultinivel", "Lista de esquema", ListKind.OUTLINE),
    command("parrafo.formatoLista", "Formato de la lista", enabled = { it.currentListRef() != null }, execute = ::levelFormat),
    listToggle("parrafo.vinetas", "Viñetas", ListKind.BULLET, "Ctrl+Shift+L"),
    listToggle("parrafo.numeracion", "Lista numerada", ListKind.DECIMAL),
    listToggle("parrafo.letras", "Lista con letras", ListKind.LOWER_LETTER),
    command(
        "parrafo.reiniciarNumeracion",
        "Reiniciar numeración",
        enabled = { it.currentListRef() != null },
        execute = ::restart,
    ),
)
