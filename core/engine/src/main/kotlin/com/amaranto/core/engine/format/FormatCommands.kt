package com.amaranto.core.engine.format

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.FormatClipboard
import com.amaranto.core.engine.TypingFormat
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.command.toggleOf
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.edit.updateSpans
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.VerticalPosition
import com.amaranto.core.model.text.Boundaries

/** Formatos efectivos (tras la cascada de estilos) presentes en la selección. */
internal fun EditorState.effectiveFormats(): List<CharFormat> {
    val styles = document.styles
    if (selection.isCollapsed) {
        val position = selection.start
        val paragraph = document.paragraphAt(position) ?: return emptyList()
        val caret = caretFormat() ?: return emptyList()
        return listOf(styles.resolveCharFormat(caret.format, caret.styleId, paragraph.styleId))
    }
    val spans = document.paragraphSpans(selection.range)
    val fromRuns = spans.flatMap { span ->
        span.paragraph.runsBetween(span.start, span.end)
            .map { styles.resolveCharFormat(it.format, it.styleId, span.paragraph.styleId) }
    }
    return fromRuns.ifEmpty {
        spans.map { styles.resolveCharFormat(it.paragraph.markFormat, null, it.paragraph.styleId) }
    }
}

/** Cambia los runs seleccionados o, sin selección, el formato del próximo texto. */
private fun EditorState.updateRuns(
    mark: (CharFormat) -> CharFormat,
    run: (Run) -> Run = { it.copy(format = mark(it.format)) },
    caret: (TypingFormat) -> TypingFormat = { it.copy(format = mark(it.format)) },
): CommandResult? {
    if (selection.isCollapsed) {
        val current = caretFormat() ?: return null
        return CommandResult(copy(typingFormat = caret(current)))
    }
    val updated = document.updateSpans(selection.range) { span ->
        val paragraph = span.paragraph.mapRuns(span.start, span.end, run)
        if (span.coversWhole) paragraph.copy(markFormat = mark(paragraph.markFormat)) else paragraph
    }
    return CommandResult(copy(document = updated))
}

private fun toggle(
    id: String,
    title: String,
    shortcut: String?,
    isOn: (CharFormat) -> Boolean,
    set: CharFormat.(Boolean) -> CharFormat,
): Command {
    fun current(state: EditorState) = state.effectiveFormats().toggleOf(isOn)
    return command(id, title, shortcut, toggle = ::current) { state, _ ->
        val enable = current(state) != ToggleState.ON
        state.updateRuns(mark = { it.set(enable) })
    }
}

private fun valueCommand(
    id: String,
    title: String,
    read: (CharFormat) -> String,
    write: (CharFormat, CommandArgs) -> CharFormat,
): Command = command(id, title, values = { state -> state.effectiveFormats().map(read).toSet() }) { state, args ->
    state.updateRuns(mark = { write(it, args) })
}

private fun copyFormat(state: EditorState): CommandResult? {
    val position = state.selection.start
    val span = state.document.paragraphSpans(state.selection.range).firstOrNull() ?: return null
    val run = if (state.selection.isCollapsed) {
        span.paragraph.runAt(position.offset)
    } else {
        span.paragraph.runsBetween(span.start, span.end).firstOrNull()
    }
    val copied = FormatClipboard(
        charFormat = run?.format ?: span.paragraph.markFormat,
        characterStyleId = run?.styleId,
        paragraphStyleId = span.paragraph.styleId,
        paragraphProperties = span.paragraph.properties,
    )
    return CommandResult(state.copy(formatClipboard = copied))
}

private fun pasteFormat(state: EditorState): CommandResult? {
    val copied = state.formatClipboard ?: return null
    if (state.selection.isCollapsed) {
        val typing = TypingFormat(copied.charFormat, copied.characterStyleId)
        return CommandResult(state.copy(typingFormat = typing))
    }
    val updated = state.document.updateSpans(state.selection.range) { span ->
        var paragraph = span.paragraph.mapRuns(span.start, span.end) {
            it.copy(format = copied.charFormat, styleId = copied.characterStyleId)
        }
        // El formato de párrafo solo se aplica a párrafos seleccionados por completo.
        if (span.coversWhole) {
            paragraph = paragraph.copy(
                styleId = copied.paragraphStyleId,
                properties = copied.paragraphProperties,
                markFormat = copied.charFormat,
            )
        }
        paragraph
    }
    return CommandResult(state.copy(document = updated))
}

private enum class LetterCase { UPPER, LOWER, CAPITALIZE }

private fun changeCase(state: EditorState, mode: LetterCase): CommandResult {
    val selection = state.selection
    var end = selection.end
    val updated = state.document.updateSpans(selection.range) { span ->
        val text = span.paragraph.text
        var wordStart = span.start == 0 ||
            !Boundaries.isWordCodePoint(text.codePointBefore(text.offsetByCodePoints(0, span.start)))
        val runs = span.paragraph.runsBetween(span.start, span.end).map { run ->
            if (run.field != null) return@map run
            val changed = when (mode) {
                LetterCase.UPPER -> run.text.uppercase()
                LetterCase.LOWER -> run.text.lowercase()
                LetterCase.CAPITALIZE -> buildString {
                    run.text.codePoints().forEach { cp ->
                        val letter = String(Character.toChars(cp))
                        append(if (wordStart) letter.uppercase() else letter.lowercase())
                        // Un apóstrofo no cambia el estado: ni parte palabras ni las abre.
                        if (cp != '\''.code && cp != '’'.code) wordStart = !Boundaries.isWordCodePoint(cp)
                    }
                }
            }
            run.copy(text = changed)
        }
        val result = span.paragraph.replaceRange(span.start, span.end, runs)
        // Algunos cambios alteran la longitud (ß → SS): se corrige el final de la selección.
        if (span.position.copy(offset = end.offset) == end) {
            end = end.copy(offset = span.end + result.length - span.paragraph.length)
        }
        result
    }
    val forward = selection.anchor <= selection.focus
    fun order(start: DocPosition, finish: DocPosition) =
        if (forward) Selection(start, finish) else Selection(finish, start)
    return CommandResult(state.copy(document = updated, selection = order(selection.start, end)))
}

private fun caseCommand(id: String, title: String, mode: LetterCase): Command =
    command(id, title, enabled = { !it.selection.isCollapsed }) { state, _ -> changeCase(state, mode) }

internal fun formatCommands(): List<Command> = listOf(
    toggle("format.bold", "Negrita", "Ctrl+B", { it.bold == true }) { copy(bold = it) },
    toggle("format.italic", "Cursiva", "Ctrl+I", { it.italic == true }) { copy(italic = it) },
    toggle("format.underline", "Subrayado", "Ctrl+U", { it.underline == true }) { copy(underline = it) },
    toggle("format.strikethrough", "Tachado", "Ctrl+Shift+X", { it.strikethrough == true }) {
        copy(strikethrough = it)
    },
    toggle("format.allCaps", "Mayúsculas", null, { it.allCaps == true }) { copy(allCaps = it) },
    toggle("format.superscript", "Superíndice", "Ctrl+Shift+=",
        { it.verticalPosition == VerticalPosition.SUPERSCRIPT }) {
        copy(verticalPosition = if (it) VerticalPosition.SUPERSCRIPT else VerticalPosition.BASELINE)
    },
    toggle("format.subscript", "Subíndice", "Ctrl+=", { it.verticalPosition == VerticalPosition.SUBSCRIPT }) {
        copy(verticalPosition = if (it) VerticalPosition.SUBSCRIPT else VerticalPosition.BASELINE)
    },
    valueCommand("format.fontFamily", "Fuente", { it.fontFamily.orEmpty() }) { format, args ->
        format.copy(fontFamily = args.expect<CommandArgs.Text>().value)
    },
    valueCommand("format.fontSize", "Tamaño de fuente (en medios puntos)",
        { it.fontSizeHalfPoints.toString() }) { format, args ->
        val size = args.expect<CommandArgs.Number>().value
        require(size in 2..3276) { "Tamaño de fuente no válido: $size" }
        format.copy(fontSizeHalfPoints = size)
    },
    valueCommand("format.color", "Color de fuente", { it.color?.toString() ?: "auto" }) { format, args ->
        format.copy(color = args.expect<CommandArgs.Color>().argb)
    },
    valueCommand("format.highlight", "Color de resaltado", { it.highlight?.toString() ?: "none" }) { format, args ->
        format.copy(highlight = args.expect<CommandArgs.Color>().argb)
    },
    command("format.clear", "Borrar formato", "Ctrl+Space") { state, _ ->
        state.updateRuns(
            mark = { CharFormat() },
            run = { it.copy(format = CharFormat(), styleId = null) },
            caret = { TypingFormat() },
        )
    },
    command("format.copy", "Copiar formato", "Ctrl+Shift+C") { state, _ -> copyFormat(state) },
    command("format.paste", "Pegar formato", "Ctrl+Shift+V",
        enabled = { it.formatClipboard != null }) { state, _ -> pasteFormat(state) },
    caseCommand("format.uppercase", "Cambiar a mayúsculas", LetterCase.UPPER),
    caseCommand("format.lowercase", "Cambiar a minúsculas", LetterCase.LOWER),
    caseCommand("format.capitalize", "Poner en mayúscula cada palabra", LetterCase.CAPITALIZE),
)
