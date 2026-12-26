package com.amaranto.core.engine.text

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.edit.EditResult
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.ParagraphProperties
import java.text.Collator
import java.util.Locale

/** Baja de línea sin empezar párrafo nuevo (`w:br` en Word). */
private fun lineBreak(state: EditorState): CommandResult? {
    val format = state.caretFormat()
    val base = state.deleteSelection()
    val cursor = base.selection.start
    val paragraph = base.document.paragraphAt(cursor) ?: return null
    val updated = paragraph.insertText(cursor.offset, "\n", format?.format ?: paragraph.markFormat, format?.styleId)
    val after = cursor.copy(offset = cursor.offset + updated.length - paragraph.length)
    val next = base.after(EditResult(base.document.replaceParagraph(cursor, updated), after))
    return CommandResult(next.copy(typingFormat = base.typingFormat))
}

/** Índices de los párrafos que se pueden ordenar: dos o más seguidos, sin tablas ni saltos en medio. */
private fun sortRange(state: EditorState): IntRange? {
    if (state.selection.isCollapsed) return null
    val range = state.selection.range
    if (range.start.cell != range.end.cell) return null
    if (range.start.cell != null && range.start.blockIndex != range.end.blockIndex) return null
    val first = range.start.localIndex
    var last = range.end.localIndex
    // Acabar justo al principio de un párrafo no lo incluye.
    if (range.end.offset == 0 && last > first) last--
    if (last <= first) return null
    val paragraphs = (first..last).all { state.document.containerBlock(range.start, it) is Paragraph }
    return if (paragraphs) first..last else null
}

/** Ordena los párrafos seleccionados de la A a la Z; si ya lo están, de la Z a la A. */
private fun sortParagraphs(state: EditorState): CommandResult? {
    val indexes = sortRange(state) ?: return null
    val origin = state.selection.range.start
    val current = indexes.map { state.document.containerBlock(origin, it) as Paragraph }
    val collator = Collator.getInstance(Locale("es", "ES")).apply { strength = Collator.SECONDARY }
    val byText = Comparator<Paragraph> { a, b -> compareNatural(collator, a.text.trim(), b.text.trim()) }
    val ascending = current.sortedWith(byText)
    val sorted = if (ascending == current) current.sortedWith(byText.reversed()) else ascending
    if (sorted == current) return null
    var document = state.document
    indexes.forEachIndexed { index, at ->
        document = document.replaceInContainer(origin, at, at + 1, listOf(sorted[index]))
    }
    val start = origin.at(indexes.first, 0)
    val end = origin.at(indexes.last, sorted.last().length)
    return CommandResult(state.copy(document = document, selection = Selection(start, end), typingFormat = null))
}

private val Chunks = Regex("\\d+|\\D+")

/** Como el orden alfabético, pero los números valen por su cantidad: 9 va antes que 10. */
private fun compareNatural(collator: Collator, a: String, b: String): Int {
    val left = Chunks.findAll(a).map { it.value }.toList()
    val right = Chunks.findAll(b).map { it.value }.toList()
    for (index in 0 until minOf(left.size, right.size)) {
        val x = left[index]
        val y = right[index]
        val result = if (x[0].isDigit() && y[0].isDigit()) {
            x.toBigInteger().compareTo(y.toBigInteger())
        } else {
            collator.compare(x, y)
        }
        if (result != 0) return result
    }
    return left.size.compareTo(right.size)
}

/** Pone una portada delante de todo; el título queda seleccionado para escribir encima. */
private fun coverPage(state: EditorState, args: CommandArgs): CommandResult {
    val date = args.expect<CommandArgs.Text>().value
    val centered = ParagraphProperties(alignment = Alignment.CENTER)
    val title = "Título del documento"
    val blocks = listOf<Block>(
        Paragraph(listOf(Run(title)), styleId = "Title", properties = centered.copy(spaceBefore = 3600, spaceAfter = 240)),
        Paragraph(listOf(Run("Subtítulo")), styleId = "Subtitle", properties = centered),
        Paragraph(listOf(Run("Nombre del autor")), properties = centered.copy(spaceBefore = 5200)),
        Paragraph(listOf(Run(date)), properties = centered),
        PageBreak,
    )
    val document = state.document.replaceBlocks(0, 0, blocks)
    val selection = Selection(DocPosition(0, 0), DocPosition(0, title.length))
    return state.copy(document = document, selection = selection, typingFormat = null).let(::CommandResult)
}

internal fun structureCommands(): List<Command> = listOf(
    command("edicion.saltoLinea", "Salto de línea", "Shift+Enter") { state, _ -> lineBreak(state) },
    command("parrafo.ordenar", "Ordenar párrafos", enabled = { sortRange(it) != null }) { state, _ ->
        sortParagraphs(state)
    },
    command("pagina.portada", "Portada", execute = ::coverPage),
)
