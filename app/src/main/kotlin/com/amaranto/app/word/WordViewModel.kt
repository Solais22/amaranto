package com.amaranto.app.word

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.data.documents.ExternalOrigins
import com.amaranto.core.docx.ShapeMedia
import com.amaranto.core.model.log.AppLog
import com.amaranto.feature.editor.media.ShapePicture
import com.amaranto.data.word.WordTransfer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que se le cuenta a la persona después de abrir o guardar un archivo. */
data class WordNotice(val title: String, val lines: List<String>)

data class WordUiState(
    /** Lo que se está haciendo; null si no hay nada en marcha. */
    val busy: String? = null,
    val notice: WordNotice? = null,
    /** Documento recién importado que hay que abrir en el editor. */
    val documentToOpen: String? = null,
)

/** El documento que espera a que se elija dónde guardarlo. */
private const val ExportKey = "documentoPorGuardar"

private const val OpenFailed = "No se pudo abrir"
private const val SaveFailed = "No se pudo guardar"

/** Abrir y guardar archivos de Word desde cualquier pantalla de la app. */
@HiltViewModel
class WordViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val transfer: WordTransfer,
    private val documents: DocumentRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val state = MutableStateFlow(WordUiState())
    val uiState: StateFlow<WordUiState> = state.asStateFlow()

    /**
     * Abre el archivo [uri]. Con [external] llegó de otra app: el documento queda protegido y se abre solo
     * para leer hasta que se acepte editar la copia.
     */
    fun open(uri: Uri, external: Boolean = false) {
        if (state.value.busy != null) return
        state.value = WordUiState(busy = "Abriendo el archivo…")
        viewModelScope.launch {
            state.value = try {
                val opened = transfer.open(uri)
                if (external) ExternalOrigins(context).mark(opened.documentId)
                AppLog.i("Word", "Archivo abierto; avisos: ${opened.warnings.size}")
                val notice = opened.warnings.takeIf { it.isNotEmpty() }?.let {
                    WordNotice(
                        "Se abrió con cambios",
                        listOf("Tu archivo original no se ha modificado. En la copia de Amaranto:") +
                            it.map { warning -> "• $warning" },
                    )
                }
                WordUiState(notice = notice, documentToOpen = opened.documentId)
            } catch (error: IOException) {
                AppLog.e("Word", "Fallo de archivo", error)
                failure(OpenFailed, error)
            }
        }
    }

    /** Se anota qué documento guardar mientras la persona elige la carpeta. */
    fun prepareExport(documentId: String) {
        savedState[ExportKey] = documentId
    }

    /** [uri] es null si se cerró el selector sin elegir. */
    fun export(uri: Uri?) {
        val id = savedState.remove<String>(ExportKey) ?: return
        if (uri == null || state.value.busy != null) return
        state.value = WordUiState(busy = "Guardando como Word…")
        viewModelScope.launch {
            state.value = try {
                val content = documents.content(id)
                val title = documents.documents.first().firstOrNull { it.id == id }?.title
                if (content == null || title == null) {
                    WordUiState(notice = WordNotice(SaveFailed, listOf("Ese documento ya no existe.")))
                } else {
                    transfer.save(uri, id, content, title) { document, media ->
                        // Las figuras viajan dibujadas a su tamaño actual, no con la imagen fija original.
                        val ready = ShapeMedia.resolve(document, media, ShapePicture::renderFor)
                        ready.document to ready.media
                    }
                    WordUiState(
                        notice = WordNotice("Guardado como Word", listOf("«$title» ya está en la carpeta que elegiste.")),
                    )
                }
            } catch (error: IOException) {
                AppLog.e("Word", "Fallo de archivo", error)
                failure(SaveFailed, error)
            }
        }
    }

    /** El teléfono no tiene con qué elegir archivos. */
    fun onPickerMissing() {
        state.value = WordUiState(
            notice = WordNotice("No se pueden elegir archivos", listOf("Este teléfono no tiene un selector de archivos.")),
        )
    }

    fun onDocumentOpened() = state.update { it.copy(documentToOpen = null) }

    fun onNoticeClosed() = state.update { it.copy(notice = null) }

    private fun failure(title: String, error: IOException) =
        WordUiState(notice = WordNotice(title, listOf(error.message ?: "Ocurrió un error.")))
}
