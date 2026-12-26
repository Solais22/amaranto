package com.amaranto.feature.editor.ui

import com.amaranto.feature.editor.canvas.ViewMode
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.ImeAction
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons

/** Las ventanas del editor: opciones del documento y las que necesitan escribir o elegir. */
@Composable
fun EditorSheets(
    host: EditorHost,
    title: String,
    onRename: (String) -> Unit,
    onSaveAsWord: () -> Unit,
    onSaveAsPdf: () -> Unit,
    onSaveAsText: () -> Unit,
    onSaveAsMarkdown: () -> Unit,
    onSaveAsHtml: () -> Unit,
    onSaveAsRtf: () -> Unit,
    onSaveAsOdt: () -> Unit,
    onSaveAsTemplate: () -> Unit,
    onSavePageImage: () -> Unit,
    onSaveAllImages: () -> Unit,
    onSharePdf: () -> Unit,
    manualSave: Boolean,
    onSaveNow: () -> Unit,
    onPrint: () -> Unit,
) {
    OptionsSheet(host, onSaveAsWord, onSaveAsPdf, onSaveAsText, onSaveAsMarkdown, onSaveAsHtml, onSaveAsRtf, onSaveAsOdt, onSaveAsTemplate, onSavePageImage, onSaveAllImages, onSharePdf, manualSave, onSaveNow, onPrint)
    RenameSheet(host.ui, title, onRename)
    HeaderFooterSheet(host)
    WatermarkSheet(host)
    CommentSheet(host)
    LinkSheet(host)
    ObjectsSheet(host)
    ReadAloudSheet(host)
    FeatureSearchSheet(host)
    EquationSheet(host)
    ImageSizeSheet(host)
    ShapeGallerySheet(host)
    ShapePropertiesSheet(host)
    ShapeStyleSheet(host)
    AltTextSheet(host)
    TabStopsSheet(host)
    NoteSheet(host)
    SourcesSheet(host)
    CrossReferenceSheet(host)
    FootnoteSheet(host)
    BookmarksSheet(host)
    ListFormatSheet(host)
    ListStartSheet(host)
    ColorEditorSheet(host)
    MarginsSheet(host)
    PaperSheet(host)
    PageMenuSheet(host)
    MergeSheet(host)
    OutlineSheet(host)
    StylesSheet(host)
}

/** Lo que no cambia el formato: lo que se hace pocas veces. */
@Composable
private fun OptionsSheet(
    host: EditorHost,
    onSaveAsWord: () -> Unit,
    onSaveAsPdf: () -> Unit,
    onSaveAsText: () -> Unit,
    onSaveAsMarkdown: () -> Unit,
    onSaveAsHtml: () -> Unit,
    onSaveAsRtf: () -> Unit,
    onSaveAsOdt: () -> Unit,
    onSaveAsTemplate: () -> Unit,
    onSavePageImage: () -> Unit,
    onSaveAllImages: () -> Unit,
    onSharePdf: () -> Unit,
    manualSave: Boolean,
    onSaveNow: () -> Unit,
    onPrint: () -> Unit,
) {
    val ui = host.ui
    val session = host.session
    val dismiss = { ui.dialog = null }
    fun closing(action: () -> Unit): () -> Unit = {
        dismiss()
        action()
    }

    GlassSheet(visible = ui.dialog == EditorDialog.OPTIONS, title = "Opciones", onDismiss = dismiss) {
        // Solo se ofrece cuando hay algo que rehacer.
        if (host.state("edicion.rehacer").enabled) {
            SheetAction(AmarantoIcons.Redo, "Rehacer", closing { session.execute("edicion.rehacer") })
        }
        if (manualSave) SheetAction(AmarantoIcons.Save, "Guardar ahora", closing(onSaveNow))
        SheetAction(AmarantoIcons.Edit, "Cambiar nombre", { ui.dialog = EditorDialog.RENAME })
        SheetAction(AmarantoIcons.Save, "Guardar como Word (.docx)", closing(onSaveAsWord))
        SheetAction(AmarantoIcons.Save, "Guardar como PDF", closing(onSaveAsPdf))
        SheetAction(AmarantoIcons.Save, "Guardar como texto (.txt)", closing(onSaveAsText))
        SheetAction(AmarantoIcons.Save, "Guardar como Markdown (.md)", closing(onSaveAsMarkdown))
        SheetAction(AmarantoIcons.Save, "Guardar como página web (.html)", closing(onSaveAsHtml))
        SheetAction(AmarantoIcons.Save, "Guardar como texto enriquecido (.rtf)", closing(onSaveAsRtf))
        SheetAction(AmarantoIcons.Save, "Guardar como OpenDocument (.odt)", closing(onSaveAsOdt))
        SheetAction(AmarantoIcons.Copy, "Guardar como plantilla", closing(onSaveAsTemplate))
        SheetAction(AmarantoIcons.Save, "Guardar esta página como imagen (.png)", closing(onSavePageImage))
        SheetAction(AmarantoIcons.Save, "Guardar todas las páginas como imágenes (.zip)", closing(onSaveAllImages))
        SheetAction(AmarantoIcons.Share, "Compartir como PDF", closing(onSharePdf))
        SheetAction(AmarantoIcons.Print, "Imprimir", closing(onPrint))
        SheetAction(AmarantoIcons.Mail, "Combinar correspondencia", { ui.dialog = EditorDialog.MERGE })
        SheetAction(AmarantoIcons.Info, "¿Qué quieres hacer?", { ui.dialog = EditorDialog.FEATURES })
        SheetAction(AmarantoIcons.Search, "Buscar y reemplazar", closing { ui.openFind(replace = true) })
        SheetAction(
            AmarantoIcons.SelectAll,
            "Seleccionar todo",
            closing {
                session.execute("seleccion.todo")
                host.context.ui.menuVisible = true
            },
        )
        SheetAction(AmarantoIcons.Paste, "Pegar", closing { session.paste(host.clipboard) })
        SheetAction(AmarantoIcons.Paste, "Pegar solo texto", closing { session.pastePlain(host.clipboard) })
        SheetAction(AmarantoIcons.Logs, "Panel de navegación", { ui.dialog = EditorDialog.OUTLINE })
        SheetAction(AmarantoIcons.Document, "Modo lectura", { ui.dialog = null; host.enter(ViewMode.READING) })
        SheetAction(AmarantoIcons.FitContent, "Modo enfoque", { ui.dialog = null; host.enter(ViewMode.FOCUS) })
        SheetAction(AmarantoIcons.ActualSize, "Tamaño real (100 %)", closing(host.context.viewport::actualSize))
    }
}

@Composable
private fun RenameSheet(ui: EditorUiState, title: String, onRename: (String) -> Unit) {
    val dismiss = { ui.dialog = null }
    GlassSheet(visible = ui.dialog == EditorDialog.RENAME, title = "Cambiar nombre", onDismiss = dismiss) {
        // El campo empieza con el nombre puesto cada vez que se abre la ventana.
        val name = remember { TextFieldState(title) }
        val save: () -> Unit = {
            val clean = name.text.toString().trim()
            if (clean.isNotEmpty()) {
                onRename(clean)
                dismiss()
            }
        }
        GlassTextField(name, "Nombre del documento", imeAction = ImeAction.Done, onImeAction = save)
        SheetAction(AmarantoIcons.Check, "Guardar", save)
    }
}
