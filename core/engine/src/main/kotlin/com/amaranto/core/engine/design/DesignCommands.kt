package com.amaranto.core.engine.design

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ColorTheme
import com.amaranto.core.model.style.SpacingPreset
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSet
import com.amaranto.core.model.style.StyleSheet

/** Los estilos integrados que toman la letra y el color de los títulos. */
private val TitleStyles = listOf("Title", "Subtitle")
private val HeadingStyles = listOf("Heading1", "Heading2", "Heading3")

/** El espaciado prefijado que usa el documento, o null si es otro. */
val EditorState.spacingPreset: SpacingPreset?
    get() {
        val normal = document.styles.resolveParagraphProperties(
            document.styles[StyleSheet.NORMAL]?.paragraphProperties ?: return null,
            null,
        )
        return SpacingPreset.entries.firstOrNull {
            it.spaceAfter == normal.spaceAfter && it.lineSpacing == normal.lineSpacing
        }
    }

/** El juego de estilos que usa el documento, o null si se ha cambiado a mano. */
val EditorState.styleSet: StyleSet?
    get() {
        val styles = document.styles
        val body = styles.resolveCharFormat(CharFormat(), null, StyleSheet.NORMAL)
        val heading = styles.resolveCharFormat(CharFormat(), null, HeadingStyles.first())
        return StyleSet.entries.firstOrNull {
            it.bodyFont == body.fontFamily && it.headingFont == heading.fontFamily &&
                it.headingColor == heading.color
        }
    }

/** El tema de color de los títulos del documento, o null si tienen otros colores. */
val EditorState.colorTheme: ColorTheme?
    get() {
        val heading = document.styles.resolveCharFormat(CharFormat(), null, HeadingStyles.first())
        return ColorTheme.entries.firstOrNull { it.accent == heading.color }
    }

private fun EditorState.withStyles(changed: List<Style>): CommandResult? {
    val styles = changed.fold(document.styles) { sheet, style -> sheet.put(style) }
    if (styles == document.styles) return null
    return CommandResult(copy(document = document.copy(styles = styles)))
}

private fun applySpacing(state: EditorState, args: CommandArgs): CommandResult? {
    val name = args.expect<CommandArgs.Text>().value
    val preset = requireNotNull(SpacingPreset.entries.firstOrNull { it.name == name }) {
        "Espaciado desconocido: $name"
    }
    val normal = state.document.styles[StyleSheet.NORMAL] ?: return null
    val properties = normal.paragraphProperties.copy(
        spaceAfter = preset.spaceAfter,
        lineSpacing = preset.lineSpacing,
    )
    return state.withStyles(listOf(normal.copy(paragraphProperties = properties)))
}

private fun applyStyleSet(state: EditorState, args: CommandArgs): CommandResult? {
    val name = args.expect<CommandArgs.Text>().value
    val set = requireNotNull(StyleSet.entries.firstOrNull { it.name == name }) {
        "Juego de estilos desconocido: $name"
    }
    val styles = state.document.styles
    val changed = buildList {
        styles[StyleSheet.NORMAL]?.let {
            add(it.copy(charFormat = it.charFormat.copy(fontFamily = set.bodyFont)))
        }
        TitleStyles.mapNotNull { styles[it] }.forEach {
            add(it.copy(charFormat = it.charFormat.copy(fontFamily = set.headingFont)))
        }
        HeadingStyles.mapNotNull { styles[it] }.forEach {
            add(it.copy(charFormat = it.charFormat.copy(fontFamily = set.headingFont, color = set.headingColor)))
        }
    }
    return state.withStyles(changed)
}

private fun applyColorTheme(state: EditorState, args: CommandArgs): CommandResult? {
    val name = args.expect<CommandArgs.Text>().value
    val theme = requireNotNull(ColorTheme.entries.firstOrNull { it.name == name }) {
        "Tema de color desconocido: $name"
    }
    val styles = state.document.styles
    val changed = buildList {
        styles["Title"]?.let { add(it.copy(charFormat = it.charFormat.copy(color = theme.titleColor))) }
        styles["Subtitle"]?.let { add(it.copy(charFormat = it.charFormat.copy(color = theme.subtitleColor))) }
        HeadingStyles.mapNotNull { styles[it] }.forEach {
            add(it.copy(charFormat = it.charFormat.copy(color = theme.accent)))
        }
    }
    return state.withStyles(changed)
}

internal fun designCommands(): List<Command> = listOf(
    command(
        "diseno.espaciadoParrafo",
        "Espaciado entre párrafos",
        values = { setOf(it.spacingPreset?.name.orEmpty()) },
        execute = ::applySpacing,
    ),
    command(
        "diseno.conjuntoEstilos",
        "Juego de estilos",
        values = { setOf(it.styleSet?.name.orEmpty()) },
        execute = ::applyStyleSet,
    ),
    command(
        "diseno.temaColor",
        "Tema de color",
        values = { setOf(it.colorTheme?.name.orEmpty()) },
        execute = ::applyColorTheme,
    ),
)
