package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.SheetPlace
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.page.MarginPreset
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PaperPreset
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.feature.editor.ui.EditorHost

/** Letras del principio de una hoja que se enseñan para reconocerla en la lista. */
private const val SnippetLength = 22

/** Una hoja de la lista: su rótulo y el número de su primer bloque. */
private data class SheetEntry(val label: String, val firstBlock: Int)

private fun com.amaranto.core.engine.input.EditorSession.sheetEntries(): List<SheetEntry> {
    var first = 0
    return state.document.sections.mapIndexed { index, section ->
        val text = section.blocks.filterIsInstance<Paragraph>().map { it.text.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val snippet = if (text.length > SnippetLength) text.take(SnippetLength).trimEnd() + "…" else text
        val entry = SheetEntry(if (snippet.isEmpty()) "Hoja ${index + 1}" else "Hoja ${index + 1} · $snippet", first)
        first += section.blocks.size
        entry
    }
}

/** Lleva el cursor al principio de la hoja que empieza en el bloque [block]. */
private fun EditorHost.goToSheet(block: Int) {
    val target = DocPosition(block, 0)
    run("seleccion.fijar", CommandArgs.Select(Selection(target)))
    context.layout()?.caret(target)?.let(context.viewport::showAtTop)
}

/** Insertar, ordenar y configurar las hojas del documento. Cada hoja abre una página nueva. */
@Composable
internal fun SheetsPanel(host: EditorHost) {
    NewSheetSection(host)
    ReorderSheetsSection(host)
    ActiveSheetSection(host)
}

@Composable
private fun NewSheetSection(host: EditorHost) {
    var orientation by remember { mutableStateOf(Orientation.PORTRAIT) }
    var paper by remember { mutableStateOf(PaperPreset.LETTER) }
    var place by remember { mutableStateOf(SheetPlace.AFTER) }
    RibbonSection("Insertar nueva hoja") {
        RibbonList {
            RibbonPill("Vertical", onClick = { orientation = Orientation.PORTRAIT }, icon = AmarantoIcons.Portrait, selected = orientation == Orientation.PORTRAIT)
            RibbonPill("Horizontal", onClick = { orientation = Orientation.LANDSCAPE }, icon = AmarantoIcons.Landscape, selected = orientation == Orientation.LANDSCAPE)
        }
        RibbonList {
            PaperPreset.entries.forEach { option ->
                RibbonPill(
                    "${option.label} — ${option.dimensions}",
                    onClick = { paper = option },
                    icon = AmarantoIcons.PageSize,
                    selected = option == paper,
                )
            }
        }
        RibbonList {
            RibbonPill("Después de la actual", onClick = { place = SheetPlace.AFTER }, icon = AmarantoIcons.Forward, selected = place == SheetPlace.AFTER)
            RibbonPill("Al final", onClick = { place = SheetPlace.END }, icon = AmarantoIcons.MoveDown, selected = place == SheetPlace.END)
            RibbonPill("Antes de la actual", onClick = { place = SheetPlace.BEFORE }, icon = AmarantoIcons.Backward, selected = place == SheetPlace.BEFORE)
        }
        RibbonList {
            RibbonPill(
                "Insertar nueva hoja",
                onClick = {
                    if (!host.run("hoja.insertar", CommandArgs.NewSheet(place, orientation, paper.size))) host.ui.notify(NoRoomNotice)
                },
                icon = AmarantoIcons.Plus,
                description = "La hoja nueva abre una página y hereda los márgenes y el encabezado de la actual",
            )
        }
    }
}

@Composable
private fun ReorderSheetsSection(host: EditorHost) {
    val sheets = host.observe { sheetEntries() }
    val active = host.observe { state.document.sectionIndexOf(state.selection.focus.blockIndex) }
    RibbonSection("Reorganizar hojas") {
        RibbonList {
            sheets.forEachIndexed { index, entry ->
                RibbonPill(entry.label, onClick = { host.goToSheet(entry.firstBlock) }, icon = AmarantoIcons.Document, selected = index == active)
            }
        }
        RibbonList {
            RibbonPill(
                "Subir esta hoja",
                onClick = { host.run("hoja.mover", CommandArgs.Number(-1)) },
                icon = AmarantoIcons.MoveUp,
                enabled = active > 0,
            )
            RibbonPill(
                "Bajar esta hoja",
                onClick = { host.run("hoja.mover", CommandArgs.Number(1)) },
                icon = AmarantoIcons.MoveDown,
                enabled = active < sheets.lastIndex,
            )
        }
    }
}

@Composable
private fun ActiveSheetSection(host: EditorHost) {
    val setup = host.observe { state.document.sections[state.document.sectionIndexOf(state.selection.focus.blockIndex)].pageSetup }
    val active = host.observe { state.document.sectionIndexOf(state.selection.focus.blockIndex) }
    val sheetCount = host.observe { state.document.sections.size }
    var margins by remember(active) { mutableStateOf(MarginPreset.of(setup.margins) ?: MarginPreset.NORMAL) }
    var orientation by remember(active) { mutableStateOf(setup.orientation) }
    var paper by remember(active) { mutableStateOf(PaperPreset.of(setup.size) ?: PaperPreset.LETTER) }
    var allSheets by remember(active) { mutableStateOf(false) }
    RibbonSection("Configurar hoja ${active + 1}") {
        RibbonList {
            MarginPreset.entries.forEach { option ->
                RibbonPill("Margen ${option.label}", onClick = { margins = option }, icon = AmarantoIcons.PadNormal, selected = option == margins)
            }
        }
        RibbonList {
            RibbonPill("Vertical", onClick = { orientation = Orientation.PORTRAIT }, icon = AmarantoIcons.Portrait, selected = orientation == Orientation.PORTRAIT)
            RibbonPill("Horizontal", onClick = { orientation = Orientation.LANDSCAPE }, icon = AmarantoIcons.Landscape, selected = orientation == Orientation.LANDSCAPE)
        }
        RibbonList {
            PaperPreset.entries.forEach { option ->
                RibbonPill("${option.label} — ${option.dimensions}", onClick = { paper = option }, icon = AmarantoIcons.PageSize, selected = option == paper)
            }
        }
        RibbonList {
            RibbonPill("Solo esta hoja", onClick = { allSheets = false }, icon = AmarantoIcons.Document, selected = !allSheets)
            RibbonPill(
                "Todo el documento",
                onClick = { allSheets = true },
                icon = AmarantoIcons.Copy,
                selected = allSheets,
                enabled = sheetCount > 1,
                description = "Pone estos márgenes, papel y orientación en todas las hojas",
            )
        }
        RibbonList {
            RibbonPill(
                "Aplicar cambios",
                onClick = {
                    val args = CommandArgs.SheetSettings(margins.margins, orientation, paper.size, allSheets)
                    if (!host.run("pagina.configurarHoja", args)) host.ui.notify(NoRoomNotice)
                },
                icon = AmarantoIcons.Check,
            )
            RibbonPill(
                "Restablecer valores predeterminados",
                onClick = {
                    host.run("pagina.restablecer", CommandArgs.SheetReset(allSheets))
                    margins = MarginPreset.NORMAL
                    orientation = Orientation.PORTRAIT
                    paper = PaperPreset.LETTER
                },
                icon = AmarantoIcons.RotateReset,
                description = "Carta, vertical y márgenes normales",
            )
        }
    }
}
