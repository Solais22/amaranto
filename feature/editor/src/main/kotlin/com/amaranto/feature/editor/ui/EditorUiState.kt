package com.amaranto.feature.editor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amaranto.feature.editor.ui.ribbon.RibbonState

/** Ventanas que se abren sobre el editor. */
enum class EditorDialog { OPTIONS, RENAME, HEADER_FOOTER, MARGINS, PAPER, OUTLINE, COMMENT, LINK, TABS, NOTE, FOOTNOTE, BOOKMARKS, SOURCES, CROSSREF, LIST_FORMAT, LIST_START, STYLES, WATERMARK, OBJECTS, ALT_TEXT, READ_ALOUD, FEATURES, EQUATION, IMAGE_SIZE, PAGE_MENU, MERGE, SHAPES, SHAPE_PROPERTIES, SHAPE_STYLE }

/** Resultado de una búsqueda o de un reemplazo, junto a lo que se buscó. */
data class FindResult(val query: String, val message: String)

/** Estado de lo que rodea a la hoja: cinta, búsqueda, ventanas y avisos. */
@Stable
class EditorUiState {
    /** La ventana abierta; null si no hay ninguna. */
    var dialog by mutableStateOf<EditorDialog?>(null)

    val ribbon = RibbonState()

    /** El dibujo a mano en curso; null si no se está dibujando. */
    var draw by mutableStateOf<DrawState?>(null)

    /** Pone los trazos en el documento; la pantalla lo conecta con el modelo. */
    var insertDrawing: (List<InkStroke>, (Boolean) -> Unit) -> Unit = { _, done -> done(false) }

    fun finishDrawing() {
        val current = draw ?: return
        if (current.saving) return
        if (current.strokes.isEmpty()) {
            draw = null
            return
        }
        current.saving = true
        insertDrawing(current.strokes) { done ->
            current.saving = false
            if (done) draw = null
        }
    }

    /** Comentario al que se responde en la ventana de comentarios; null si es uno nuevo. */
    var commentTarget by mutableStateOf<Int?>(null)

    /** Abre la galería para elegir una imagen; la pantalla lo conecta con el selector. */
    var pickImage: () -> Unit = {}

    /** Abre la cámara para escanear una hoja; la pantalla lo conecta. */
    var scanDocument: () -> Unit = {}

    /** Abre el selector de archivos para elegir con qué documento comparar; la pantalla lo conecta. */
    var pickCompare: () -> Unit = {}

    /** Datos y elecciones de la combinación de correspondencia. */
    val merge = MergeUiState()

    /** Abre el selector de archivos para elegir los datos (.csv) de la combinación; la pantalla lo conecta. */
    var pickMergeData: () -> Unit = {}

    /** Crea el documento combinado (cartas, etiquetas o sobres) en la lista de documentos; la pantalla lo conecta. */
    var createMerge: (com.amaranto.core.model.merge.MergeJob, com.amaranto.core.model.merge.DataTable) -> Unit = { _, _ -> }

    /** Inserta la imagen copiada en el portapapeles del sistema. */
    var pasteImage: () -> Unit = {}

    /** Colores propios guardados y el editor de color. */
    val customColors = CustomColors()

    /** Contorno y relleno con que se dibuja la próxima forma. */
    var shapeDefaults by mutableStateOf(
        com.amaranto.core.model.block.ShapeSpec("RECTANGLE", 0xFF8E2A4A.toInt(), 0x388E2A4A),
    )

    /** Vuelve a dibujar la forma seleccionada con otro estilo; la pantalla lo conecta con el modelo. */
    var restyleShape: (com.amaranto.core.model.block.ShapeSpec) -> Unit = {}

    /** Inserta una forma con el color dado; la pantalla lo conecta con el modelo. */
    var insertShape: (com.amaranto.core.model.block.ShapeSpec, Double?) -> Unit = { _, _ -> }

    /** Ancho en centímetros con que se insertan las formas; null es el tamaño normal de cada una. */
    var shapeInsertCm by mutableStateOf<Double?>(null)

    /** La galería de formas cambia la forma seleccionada en vez de insertar una nueva. */
    var shapeGalleryChanges by mutableStateOf(false)

    /** Abre la galería de formas para insertar. */
    fun openShapeGallery() {
        shapeGalleryChanges = false
        dialog = EditorDialog.SHAPES
    }

    /** Abre la galería de formas para cambiar la que está seleccionada, sin tocar su tamaño. */
    fun openShapeChange() {
        shapeGalleryChanges = true
        dialog = EditorDialog.SHAPES
    }

    var findVisible by mutableStateOf(false)
        private set

    /** La búsqueda enseña también el campo para reemplazar. */
    var replaceVisible by mutableStateOf(false)

    var findMatchCase by mutableStateOf(false)

    var findWholeWord by mutableStateOf(false)

    /** Cambia cada vez que se pide buscar, para devolver el foco al campo. */
    var findRequest by mutableIntStateOf(0)
        private set

    val findField = TextFieldState()

    val replaceField = TextFieldState()

    var findResult by mutableStateOf<FindResult?>(null)

    /** El documento tiene el foco: lo que se escriba va a la hoja. */
    var documentFocused by mutableStateOf(false)

    var notice by mutableStateOf<String?>(null)
        private set

    fun openFind(replace: Boolean = false) {
        findVisible = true
        if (replace) replaceVisible = true
        findRequest++
    }

    fun closeFind() {
        findVisible = false
        replaceVisible = false
        findResult = null
    }

    fun notify(message: String) {
        notice = message
    }

    fun clearNotice() {
        notice = null
    }
}
