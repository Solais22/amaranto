package com.amaranto.feature.editor.ui

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.review.ReviewStop
import com.amaranto.core.engine.review.reviewStops
import com.amaranto.core.engine.review.stopAfter
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.review.resolveRevisions
import com.amaranto.feature.editor.canvas.ViewMode
import java.text.Normalizer
import java.util.Locale

/** Lleva el cursor y la hoja al cambio o comentario siguiente (o al anterior). */
internal fun EditorHost.jumpTo(kind: ReviewStop, forward: Boolean) {
    val state = session.state
    val target = state.document.reviewStops(kind).stopAfter(state.selection.start, forward)
    if (target == null) {
        ui.dialog = null
        return
    }
    run("seleccion.fijar", CommandArgs.Select(Selection(target)))
    context.layout()?.caret(target)?.let(context.viewport::showAtTop)
}

/** Enseña, solo para leer, el documento con los cambios aceptados ([accept]) o rechazados. */
internal fun EditorHost.showReviewed(accept: Boolean) {
    val preview = session.state.document.resolveRevisions(accept)
    enter(ViewMode.READING)
    context.showPreview(preview)
}

private fun spokenText(block: Block): List<String> = when (block) {
    is Paragraph -> listOf(
        block.runs.filter { it.annotations.deletion == null }.joinToString("") { it.text }.trim(),
    )
    is Table -> block.rows.flatMap { row -> row.cells.flatMap { cell -> cell.blocks.flatMap(::spokenText) } }
    else -> emptyList()
}

/** Lo que se lee en voz alta desde el bloque [from], en trozos que el lector acepta. */
private fun speechChunks(document: Document, from: Int): List<String> =
    document.blocks.drop(from).flatMap(::spokenText).filter { it.isNotEmpty() }.flatMap { it.chunked(3000) }

/** Lee el documento en voz alta con el lector del teléfono, desde donde está el cursor. */
@Composable
fun ReadAloudSheet(host: EditorHost) {
    val ui = host.ui
    GlassSheet(
        visible = ui.dialog == EditorDialog.READ_ALOUD,
        title = "Leer en voz alta",
        onDismiss = { ui.dialog = null },
    ) {
        val context = LocalContext.current
        var ready by remember { mutableStateOf<Boolean?>(null) }
        val engine = remember {
            TextToSpeech(context.applicationContext) { status -> ready = status == TextToSpeech.SUCCESS }
        }
        DisposableEffect(engine) {
            onDispose {
                engine.stop()
                engine.shutdown()
            }
        }
        var message by remember { mutableStateOf<String?>(null) }
        var speed by remember { mutableStateOf(1f) }
        fun read(from: Int) {
            if (ready != true) {
                message = if (ready == null) "Preparando la voz, intenta otra vez en un momento." else "Tu teléfono no tiene un lector de voz activado."
                return
            }
            engine.stop()
            engine.language = Locale.getDefault()
            engine.setSpeechRate(speed)
            val chunks = speechChunks(host.session.state.document, from)
            if (chunks.isEmpty()) {
                message = "No hay texto para leer."
                return
            }
            chunks.forEachIndexed { index, chunk -> engine.speak(chunk, TextToSpeech.QUEUE_ADD, null, "amaranto-$index") }
            message = "Leyendo… Si cierras este panel, la lectura se detiene."
        }
        SheetAction(AmarantoIcons.Document, "Leer desde el principio", { read(0) })
        SheetAction(AmarantoIcons.ChevronRight, "Leer desde donde está el cursor", { read(host.session.state.selection.start.blockIndex) })
        SheetAction(AmarantoIcons.Close, "Detener", {
            engine.stop()
            message = null
        })
        SheetNote("Velocidad (se aplica al volver a tocar Leer)")
        for ((label, value) in listOf("Lenta" to 0.75f, "Normal" to 1f, "Rápida" to 1.35f)) {
            SheetAction(AmarantoIcons.Check, label, { speed = value }, selected = speed == value)
        }
        message?.let { SheetNote(it) }
    }
}

private class Feature(val name: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val action: EditorHost.() -> Unit)

private fun command(name: String, id: String, icon: androidx.compose.ui.graphics.vector.ImageVector) =
    Feature(name, icon) { run(id) }

private fun dialog(name: String, target: EditorDialog, icon: androidx.compose.ui.graphics.vector.ImageVector) =
    Feature(name, icon) { ui.dialog = target }

private val Features: List<Feature> = listOf(
    Feature("Buscar en el documento", AmarantoIcons.Search) { ui.openFind() },
    Feature("Reemplazar texto", AmarantoIcons.Search) { ui.openFind(replace = true) },
    command("Deshacer", "edicion.deshacer", AmarantoIcons.Undo),
    command("Rehacer", "edicion.rehacer", AmarantoIcons.Redo),
    command("Negrita", "formato.negrita", AmarantoIcons.Bold),
    command("Cursiva", "formato.cursiva", AmarantoIcons.Italic),
    command("Subrayado", "formato.subrayado", AmarantoIcons.Underline),
    command("Tachado", "formato.tachado", AmarantoIcons.Strikethrough),
    command("Superíndice", "formato.superindice", AmarantoIcons.Superscript),
    command("Subíndice", "formato.subindice", AmarantoIcons.Subscript),
    command("Borrar formato", "formato.borrarFormato", AmarantoIcons.FormatClear),
    command("Viñetas", "parrafo.vinetas", AmarantoIcons.BulletList),
    command("Numeración", "parrafo.numeracion", AmarantoIcons.NumberedList),
    command("Alinear a la izquierda", "parrafo.alinearIzquierda", AmarantoIcons.AlignStart),
    command("Centrar", "parrafo.centrar", AmarantoIcons.AlignCenter),
    command("Alinear a la derecha", "parrafo.alinearDerecha", AmarantoIcons.AlignEnd),
    command("Justificar", "parrafo.justificar", AmarantoIcons.Justify),
    command("Aumentar sangría", "parrafo.aumentarSangria", AmarantoIcons.IndentIncrease),
    command("Reducir sangría", "parrafo.reducirSangria", AmarantoIcons.IndentDecrease),
    command("Salto de página", "insertar.saltoPagina", AmarantoIcons.PageBreak),
    command("Página en blanco", "insertar.paginaEnBlanco", AmarantoIcons.BlankPage),
    Feature("Dibujar a mano", AmarantoIcons.Pen) { startDrawing() },
    dialog("Insertar ecuación", EditorDialog.EQUATION, AmarantoIcons.Superscript),
    Feature("Escanear documento", AmarantoIcons.Document) { ui.scanDocument() },
    command("Márgenes simétricos", "pagina.margenesSimetricos", AmarantoIcons.Margins),
    command("Párrafo de derecha a izquierda", "parrafo.derechaAIzquierda", AmarantoIcons.AlignEnd),
    dialog("Enlace o vínculo", EditorDialog.LINK, AmarantoIcons.Link),
    dialog("Combinar correspondencia, etiquetas y sobres", EditorDialog.MERGE, AmarantoIcons.Mail),
    dialog("Encabezado y pie de página", EditorDialog.HEADER_FOOTER, AmarantoIcons.Header),
    dialog("Márgenes", EditorDialog.MARGINS, AmarantoIcons.Margins),
    dialog("Tamaño de hoja", EditorDialog.PAPER, AmarantoIcons.PageSize),
    dialog("Estilos", EditorDialog.STYLES, AmarantoIcons.Styles),
    dialog("Marca de agua", EditorDialog.WATERMARK, AmarantoIcons.Text),
    dialog("Tabuladores", EditorDialog.TABS, AmarantoIcons.TabStops),
    dialog("Marcadores", EditorDialog.BOOKMARKS, AmarantoIcons.Star),
    dialog("Referencia cruzada", EditorDialog.CROSSREF, AmarantoIcons.LinkOpen),
    dialog("Fuentes y bibliografía", EditorDialog.SOURCES, AmarantoIcons.Toc),
    dialog("Panel de navegación y títulos", EditorDialog.OUTLINE, AmarantoIcons.Logs),
    dialog("Panel de selección y grupos", EditorDialog.OBJECTS, AmarantoIcons.Logs),
    dialog("Leer en voz alta", EditorDialog.READ_ALOUD, AmarantoIcons.Bell),
    Feature("Ver una página completa", AmarantoIcons.BlankPage) { context.viewport.fitPage() },
    Feature("Ajustar al ancho", AmarantoIcons.FitWidth) { context.viewport.fitWidth() },
    Feature("Modo lectura", AmarantoIcons.Document) { enter(ViewMode.READING) },
    Feature("Modo enfoque", AmarantoIcons.FitContent) { enter(ViewMode.FOCUS) },
    Feature("Cambio siguiente", AmarantoIcons.TrackChanges) { jumpTo(ReviewStop.CHANGE, true) },
    Feature("Comentario siguiente", AmarantoIcons.Comment) { jumpTo(ReviewStop.COMMENT, true) },
    Feature("Mostrar u ocultar la regla en centímetros", AmarantoIcons.Ruler) { context.ui.ruler = !context.ui.ruler },
    Feature("Imprimir la cuadrícula en el papel", AmarantoIcons.Grid) { context.ui.printGrid = !context.ui.printGrid },
    Feature("Mostrar u ocultar las marcas de formato", AmarantoIcons.Text) { context.ui.marks = !context.ui.marks },
    Feature("Mostrar u ocultar la cuadrícula", AmarantoIcons.Grid) { context.ui.grid = !context.ui.grid },
)

private fun String.plain(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).filter { it.code !in 0x300..0x36F }

/** El foquito: escribe qué quieres hacer y toca la función. */
@Composable
fun FeatureSearchSheet(host: EditorHost) {
    val ui = host.ui
    GlassSheet(
        visible = ui.dialog == EditorDialog.FEATURES,
        title = "¿Qué quieres hacer?",
        onDismiss = { ui.dialog = null },
    ) {
        val field = remember { TextFieldState() }
        GlassTextField(field, "Ej. márgenes, negrita, leer")
        val query = field.text.toString().trim().plain()
        val matches = Features.filter { query.isEmpty() || query in it.name.plain() }
        if (matches.isEmpty()) SheetNote("No encontré ninguna función con ese nombre.")
        for (feature in matches) {
            SheetAction(feature.icon, feature.name, {
                ui.dialog = null
                feature.action(host)
            })
        }
    }
}
