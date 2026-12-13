package com.amaranto.core.engine.references

import com.amaranto.core.engine.EditorState
import com.amaranto.core.model.position.Selection
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.edit.insertText
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.VerticalPosition
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.references.Bookmarks
import com.amaranto.core.model.references.Footnotes
import com.amaranto.core.model.references.References

private fun EditorState.hasToc(): Boolean = References.tocRange(document) != null

internal fun referenceCommands(): List<Command> = listOf(
    command("referencias.insertarIndice", "Índice") { state, args ->
        val pages = (args as? CommandArgs.PageList)?.pages
        val (document, at) = References.insertToc(state.document, state.selection.end.blockIndex, pages)
        CommandResult(state.copy(document = document, selection = Selection(DocPosition(at, 0)), typingFormat = null))
    },
    command("referencias.actualizarIndice", "Actualizar índice", enabled = { it.hasToc() }) { state, args ->
        References.updateToc(state.document, (args as? CommandArgs.PageList)?.pages)?.let { CommandResult(state.copy(document = it, typingFormat = null)) }
    },
    command("referencias.insertarIndiceFiguras", "Índice de figuras") { state, args ->
        val figures = args as? CommandArgs.Figures
        val label = figures?.label ?: "Figura"
        if (label !in References.CaptionLabels) return@command null
        val (document, at) = References.insertFigures(state.document, state.selection.end.blockIndex, label, figures?.pages)
        CommandResult(state.copy(document = document, selection = Selection(DocPosition(at, 0)), typingFormat = null))
    },
    command("referencias.actualizarIndiceFiguras", "Actualizar índice de figuras") { state, args ->
        val figures = args as? CommandArgs.Figures
        val label = figures?.label ?: "Figura"
        References.updateFigures(state.document, label, figures?.pages)?.let { CommandResult(state.copy(document = it, typingFormat = null)) }
    },
    command("referencias.notaAlFinal", "Insertar nota al final") { state, args ->
        val text = args.expect<CommandArgs.Text>().value.trim()
        if (text.isEmpty()) return@command null
        val base = state.deleteSelection()
        val position = base.selection.start
        // Primero se añade la nota al final: así los índices de bloque del cursor no cambian.
        val (withNote, number) = References.appendNote(base.document, text)
        val marker = withNote.insertText(
            position,
            number.toString(),
            (base.caretFormat()?.format ?: CharFormat()).copy(verticalPosition = VerticalPosition.SUPERSCRIPT),
            base.caretFormat()?.styleId,
        )
        CommandResult(base.copy(document = marker.document, selection = Selection(marker.position), typingFormat = null))
    },
    command(
        "referencias.notaAlPie",
        "Insertar nota al pie",
        // Solo en párrafos del cuerpo: las celdas no reservan espacio para notas.
        enabled = { it.selection.start.cell == null },
    ) { state, args ->
        val text = args.expect<CommandArgs.Text>().value.trim()
        if (text.isEmpty()) return@command null
        val base = state.deleteSelection()
        val format = base.caretFormat()?.format ?: CharFormat()
        val (document, caret) = Footnotes.insert(base.document, base.selection.start, text, format) ?: return@command null
        CommandResult(base.copy(document = document, selection = Selection(caret), typingFormat = null))
    },
    command(
        "referencias.marcador",
        "Poner marcador",
        enabled = { !it.selection.isCollapsed && it.selection.start.cell == null && it.selection.end.cell == null },
    ) { state, args ->
        val name = args.expect<CommandArgs.Text>().value
        Bookmarks.set(state.document, state.selection.range, name)?.let { CommandResult(state.copy(document = it)) }
    },
    command("referencias.quitarMarcador", "Quitar marcador", enabled = { Bookmarks.list(it.document).isNotEmpty() }) { state, args ->
        val name = args.expect<CommandArgs.Text>().value
        if (Bookmarks.find(state.document, name) == null) return@command null
        CommandResult(state.copy(document = Bookmarks.remove(state.document, name)))
    },
    // El texto va como «marcador<TAB>página»: la página la calcula quien pagina.
    command(
        "referencias.citarPagina",
        "Citar página de un marcador",
        enabled = { Bookmarks.list(it.document).isNotEmpty() && it.selection.start.cell == null },
    ) { state, args ->
        val (name, page) = args.expect<CommandArgs.Text>().value.split('\t').takeIf { it.size == 2 } ?: return@command null
        if (Bookmarks.find(state.document, name) == null || page.toIntOrNull() == null) return@command null
        val base = state.deleteSelection()
        val format = base.caretFormat()
        val inserted = base.document.insertText(base.selection.start, "página $page", format?.format ?: CharFormat(), format?.styleId)
        CommandResult(base.copy(document = inserted.document, selection = Selection(inserted.position), typingFormat = null))
    },
    command("referencias.leyenda", "Insertar leyenda") { state, args ->
        val label = args.expect<CommandArgs.Text>().value
        if (label !in References.CaptionLabels) return@command null
        val top = state.selection.end.blockIndex
        val before = label == "Tabla" && state.document.block(top) is Table
        val (document, at) = References.insertCaption(state.document, top, label, before)
        val caption = document.block(at) as Paragraph
        CommandResult(
            state.copy(document = document, selection = Selection(DocPosition(at, caption.length)), typingFormat = null),
        )
    },
)
