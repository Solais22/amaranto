package com.amaranto.feature.editor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.isLoose
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection

/** Un objeto del cuerpo del documento, como se enseña en el panel de selección. */
private class ObjectEntry(val index: Int, val label: String, val loose: Boolean, val group: Int)

private fun objectsOf(document: Document): List<ObjectEntry> {
    var images = 0
    var shapes = 0
    var tables = 0
    var boxes = 0
    return document.blocks.mapIndexedNotNull { index, block ->
        when (block) {
            is Image -> {
                val name = if (block.shape != null) "Figura ${++shapes}" else "Imagen ${++images}"
                val detail = block.altText.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                ObjectEntry(index, name + detail, block.isLoose(), block.group)
            }
            is Table -> {
                val name = if (block.columnCount == 1 && block.rows.size == 1) "Cuadro de texto ${++boxes}" else "Tabla ${++tables}"
                val detail = block.altText.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                ObjectEntry(index, name + detail, loose = false, group = 0)
            }
            else -> null
        }
    }
}

/** Selecciona el objeto del bloque [index] y lleva la hoja hasta él. */
private fun EditorHost.goToObject(index: Int) {
    val document = session.state.document
    val position = when (document.block(index)) {
        is Table -> DocPosition(index, 0, CellAddress(0, 0, 0)).also { session.select(Selection(it)) }
        is Image -> DocPosition(index, 0).also { context.selectImage(it) }
        is Paragraph -> return
        else -> return
    }
    val layout = context.layout() ?: return
    (layout.caret(position) ?: layout.caret(position.copy(offset = 1)))?.let(context.viewport::showAtTop)
}

/** Lista los objetos del documento: ir a uno, o marcar varios sueltos para agruparlos. */
@Composable
fun ObjectsSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.OBJECTS,
        title = "Objetos",
        onDismiss = dismiss,
    ) {
        val entries = host.observe { objectsOf(state.document).map { it } }
        var marking by remember { mutableStateOf(false) }
        var marked by remember { mutableStateOf(setOf<Int>()) }
        var message by remember { mutableStateOf<String?>(null) }
        fun apply(command: String, failure: String) {
            if (host.run(command, CommandArgs.Text(marked.joinToString(",")))) {
                marked = emptySet()
                marking = false
                message = null
            } else {
                message = failure
            }
        }
        if (entries.isEmpty()) {
            SheetNote("Aquí aparecerán tus imágenes, figuras, tablas y cuadros de texto.")
        } else if (marking) {
            SheetNote("Marca las imágenes o figuras sueltas (delante o detrás del texto). Las de un grupo se mueven juntas.")
            for (entry in entries.filter { it.loose }) {
                val suffix = if (entry.group != 0) " · grupo ${entry.group}" else ""
                SheetAction(
                    selected = entry.index in marked,
                    icon = if (entry.index in marked) AmarantoIcons.Check else AmarantoIcons.ChevronRight,
                    label = entry.label + suffix,
                    onClick = { marked = if (entry.index in marked) marked - entry.index else marked + entry.index },
                )
            }
            if (entries.none { it.loose }) {
                SheetNote("No hay objetos sueltos. Pon una imagen o figura «Delante» o «Detrás» del texto para poder agruparla.")
            }
            message?.let { SheetNote(it) }
            SheetAction(AmarantoIcons.Check, "Agrupar lo marcado", { apply("objeto.agrupar", "Marca al menos dos objetos.") })
            SheetAction(AmarantoIcons.Minus, "Desagrupar lo marcado", { apply("objeto.desagrupar", "Lo marcado no está en ningún grupo.") })
            SheetAction(AmarantoIcons.ChevronRight, "Volver a la lista", { marking = false; marked = emptySet(); message = null })
        } else {
            for (entry in entries) {
                val suffix = if (entry.group != 0) " · grupo ${entry.group}" else ""
                SheetAction(
                    selected = false,
                    icon = AmarantoIcons.ChevronRight,
                    label = entry.label + suffix,
                    onClick = {
                        dismiss()
                        host.goToObject(entry.index)
                    },
                )
            }
            SheetAction(AmarantoIcons.Plus, "Agrupar o desagrupar", { marking = true })
        }
    }
}

/** El texto alternativo de la tabla donde está el cursor o de la imagen seleccionada. */
@Composable
fun AltTextSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.ALT_TEXT,
        title = "Texto alternativo",
        onDismiss = dismiss,
    ) {
        val state = host.session.state
        val focus = state.selection.focus
        val table = remember {
            if (focus.cell == null) null else state.document.block(focus.blockIndex) as? Table
        }
        val field = remember {
            val current = table?.altText
                ?: (state.document.blocks.getOrNull(state.selection.start.blockIndex) as? Image)?.altText.orEmpty()
            TextFieldState(current)
        }
        var message by remember { mutableStateOf<String?>(null) }
        fun submit() {
            val command = if (table != null) "tabla.textoAlternativo" else "imagen.textoAlternativo"
            val text = field.text.toString().trim()
            val unchanged = table != null && table.altText == text
            if (unchanged || host.run(command, CommandArgs.Text(text))) dismiss() else message = "No se pudo guardar la descripción."
        }
        SheetNote("Describe en pocas palabras qué muestra. Lo leen los lectores de pantalla y se guarda en el Word.")
        GlassTextField(field, "Ventas por mes", onImeAction = ::submit)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Guardar", ::submit)
    }
}
