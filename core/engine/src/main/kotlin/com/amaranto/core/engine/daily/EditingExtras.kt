package com.amaranto.core.engine.daily

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.review.mapParagraphs
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.StyleSheet

/** Índices (dentro de su contenedor) de los bloques seleccionados. */
private fun EditorState.touched(): IntRange? =
    if (selection.start.inSameContainer(selection.end)) selection.start.localIndex..selection.end.localIndex else null

/** Un documento importado puede no traer los estilos de título: se añaden los que hagan falta. */
private fun EditorState.withHeadingStyles(): EditorState {
    val used = Titles.filter { id -> document.styles[id] == null }
    if (used.isEmpty()) return this
    val builtIn = StyleSheet.builtIn()
    val styles = used.fold(document.styles) { sheet, id -> sheet.put(builtIn[id]!!) }
    return copy(document = document.copy(styles = styles))
}

private fun EditorState.editParagraphs(change: (Paragraph) -> Paragraph): CommandResult? {
    val range = touched() ?: return null
    if (trackChanges) return null
    var result = document
    for (index in range) {
        val block = result.containerBlock(selection.start, index) as? Paragraph ?: continue
        val changed = change(block)
        if (changed != block) result = result.replaceInContainer(selection.start, index, index + 1, listOf(changed))
    }
    return if (result == document) null else CommandResult(copy(document = result, typingFormat = null))
}

private val Titles = listOf("Heading1", "Heading2", "Heading3")

private fun promote(paragraph: Paragraph): Paragraph = when (val level = Titles.indexOf(paragraph.styleId)) {
    -1 -> paragraph.copy(styleId = Titles.last())
    0 -> paragraph
    else -> paragraph.copy(styleId = Titles[level - 1])
}

private fun demote(paragraph: Paragraph): Paragraph = when (val level = Titles.indexOf(paragraph.styleId)) {
    -1 -> paragraph
    Titles.lastIndex -> paragraph.copy(styleId = StyleSheet.NORMAL)
    else -> paragraph.copy(styleId = Titles[level + 1])
}

private fun duplicate(state: EditorState): CommandResult? {
    val range = state.touched() ?: return null
    if (state.trackChanges) return null
    val at = state.selection.start
    val copies = range.map { state.document.containerBlock(at, it) }
    val document = state.document.replaceInContainer(at, range.last + 1, range.last + 1, copies)
    return CommandResult(state.copy(document = document, typingFormat = null))
}

/** Deja un solo espacio donde había varios, sin tocar el formato del resto. */
private fun singleSpaces(paragraph: Paragraph): Paragraph =
    Regex(" {2,}").findAll(paragraph.text).toList().asReversed().fold(paragraph) { current, match ->
        // El párrafo cuenta en puntos de código y la expresión en unidades UTF-16: un emoji ocupa dos.
        val from = current.text.codePointCount(0, match.range.first) + 1
        current.replaceRange(from, from + match.value.length - 1, emptyList())
    }

private fun collapseSpaces(state: EditorState): CommandResult? {
    if (state.trackChanges) return null
    val document = state.document.mapParagraphs(::singleSpaces)
    if (document == state.document) return null
    return CommandResult(state.copy(document = document, selection = Selection(document.startPosition), typingFormat = null))
}

/** Quita las líneas en blanco del cuerpo, salvo las que separan tablas o abren página. */
private fun removeEmpty(state: EditorState): CommandResult? {
    if (state.trackChanges) return null
    val sections = state.document.sections.map { section ->
        val blocks = section.blocks
        val kept = blocks.filterIndexed { index, block ->
            block !is Paragraph || block.runs.isNotEmpty() || block.properties.pageBreakBefore == true ||
                index == blocks.lastIndex || (blocks.getOrNull(index - 1) is Table && blocks[index + 1] is Table)
        }
        if (kept.size == blocks.size) section else section.copy(blocks = kept)
    }
    if (sections == state.document.sections) return null
    val document = state.document.copy(sections = sections)
    return CommandResult(state.copy(document = document, selection = Selection(document.startPosition), typingFormat = null))
}

internal fun editingExtraCommands(): List<Command> = listOf(
    command("parrafo.promover", "Subir nivel de título") { state, _ -> state.withHeadingStyles().editParagraphs(::promote) },
    command("parrafo.degradar", "Bajar nivel de título") { state, _ -> state.withHeadingStyles().editParagraphs(::demote) },
    command("parrafo.restablecer", "Restablecer formato de párrafo") { state, _ ->
        state.editParagraphs { it.copy(properties = ParagraphProperties()) }
    },
    command("parrafo.duplicar", "Duplicar párrafo") { state, _ -> duplicate(state) },
    command("parrafo.quitarVacios", "Quitar líneas en blanco") { state, _ -> removeEmpty(state) },
    command("edicion.quitarEspaciosDobles", "Quitar espacios dobles") { state, _ -> collapseSpaces(state) },
)
