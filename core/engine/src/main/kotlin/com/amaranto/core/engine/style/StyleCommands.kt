package com.amaranto.core.engine.style

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.paragraph.updateParagraphs
import com.amaranto.core.engine.TypingFormat
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.edit.updateSpans
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.StyleCatalog
import com.amaranto.core.model.style.StyleNames
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleType

private fun apply(state: EditorState, args: CommandArgs): CommandResult? {
    val id = args.expect<CommandArgs.Text>().value
    // Un estilo del catálogo que el documento aún no tiene se añade al aplicarlo.
    val known = state.document.styles[id]
    val style = known ?: StyleCatalog.find(id) ?: return null
    val state = if (known == null) state.withStyle(style) else state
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

private fun EditorState.withStyle(style: Style): EditorState =
    copy(document = document.copy(styles = document.styles.put(style)))

/** El formato directo de carácter en el cursor o en el principio de la selección. */
private fun EditorState.directFormat(): CharFormat? {
    if (selection.isCollapsed) return caretFormat()?.format
    val span = document.paragraphSpans(selection.range).firstOrNull() ?: return null
    return span.paragraph.runsBetween(span.start, span.end).firstOrNull()?.format ?: span.paragraph.markFormat
}

/** Pone [id] como estilo de carácter de la selección (o del próximo texto) y quita el formato directo. */
private fun EditorState.applyCharacterStyle(id: String?, clearDirect: Boolean): CommandResult? {
    if (selection.isCollapsed) {
        val caret = caretFormat() ?: return null
        return CommandResult(copy(typingFormat = TypingFormat(if (clearDirect) CharFormat() else caret.format, id)))
    }
    val updated = document.updateSpans(selection.range) { span ->
        span.paragraph.mapRuns(span.start, span.end) {
            it.copy(styleId = id, format = if (clearDirect) CharFormat() else it.format)
        }
    }
    return CommandResult(copy(document = updated))
}

private fun createCharacterStyle(state: EditorState, args: CommandArgs): CommandResult? {
    val name = StyleNames.clean(args.expect<CommandArgs.Text>().value) ?: return null
    val format = state.directFormat()?.takeIf { it != CharFormat() } ?: return null
    val styles = state.document.styles
    val style = Style(StyleNames.idFor(name, styles.styles.keys), name, StyleType.CHARACTER, charFormat = format)
    return state.withStyle(style).applyCharacterStyle(style.id, clearDirect = true)
}

private fun createParagraphStyle(state: EditorState, args: CommandArgs): CommandResult? {
    val name = StyleNames.clean(args.expect<CommandArgs.Text>().value) ?: return null
    val source = state.paragraphTargets().firstOrNull()?.paragraph ?: return null
    val styles = state.document.styles
    val id = StyleNames.idFor(name, styles.styles.keys)
    val style = Style(
        id = id,
        name = name,
        basedOn = source.styleId.takeIf { styles[it] != null },
        nextStyleId = id,
        charFormat = source.runs.firstOrNull()?.format ?: source.markFormat,
        paragraphProperties = source.properties.copy(numbering = null),
    )
    val ready = state.withStyle(style)
    return ready.updateParagraphs {
        it.copy(styleId = id, properties = ParagraphProperties(numbering = it.properties.numbering))
    }
}

private fun redefine(state: EditorState, args: CommandArgs): CommandResult? {
    val style = state.document.styles[args.expect<CommandArgs.Text>().value] ?: return null
    val direct = state.directFormat() ?: return null
    val updated = if (style.type == StyleType.CHARACTER) {
        style.copy(charFormat = direct.over(style.charFormat))
    } else {
        val source = state.paragraphTargets().firstOrNull()?.paragraph ?: return null
        style.copy(
            charFormat = (source.runs.firstOrNull()?.format ?: source.markFormat).over(style.charFormat),
            paragraphProperties = source.properties.copy(numbering = null).over(style.paragraphProperties),
        )
    }
    return if (updated == style) null else save(state, updated)
}

private fun save(state: EditorState, style: Style): CommandResult {
    val styles = state.document.styles
    require(style.id.isNotBlank() && style.name.isNotBlank()) { "El estilo necesita id y nombre" }
    require(style.basedOn == null || styles[style.basedOn!!] != null) { "El estilo base no existe" }
    require(!styles.createsCycle(style)) { "La herencia del estilo forma un ciclo" }
    return CommandResult(state.copy(document = state.document.copy(styles = styles.put(style))))
}

/** Solo se borran los estilos propios: los integrados y los del catálogo se quedan. */
fun canDeleteStyle(id: String): Boolean = StyleSheet.builtIn()[id] == null && StyleCatalog.find(id) == null

/** Borra un estilo propio. Lo que lo usaba pasa a su estilo base. */
private fun delete(state: EditorState, args: CommandArgs): CommandResult? {
    val id = args.expect<CommandArgs.Text>().value
    val style = state.document.styles[id] ?: return null
    if (!canDeleteStyle(id)) return null
    val isParagraph = style.type == StyleType.PARAGRAPH
    val heir = style.basedOn?.takeIf { it != id && state.document.styles[it] != null }
    val fallback = heir ?: StyleSheet.NORMAL
    val document = state.document.mapAllParagraphs { paragraph ->
        val base = if (isParagraph && paragraph.styleId == id) paragraph.copy(styleId = fallback) else paragraph
        if (isParagraph || base.runs.none { it.styleId == id }) {
            base
        } else {
            base.copy(runs = base.runs.map { if (it.styleId == id) it.copy(styleId = heir) else it })
        }
    }
    val styles = (document.styles.styles - id).mapValues { (_, other) ->
        other.copy(
            basedOn = if (other.basedOn == id) heir else other.basedOn,
            nextStyleId = if (other.nextStyleId == id) fallback else other.nextStyleId,
        )
    }
    val typing = state.typingFormat?.takeUnless { it.styleId == id }
    return CommandResult(
        state.copy(document = document.copy(styles = document.styles.copy(styles = styles)), typingFormat = typing),
    )
}

internal fun styleCommands(): List<Command> = listOf(
    command(
        "estilo.aplicar",
        "Aplicar estilo",
        values = { state -> state.paragraphTargets().map { it.paragraph.styleId }.toSet() },
        execute = ::apply,
    ),
    command("estilo.quitarCaracter", "Quitar estilo de carácter") { state, _ ->
        val styled = if (state.selection.isCollapsed) {
            state.caretFormat()?.styleId != null
        } else {
            state.document.paragraphSpans(state.selection.range)
                .any { span -> span.paragraph.runsBetween(span.start, span.end).any { it.styleId != null } }
        }
        if (styled) state.applyCharacterStyle(null, clearDirect = false) else null
    },
    command("estilo.crearDeCaracter", "Crear estilo de carácter desde la selección", execute = ::createCharacterStyle),
    command("estilo.crearDeParrafo", "Crear estilo de párrafo desde este párrafo", execute = ::createParagraphStyle),
    command("estilo.redefinir", "Actualizar el estilo con el formato actual", execute = ::redefine),
    command("estilo.eliminar", "Eliminar estilo", execute = ::delete),
    command("estilo.crear", "Crear estilo") { state, args ->
        val style = args.expect<CommandArgs.StyleDefinition>().style
        if (state.document.styles[style.id] != null) null else save(state, style)
    },
    command("estilo.actualizar", "Modificar estilo") { state, args ->
        val style = args.expect<CommandArgs.StyleDefinition>().style
        if (state.document.styles[style.id] == null) null else save(state, style)
    },
)
