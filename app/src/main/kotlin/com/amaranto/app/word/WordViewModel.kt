package com.amaranto.app.word

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.core.model.log.AppLog
import com.amaranto.data.nwish.NwishLink
import com.amaranto.data.word.WordTransfer
import dagger.hilt.android.lifecycle.HiltViewModel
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
    /** PDF elegido que espera a que se decida convertirlo con Nwish. */
    val pdf: Uri? = null,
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
) : ViewModel() {

    private val state = MutableStateFlow(WordUiState())
    val uiState: StateFlow<WordUiState> = state.asStateFlow()

    /** [mimeType] es el tipo que dice el sistema; un PDF no se importa: se ofrece convertirlo con Nwish. */
    fun open(uri: Uri, mimeType: String? = null) {
        if (state.value.busy != null) return
        if (NwishLink.isPdf(mimeType)) {
            state.value = WordUiState(pdf = uri)
            return
        }
        state.value = WordUiState(busy = "Abriendo el archivo…")
        viewModelScope.launch {
            state.value = try {
                val opened = transfer.open(uri)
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
                    transfer.save(uri, id, content, title)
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

    fun onPdfClosed() = state.update { it.copy(pdf = null) }

    /** Nwish no devolvió el Word: se cuenta por qué, salvo que la persona haya cancelado. */
    fun onNwishFailed(code: String?, message: String?) {
        val lines = NwishLink.failureLines(code, message) ?: return
        AppLog.w("Nwish", "Sin Word de Nwish: ${code ?: "sin código"}")
        state.value = WordUiState(notice = WordNotice("No se pudo convertir el PDF", lines))
    }

    fun onNoticeClosed() = state.update { it.copy(notice = null) }

    private fun failure(title: String, error: IOException) =
        WordUiState(notice = WordNotice(title, listOf(error.message ?: "Ocurrió un error.")))
}
