package com.amaranto.core.engine.style

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.paragraph.updateParagraphs
import com.amaranto.core.model.edit.updateSpans
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleType

private fun apply(state: EditorState, args: CommandArgs): CommandResult? {
    val style = state.document.styles[args.expect<CommandArgs.Text>().value] ?: return null
    if (style.type == StyleType.PARAGRAPH) {
        return state.updateParagraphs {
            it.copy(styleId = style.id, properties = ParagraphProperties(numbering = it.properties.numbering))
        }
    }
    if (state.selection.isCollapsed) {
        val caret = state.caretFormat() ?: return null
        return CommandResult(state.copy(typingFormat = caret.copy(styleId = style.id)))
    }
    val document = state.document.updateSpans(state.selection.range) { span ->
        span.paragraph.mapRuns(span.start, span.end) { it.copy(styleId = style.id) }
    }
    return CommandResult(state.copy(document = document))
}

private fun save(state: EditorState, style: Style): CommandResult {
    val styles = state.document.styles
    require(style.id.isNotBlank() && style.name.isNotBlank()) { "El estilo necesita id y nombre" }
    require(style.basedOn == null || styles[style.basedOn!!] != null) { "El estilo base no existe" }
    require(!styles.createsCycle(style)) { "La herencia del estilo forma un ciclo" }
    return CommandResult(state.copy(document = state.document.copy(styles = styles.put(style))))
}

internal fun styleCommands(): List<Command> = listOf(
    command(
        "estilo.aplicar",
        "Aplicar estilo",
        values = { state -> state.paragraphTargets().map { it.paragraph.styleId }.toSet() },
        execute = ::apply,
    ),
    command("estilo.crear", "Crear estilo") { state, args ->
        val style = args.expect<CommandArgs.StyleDefinition>().style
        if (state.document.styles[style.id] != null) null else save(state, style)
    },
    command("estilo.actualizar", "Modificar estilo") { state, args ->
        val style = args.expect<CommandArgs.StyleDefinition>().style
        if (state.document.styles[style.id] == null) null else save(state, style)
    },
)
