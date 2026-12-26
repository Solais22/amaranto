package com.amaranto.feature.editor

import com.amaranto.data.word.WordTransferException
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.model.log.AppLog
import com.amaranto.core.engine.Editor
import com.amaranto.core.engine.input.AutoCorrectLanguage
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.LineMove
import com.amaranto.core.engine.input.LineNavigator
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.LayoutEngine
import com.amaranto.core.layout.ParagraphMeasurer
import com.amaranto.core.model.Document
import com.amaranto.core.model.position.DocPosition
import com.amaranto.data.documents.AutoSaver
import com.amaranto.data.documents.FreshDocuments
import com.amaranto.core.docx.XlsxReader
import com.amaranto.core.model.merge.Csv
import com.amaranto.core.model.merge.DataTable
import com.amaranto.core.model.merge.MailMerge
import com.amaranto.core.model.merge.MergeJob
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.data.documents.ExternalOrigins
import com.amaranto.data.documents.SaveStatus
import com.amaranto.data.preferences.PreferencesRepository
import com.amaranto.data.preferences.SpellLanguage
import com.amaranto.data.word.WordTransfer
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.layout.ImageFragment
import com.amaranto.core.layout.TextFragment
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.model.block.TextWrap
import com.amaranto.feature.editor.media.InkPicture
import com.amaranto.feature.editor.ui.InkStroke
import com.amaranto.feature.editor.export.PageImageExporter
import com.amaranto.feature.editor.export.PaperGrid
import com.amaranto.feature.editor.export.PdfExporter
import com.amaranto.feature.editor.media.ImageStore
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.engine.insert.ImageMeasures
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.feature.editor.media.PageFinder
import com.amaranto.feature.editor.media.RecoveryDraft
import com.amaranto.feature.editor.media.PixelSize
import com.amaranto.core.model.block.ShapeKind
import com.amaranto.core.model.block.ShapeMeasures
import com.amaranto.feature.editor.media.ShapePicture
import com.amaranto.feature.editor.export.PdfNames
import java.io.File
import com.amaranto.feature.editor.text.AndroidParagraphMeasurer
import com.amaranto.data.documents.UserTemplates
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Nombre del argumento de navegación con el identificador del documento. */
const val DocumentIdArgument = "documentId"

private const val StopTimeoutMillis = 5_000L

/** Páginas que se maquetan primero al abrir, para enseñar el documento sin esperar al resto. */
private const val FirstPages = 8

/** Cada cuánto se guarda como mucho mientras se escribe. */
private const val SaveDelayMillis = 1_500L

/** Estado de la carga del documento. [UNREADABLE]: existe, pero su archivo no se puede leer. */
/** Lo que la pantalla hace con un PDF terminado. */
sealed interface PdfAction {
    class Share(val file: File, val name: String) : PdfAction

    class Print(val file: File, val name: String, val pages: Int) : PdfAction
}

private class MadePdf(val file: File, val name: String, val pages: Int)

enum class LoadState { LOADING, READY, MISSING, UNREADABLE }

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val userTemplates: UserTemplates,
    savedState: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val documents: DocumentRepository,
    private val preferences: PreferencesRepository,
    private val word: WordTransfer,
) : ViewModel() {

    val documentId: String = checkNotNull(savedState[DocumentIdArgument]) {
        "El editor necesita el identificador del documento"
    }

    /** El documento abierto. Solo se usa desde el hilo principal. */
    val session = EditorSession(Editor())

    /**
     * Cambia con cada edición o movimiento del cursor. Quien dibuja o muestra el estado de
     * [session] debe leerlo para volver a hacerlo.
     */
    var revision by mutableIntStateOf(0)
        private set

    var loadState by mutableStateOf(LoadState.LOADING)
        private set

    private val pending = MutableStateFlow<Document?>(null)
    private val mutableLayout = MutableStateFlow<DocumentLayout?>(null)

    /** Última paginación terminada; puede ir un paso por detrás de lo escrito. */
    val layout: StateFlow<DocumentLayout?> = mutableLayout.asStateFlow()

    // Un solo hilo a la vez: ni el motor ni la caché de medidas admiten concurrencia.
    private val layoutDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val engine = LayoutEngine(
        AndroidParagraphMeasurer(GlassTokens.Colors.PaperInk.toArgb(), context.resources),
    )

    /** Para medir desde la pantalla: el de la paginación trabaja en su propio hilo. */
    val screenMeasurer: ParagraphMeasurer =
        AndroidParagraphMeasurer(GlassTokens.Colors.PaperInk.toArgb(), context.resources)

    /** Título del documento; vacío mientras se lee. */
    val title: StateFlow<String> = documents.documents
        .map { all -> all.firstOrNull { it.id == documentId }?.title.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(StopTimeoutMillis), "")

    val autocorrect: StateFlow<Boolean> = preferences.editing
        .map { it.autocorrect }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Idioma de las reglas de autocorrección: el del documento elegido en Ajustes. */
    val autoCorrectLanguage: StateFlow<AutoCorrectLanguage> = preferences.editing
        .map { if (it.language == SpellLanguage.English) AutoCorrectLanguage.ENGLISH else AutoCorrectLanguage.SPANISH }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AutoCorrectLanguage.SPANISH)

    val smartTyping: StateFlow<Boolean> = preferences.editing
        .map { it.smartTyping }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // No es viewModelScope: el último guardado tiene que terminar aunque se salga del editor.
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Páginas que se han guardado en la ficha del documento. */
    private var savedPages = 0

    private val saver = AutoSaver<Document>(saveScope, SaveDelayMillis) { document ->
        val pages = pageCount()
        documents.saveContent(documentId, document, pages)
        savedPages = pages
    }

    /** Si el documento nació hace un momento: se abre listo para escribir y no en solo lectura. */
    val startsEditable: Boolean = FreshDocuments.consume(documentId)

    /**
     * Si el documento sigue abierto solo para leer. Vive aquí y no en la pantalla para que girar
     * el teléfono no vuelva a bloquearlo.
     */
    var viewOnly by mutableStateOf(!startsEditable)
        private set

    private val origins = ExternalOrigins(context)

    /**
     * Si el documento llegó de otra app y sigue protegido: no se edita hasta que la persona acepte
     * trabajar con la copia de Amaranto (el archivo original no se toca nunca).
     */
    var isExternalOriginal by mutableStateOf(origins.isMarked(documentId))
        private set

    /** Se acepta editar la copia: el documento deja de estar protegido. */
    fun acceptEditingCopy() {
        origins.clear(documentId)
        isExternalOriginal = false
    }

    /** El documento tal como estaba al empezar a editar; con él se sabe si hay cambios y se puede descartar. */
    private var baseline: Document? = null

    /** Tras descartar, ya no se guarda nada más de esta sesión. */
    private var discarded = false

    /** Copia de lo escrito en la sesión anterior y que no llegó a guardarse. */
    private val recovery = RecoveryDraft(context, documentId)

    /** El documento guardado tal como se abrió, para saber qué cambia al recuperar la copia. */
    private var loadedContent: Document? = null

    /** La copia sin guardar que se ofrece recuperar al abrir; null si no hay o ya se decidió. */
    var recoveredDraft by mutableStateOf<Document?>(null)
        private set

    /** Recupera la copia: se abre para escribir y lo recuperado cuenta como cambios sin guardar. */
    fun restoreRecovery() {
        val draft = recoveredDraft ?: return
        recoveredDraft = null
        viewOnly = false
        baseline = loadedContent
        session.open(draft)
        pending.value = draft
    }

    /** Tira la copia sin guardar. */
    fun discardRecovery() {
        recoveredDraft = null
        clearRecovery()
    }

    private fun clearRecovery() {
        saveScope.launch { withContext(Dispatchers.IO) { recovery.clear() } }
    }

    /** Se empieza a editar: lo que haya ahora es el punto de partida de los cambios. */
    fun beginEditing() {
        viewOnly = false
        if (loadState == LoadState.READY) baseline = session.state.document
    }

    /** Si hay cambios desde que se empezó a editar. */
    fun hasUnsavedChanges(): Boolean {
        val base = baseline ?: return false
        val now = session.state.document
        return now !== base && now != base
    }

    /** Vuelve el documento a como estaba al empezar a editar. */
    fun discardChanges() {
        val base = baseline ?: return
        discarded = true
        clearRecovery()
        if (manualSave.value) {
            // En guardado manual no se escribió nada: basta con tirar lo pendiente.
            saver.discard()
        } else {
            saver.changed(base)
            saver.flush()
        }
    }

    /** Si lo que se ve ya está escrito en el teléfono. */
    val saveStatus: StateFlow<SaveStatus> = saver.status

    /** Guarda sin esperar, porque la persona lo pidió (Ctrl+S, «Guardar» al salir). */
    fun saveNow() {
        // Lo guardado pasa a ser el punto de partida: «No guardar» ya no lo toca.
        if (loadState == LoadState.READY && baseline != null) baseline = session.state.document
        saver.flush()
        if (recoveredDraft == null) clearRecovery()
    }

    /** Guarda al salir del editor o de la app; con guardado manual no escribe nada por su cuenta. */
    fun saveOnLeave() {
        if (!manualSave.value) {
            saver.flush()
            if (recoveredDraft == null) clearRecovery()
            return
        }
        // Con guardado manual, Android puede cerrar la app en segundo plano: se deja una copia aparte.
        // Mientras se decide qué hacer con la copia anterior no se toca.
        if (loadState != LoadState.READY || discarded || recoveredDraft != null) return
        val document = session.state.document
        if (!hasUnsavedChanges()) {
            clearRecovery()
            return
        }
        saveScope.launch {
            try {
                withContext(Dispatchers.IO) { recovery.write(document) }
            } catch (error: IOException) {
                AppLog.e("Editor", "No se pudo guardar la copia de recuperación", error)
            }
        }
    }

    /** Los cambios solo se escriben al guardar a mano. */
    val manualSave: StateFlow<Boolean> = preferences.editing
        .map { it.manualSave }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        // El guardador sigue el interruptor de Ajustes.
        viewModelScope.launch { manualSave.collect { manual -> saver.automatic = !manual } }
    }

    fun rename(title: String) {
        saveScope.launch { documents.rename(documentId, title) }
    }

    /** Resultado del último "Guardar como Word", hasta que la pantalla lo muestra. */
    var exportNotice by mutableStateOf<String?>(null)
        private set

    fun onExportNoticeShown() {
        exportNotice = null
    }

    /** Guarda una copia como plantilla propia, con el nombre del documento. */
    fun saveAsTemplate() {
        if (loadState != LoadState.READY) return
        val content = session.state.document
        saveScope.launch {
            exportNotice = try {
                val name = documents.documents.first().firstOrNull { it.id == documentId }?.title.orEmpty()
                val media = documents.media(documentId)
                val saved = withContext(Dispatchers.IO) { userTemplates.save(name, content, media) }
                "Plantilla «${saved.name}» guardada. Está en Plantillas."
            } catch (error: IOException) {
                AppLog.e("Editor", "No se pudo guardar la plantilla", error)
                "No se pudo guardar la plantilla"
            }
        }
    }

    /** Escribe el documento, tal como se ve ahora, en el archivo [uri]. */
    fun exportWord(uri: Uri) {
        saveScope.launch {
            exportNotice = try {
                // Tras volver del selector el documento puede estar aún cargando.
                val content = if (loadState == LoadState.READY) {
                    session.state.document
                } else {
                    documents.content(documentId)
                }
                val name = documents.documents.first().firstOrNull { it.id == documentId }?.title
                if (content == null || name == null) {
                    "No se pudo guardar: el documento ya no existe"
                } else {
                    word.save(uri, documentId, content, name)
                    AppLog.i("Archivo", "Guardado como Word")
                    "Guardado como Word"
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar el archivo"
            }
        }
    }

    /** Escribe el documento como texto plano o Markdown en el archivo [uri]. */
    fun exportText(uri: Uri, markdown: Boolean) {
        saveScope.launch {
            exportNotice = try {
                val content = if (loadState == LoadState.READY) {
                    session.state.document
                } else {
                    documents.content(documentId)
                }
                if (content == null) {
                    "No se pudo guardar: el documento ya no existe"
                } else {
                    word.saveText(uri, content, markdown)
                    if (markdown) "Guardado como Markdown" else "Guardado como texto"
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar el archivo"
            }
        }
    }

    /** Escribe el documento como página web (.html) en el archivo [uri]. */
    fun exportHtml(uri: Uri, title: String) {
        saveScope.launch {
            exportNotice = try {
                val content = if (loadState == LoadState.READY) {
                    session.state.document
                } else {
                    documents.content(documentId)
                }
                if (content == null) {
                    "No se pudo guardar: el documento ya no existe"
                } else {
                    word.saveHtml(uri, content, title, documents.media(documentId))
                    "Guardado como página web"
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar el archivo"
            }
        }
    }

    /** Escribe el documento como OpenDocument Texto (.odt) en el archivo [uri]. */
    fun exportOdt(uri: Uri, title: String) {
        saveScope.launch {
            exportNotice = try {
                val content = if (loadState == LoadState.READY) {
                    session.state.document
                } else {
                    documents.content(documentId)
                }
                if (content == null) {
                    "No se pudo guardar: el documento ya no existe"
                } else {
                    word.saveOdt(uri, content, title, documents.media(documentId))
                    "Guardado como documento de OpenDocument"
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar el archivo"
            }
        }
    }

    /** Escribe el documento como texto enriquecido (.rtf) en el archivo [uri]. */
    fun exportRtf(uri: Uri, title: String) {
        saveScope.launch {
            exportNotice = try {
                val content = if (loadState == LoadState.READY) {
                    session.state.document
                } else {
                    documents.content(documentId)
                }
                if (content == null) {
                    "No se pudo guardar: el documento ya no existe"
                } else {
                    word.saveRtf(uri, content, title, documents.media(documentId))
                    "Guardado como texto enriquecido"
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar el archivo"
            }
        }
    }

    /** Las imágenes del documento abierto, listas para dibujar. */
    val images = ImageStore(viewModelScope) { documents.mediaItem(documentId, it) }

    /**
     * Compara el documento abierto con el archivo elegido y deja las diferencias como cambios
     * controlados que se pueden aceptar o rechazar. El archivo no se guarda ni se modifica.
     */
    fun compareWith(uri: Uri) {
        viewModelScope.launch {
            val notice = try {
                val other = word.readForComparison(uri)
                when {
                    loadState != LoadState.READY -> "El documento todavía se está preparando"
                    session.execute("revision.comparar", CommandArgs.Compare(other)) ->
                        "Diferencias marcadas como cambios: revísalas y acepta o rechaza"
                    session.editor.locked -> "El documento está protegido"
                    else -> "Los dos documentos tienen el mismo texto"
                }
            } catch (error: WordTransferException) {
                error.message ?: "No se pudo leer el archivo para comparar"
            }
            exportNotice = notice
        }
    }

    /**
     * Lee el archivo de datos (.csv) de una combinación de correspondencia y se lo da a [done] con su
     * nombre. Si no se puede leer o está vacío, lo dice con un aviso.
     */
    fun loadMergeData(uri: Uri, done: (String, DataTable) -> Unit) {
        viewModelScope.launch {
            val failure = try {
                val loaded = withContext(Dispatchers.IO) { readMergeData(uri) }
                if (loaded.second.headers.isEmpty() || loaded.second.size == 0) {
                    "El archivo no tiene registros: la primera fila son los nombres de las columnas"
                } else {
                    done(loaded.first, loaded.second)
                    if (loaded.second.truncated) "Se leyeron los primeros ${Csv.MaxRecords} registros" else null
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo leer el archivo de datos"
            } catch (error: SecurityException) {
                AppLog.e("Editor", "Sin permiso para leer", error)
                "No hay permiso para leer ese archivo"
            }
            if (failure != null) exportNotice = failure
        }
    }

    private fun readMergeData(uri: Uri): Pair<String, DataTable> {
        if (uri.scheme != "content") throw IOException("Ese archivo no se puede abrir desde aquí")
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (out.size() + read > MaxMergeBytes) throw IOException("El archivo de datos es demasiado grande")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IOException("No se pudo leer el archivo de datos")
        val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        // Un libro de Excel (.xlsx) es un zip; cualquier otra cosa se lee como texto separado por comas.
        if (bytes.size > 1 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            return (name ?: "datos.xlsx") to XlsxReader.read(bytes)
        }
        // Los CSV de Excel en español suelen venir en Windows-1252, no en UTF-8.
        val utf8 = String(bytes, Charsets.UTF_8)
        val text = if ('\uFFFD' in utf8) String(bytes, charset("windows-1252")) else utf8
        return (name ?: "datos.csv") to Csv.parse(text)
    }

    /**
     * Crea con los datos [table] un documento nuevo a partir de este (cartas, etiquetas o sobres). Va a
     * la lista de documentos; el que se está editando no cambia.
     */
    fun createMerge(job: MergeJob, table: DataTable) {
        viewModelScope.launch {
            exportNotice = try {
                if (loadState != LoadState.READY) {
                    "El documento todavía se está preparando"
                } else {
                    val template = session.state.document
                    val result = withContext(Dispatchers.Default) { MailMerge.create(template, table, job) }
                    val media = HashMap<String, ByteArray>()
                    for (id in MailMerge.mediaIds(result)) documents.mediaItem(documentId, id)?.let { media[id] = it }
                    val kind = when (job) {
                        is MergeJob.Letters -> "cartas"
                        is MergeJob.LabelSheets -> "etiquetas"
                        is MergeJob.Envelopes -> "sobres"
                    }
                    val name = "${title.value.ifBlank { "Documento" }} ($kind)"
                    documents.add(name, result, media)
                    "Creado «$name» en tus documentos"
                }
            } catch (error: IllegalArgumentException) {
                error.message ?: "No se pudo combinar"
            }
        }
    }

    /**
     * Inserta la imagen del archivo [uri] en el cursor. La imagen se guarda con el documento
     * al momento; el motor la ajusta al ancho disponible.
     */
    fun insertImage(uri: Uri, scanned: Boolean = false) {
        viewModelScope.launch {
            val notice = try {
                val picked = withContext(Dispatchers.IO) { readPicked(uri) }
                if (loadState != LoadState.READY) {
                    "El documento todavía se está preparando"
                } else {
                    documents.addMedia(documentId, picked.id, picked.bytes)
                    images.put(picked.id, picked.bytes)
                    // Se supone una pantalla de 96 puntos por pulgada: 15 twips por píxel.
                    val plain = Image(picked.id, picked.size.width * TwipsPerPixel, picked.size.height * TwipsPerPixel)
                    // Una hoja escaneada entra en gris y con contraste; se puede cambiar después en Figura.
                    val image = if (scanned) {
                        val toned = plain.copy(tone = ImageTone.GRAYSCALE, brightness = ScanBrightness, contrast = ScanContrast)
                        // Se recortan los bordes de la mesa si se distingue la hoja.
                        val page = withContext(Dispatchers.Default) {
                            images.bitmapBlocking(picked.id)?.let(PageFinder::crop)
                        }
                        val shape = page?.let { ImageMeasures.cropTo(toned, it) }
                        if (shape == null) toned else toned.copy(width = shape.width, height = shape.height, crop = shape.crop)
                    } else {
                        plain
                    }
                    session.execute("insertar.imagen", CommandArgs.Picture(image))
                    null
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo insertar la imagen"
            }
            if (notice != null) exportNotice = notice
        }
    }

    /** Inserta la imagen que haya en el portapapeles del sistema, si la hay. */
    fun pasteClipboardImage() {
        val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        val clip = manager?.primaryClip
        val item = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        val uri = item?.uri
        val isImage = clip?.description?.hasMimeType("image/*") == true
        if (uri == null || !isImage) {
            AppLog.w("Imagen", "Pegar imagen: no hay ninguna imagen en el portapapeles")
            exportNotice = "No hay ninguna imagen copiada"
            return
        }
        insertImage(uri)
    }

    /**
     * Inserta una forma dibujada con [spec] en el cursor, como una imagen del documento. Con
     * [widthCm] nace de ese ancho (de ese diámetro, en un círculo) y conserva sus proporciones.
     */
    fun insertShape(spec: ShapeSpec, widthCm: Double? = null) {
        viewModelScope.launch {
            if (loadState != LoadState.READY) {
                exportNotice = "El documento todavía se está preparando"
                return@launch
            }
            val kind = ShapeKind.named(spec.kind)
            val id = storeShape(spec)
            val (width, height) = ShapeMeasures.startingSize(kind, widthCm)
            val image = Image(id, width, height, altText = kind.label, shape = spec)
            session.execute("insertar.imagen", CommandArgs.Picture(image))
        }
    }

    /**
     * Pone en el documento lo dibujado a mano: una imagen suelta por página, delante del texto y
     * en el mismo sitio donde se trazó. [done] recibe si se pudo.
     */
    fun insertDrawing(strokes: List<InkStroke>, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val document = session.state.document
            val placed = try {
                if (loadState != LoadState.READY) null else placeDrawing(document, strokes)
            } catch (error: IOException) {
                AppLog.e("Dibujo", "No se pudo guardar el dibujo", error)
                null
            }
            val inserted = placed != null && session.state.document === document &&
                session.execute("insertar.dibujo", CommandArgs.Drawings(placed))
            if (!inserted) exportNotice = "No se pudo poner el dibujo en esta página. Intenta otra vez."
            done(inserted)
        }
    }

    private suspend fun placeDrawing(document: Document, strokes: List<InkStroke>): List<Pair<Int, Image>>? {
        val full = withContext(layoutDispatcher) { engine.layout(document) }
        val result = ArrayList<Pair<Int, Image>>()
        for ((page, ink) in strokes.groupBy { it.page }) {
            val fragments = full.pages.getOrNull(page)?.fragments ?: return null
            val blocks = fragments.filterIsInstance<TextFragment>()
                .filter { it.position.cell == null }
                .map { it.position.blockIndex }
                .distinct()
            val candidates = (blocks.take(MaxAnchorTries) + blocks.takeLast(MaxAnchorTries) +
                listOfNotNull(blocks.firstOrNull()?.minus(1)) + (document.blocks.size - 1)).distinct()
            val picture = withContext(Dispatchers.Default) { InkPicture.render(ink) }
            var found: Pair<Int, Image>? = null
            for (after in candidates) {
                // Se prueba con un punto diminuto para saber dónde cae una imagen puesta ahí.
                val probe = Image(ProbeId, ProbeTwips, ProbeTwips, wrap = TextWrap.IN_FRONT)
                val index = (after + 1).coerceIn(0, document.blockCount)
                val trial = withContext(layoutDispatcher) {
                    engine.layout(document.replaceBlocks(index, index, listOf(probe)))
                }
                val at = trial.pages.getOrNull(page)?.fragments
                    ?.filterIsInstance<ImageFragment>()
                    ?.firstOrNull { it.image.mediaId == ProbeId } ?: continue
                val id = "dibujo-" + java.util.UUID.randomUUID().toString().take(12)
                documents.addMedia(documentId, id, picture.bytes)
                images.put(id, picture.bytes)
                found = after to Image(
                    id,
                    maxOf(1, LayoutUnits.toTwips(picture.width)),
                    maxOf(1, LayoutUnits.toTwips(picture.height)),
                    wrap = TextWrap.IN_FRONT,
                    altText = "Dibujo a mano",
                    offsetX = LayoutUnits.toTwips(picture.left - at.bounds.left),
                    offsetY = LayoutUnits.toTwips(picture.top - at.bounds.top),
                )
                break
            }
            result.add(found ?: return null)
        }
        return result
    }

    /** Vuelve a dibujar la forma seleccionada con otro contorno o relleno, sin cambiar su tamaño. */
    fun restyleShape(spec: ShapeSpec) {
        viewModelScope.launch {
            if (session.state.selectedPicture?.shape == null) return@launch
            val id = storeShape(spec)
            session.execute("imagen.figura", CommandArgs.ShapeChange(id, spec))
        }
    }

    /** Dibuja la forma y guarda su imagen en el documento; devuelve el nombre con que se guardó. */
    private suspend fun storeShape(spec: ShapeSpec): String {
        val bytes = withContext(Dispatchers.Default) { ShapePicture.render(spec) }
        val id = "forma-" + java.util.UUID.randomUUID().toString().take(12)
        documents.addMedia(documentId, id, bytes)
        images.put(id, bytes)
        return id
    }

    private class PickedImage(val id: String, val bytes: ByteArray, val size: PixelSize)

    private fun readPicked(uri: Uri): PickedImage {
        if (uri.scheme != "content") throw IOException("Esa imagen no se puede abrir desde aquí")
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (out.size() + read > MaxImageBytes) throw IOException("La imagen es demasiado grande")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IOException("No se pudo leer la imagen")
        val size = ImageStore.measure(bytes) ?: throw IOException("Ese archivo no es una imagen que se pueda usar")
        return PickedImage("imagen-" + java.util.UUID.randomUUID().toString().take(12), bytes, size)
    }

    /** Un PDF ya hecho que la pantalla debe compartir o imprimir; se borra al atenderlo. */
    var pdfAction by mutableStateOf<PdfAction?>(null)
        private set

    fun onPdfActionHandled() {
        pdfAction = null
    }

    /** Guarda el documento, tal como se ve ahora, como PDF en el archivo [uri]. */
    fun exportPdf(uri: Uri) {
        viewModelScope.launch {
            exportNotice = try {
                val made = buildPdf() ?: return@launch
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri, "w")
                        ?: throw IOException("No se pudo escribir el archivo")
                    output.use { out -> made.file.inputStream().use { it.copyTo(out) } }
                }
                AppLog.i("Archivo", "Guardado como PDF")
                "Guardado como PDF"
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar el PDF"
            }
        }
    }

    /** Guarda la página [page] (desde 0) como imagen PNG en el archivo [uri]. */
    fun exportPageImage(uri: Uri, page: Int) = exportImages(uri) { layout, out ->
        if (PageImageExporter.writePage(layout, page, images, out, paperGrid)) "Página ${page + 1} guardada como imagen"
        else "Esa página ya no existe"
    }

    /** Guarda todas las páginas como imágenes PNG dentro de un ZIP en el archivo [uri]. */
    fun exportAllPageImages(uri: Uri) = exportImages(uri) { layout, out ->
        val count = PageImageExporter.writeAll(layout, images, out, paperGrid)
        if (count == 1) "Guardada 1 página como imagen" else "Guardadas $count páginas como imágenes"
    }

    private fun exportImages(uri: Uri, write: (DocumentLayout, OutputStream) -> String) {
        viewModelScope.launch {
            exportNotice = try {
                if (loadState != LoadState.READY) {
                    "El documento todavía se está preparando"
                } else {
                    val document = session.state.document
                    // La paginación y el dibujo comparten hilo: la caché de medidas no admite concurrencia.
                    withContext(layoutDispatcher) {
                        val output = context.contentResolver.openOutputStream(uri, "w")
                            ?: throw IOException("No se pudo escribir el archivo")
                        output.use { write(engine.layout(document), it) }
                    }
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                error.message ?: "No se pudo guardar la imagen"
            }
        }
    }

    /** Prepara el PDF para enviarlo a otra app. */
    fun sharePdf() = prepareAndRun { pdfAction = PdfAction.Share(it.file, it.name) }

    /** El papel cuadriculado que se imprime y se exporta; null si no se pidió. La pantalla lo actualiza. */
    @Volatile
    var paperGrid: PaperGrid? = null

    /** Prepara el PDF para el diálogo de impresión de Android. */
    fun printPdf() = prepareAndRun { pdfAction = PdfAction.Print(it.file, it.name, it.pages) }

    private fun prepareAndRun(then: (MadePdf) -> Unit) {
        viewModelScope.launch {
            try {
                buildPdf()?.let(then)
            } catch (error: IOException) {
                AppLog.e("Editor", "Fallo de archivo", error)
                exportNotice = error.message ?: "No se pudo preparar el PDF"
            }
        }
    }

    /** Pagina el documento actual y lo escribe en una carpeta temporal; avisa si no puede. */
    private suspend fun buildPdf(): MadePdf? {
        if (loadState != LoadState.READY) {
            exportNotice = "El documento todavía se está preparando"
            return null
        }
        val document = session.state.document
        val title = documents.documents.first().firstOrNull { it.id == documentId }?.title.orEmpty()
        val name = PdfNames.fileName(title)
        // La paginación y el dibujo comparten hilo: la caché de medidas no admite concurrencia.
        return withContext(layoutDispatcher) {
            val folder = File(context.cacheDir, "pdf").apply { mkdirs() }
            folder.listFiles()?.forEach { it.delete() }
            val file = File(folder, name)
            val pages = file.outputStream().use { PdfExporter.write(engine.layout(document), images, it, paperGrid) }
            MadePdf(file, name, pages)
        }
    }

    /** Si se enseña el porcentaje al cambiar el zoom. */
    val zoomIndicator: StateFlow<Boolean> = preferences.editing
        .map { it.zoomIndicator }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setZoomIndicator(shown: Boolean) {
        viewModelScope.launch { preferences.updateEditing { it.copy(zoomIndicator = shown) } }
    }

    /** El panel de navegación va a la derecha. */
    val navigationRight: StateFlow<Boolean> = preferences.editing
        .map { it.navigationRight }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setNavigationRight(right: Boolean) {
        viewModelScope.launch { preferences.updateEditing { it.copy(navigationRight = right) } }
    }

    /** Subir y bajar de línea necesita saber dónde se cortaron las líneas. */
    val lineNavigator: LineNavigator = object : LineNavigator {
        override fun lineStart(position: DocPosition): DocPosition =
            mutableLayout.value?.lineStart(position) ?: position.copy(offset = 0)

        override fun lineEnd(position: DocPosition): DocPosition =
            mutableLayout.value?.lineEnd(position) ?: position

        override fun vertical(position: DocPosition, direction: Int, goalX: Float?): LineMove? =
            mutableLayout.value?.moveVertically(position, direction, goalX)
                ?.let { LineMove(it.position, it.goalX) }
    }

    init {
        // Los cambios y comentarios nuevos se firman con el nombre del perfil.
        viewModelScope.launch {
            preferences.profile.collect { profile -> session.editor.setReviewer(profile.name) }
        }
        session.addListener { change ->
            revision++
            if (change.textChanged && loadState == LoadState.READY) {
                val document = session.state.document
                pending.value = document
                saver.changed(document)
            }
        }
        viewModelScope.launch {
            // StateFlow descarta los pasos intermedios si se escribe más rápido de lo que se pagina.
            pending.filterNotNull().collect { document ->
                var ready: DocumentLayout? = null
                if (mutableLayout.value == null) {
                    // Primera vez: se enseñan ya las primeras páginas, aunque falte el resto.
                    val first = withContext(layoutDispatcher) { engine.layout(document, FirstPages) }
                    mutableLayout.value = first
                    if (first.complete) ready = first
                }
                val result = ready ?: withContext(layoutDispatcher) { engine.layout(document) }
                mutableLayout.value = result
                // La paginación llega después: si cambió el número de páginas, se anota.
                if (!discarded && saver.automatic && result.pages.size != savedPages && document === session.state.document) {
                    saver.changed(document)
                }
            }
        }
        viewModelScope.launch {
            try {
                val content = documents.content(documentId)
                if (content == null) {
                    loadState = LoadState.MISSING
                } else {
                    savedPages = documents.documents.first()
                        .firstOrNull { it.id == documentId }?.pageCount ?: 0
                    // Las imágenes ya no se cargan aquí: cada una se lee al dibujarla por primera vez.
                    session.open(content)
                    pending.value = session.state.document
                    if (startsEditable) baseline = session.state.document
                    loadedContent = content
                    loadState = LoadState.READY
                    val draft = withContext(Dispatchers.IO) { recovery.read() }
                    if (draft != null && draft != content) recoveredDraft = draft else if (draft != null) clearRecovery()
                    AppLog.i("Editor", "Documento abierto: ${session.state.document.sections.sumOf { it.blocks.size }} bloques, ${savedPages} páginas")
                }
            } catch (error: IOException) {
                AppLog.e("Editor", "No se pudo abrir el documento", error)
                // No se abre ni se guarda nada: el archivo se queda como está.
                loadState = LoadState.UNREADABLE
            }
        }
    }

    /**
     * Enseña [document] en vez del real mientras se arrastra algo (el texto se acomoda alrededor de
     * la imagen en su sitio provisional); null vuelve al documento real. No se guarda nada.
     */
    fun previewDocument(document: Document?) {
        pending.value = document ?: session.state.document
    }

    /** Mientras solo hay el principio maquetado, el número de páginas es el guardado, no ese. */
    private fun pageCount(): Int {
        val current = mutableLayout.value
        return if (current != null && current.complete) current.pages.size else savedPages.coerceAtLeast(1)
    }

    override fun onCleared() {
        saveOnLeave()
    }
}

/** Las fotos de un teléfono pesan varios MB; más de esto no se acepta. */
private const val MaxImageBytes = 25 * 1024 * 1024

/** Tamaño máximo del archivo de datos de una combinación. */
private const val MaxMergeBytes = 20 * 1024 * 1024

private const val TwipsPerPixel = 15

private const val ScanBrightness = 12
private const val ScanContrast = 35

private const val ProbeId = "sonda-de-dibujo"
private const val ProbeTwips = 20
private const val MaxAnchorTries = 3
