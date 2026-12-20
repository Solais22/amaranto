package com.amaranto.feature.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.data.documents.ExternalOrigins
import com.amaranto.data.documents.matching
import com.amaranto.data.model.TemplateKind
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val StopTimeoutMillis = 5_000L

/** Tiempo durante el que se ofrece deshacer el envío a la papelera. */
private const val UndoWindowMillis = 5_000L

private data class LibraryInput(
    val filter: LibraryFilter = LibraryFilter.All,
    val query: String = "",
    val searching: Boolean = false,
    val selectedId: String? = null,
    val trashedId: String? = null,
    val documentToOpen: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val documents: DocumentRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /** Los documentos que llegaron de otra app y siguen protegidos. */
    fun externalOriginals(): Set<String> = ExternalOrigins(context).all()

    private val input = MutableStateFlow(LibraryInput())
    private var undoTimer: Job? = null

    val uiState: StateFlow<LibraryUiState> =
        combine(documents.documents, documents.trash, input) { active, trash, current ->
            val all = if (current.filter == LibraryFilter.Trash) trash else active
            LibraryUiState(
                loaded = true,
                filter = current.filter,
                query = current.query,
                searching = current.searching,
                documents = all.filteredBy(current.filter).matching(current.query),
                now = Instant.now(),
                selected = all.firstOrNull { it.id == current.selectedId },
                trashedId = current.trashedId,
                documentToOpen = current.documentToOpen,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(StopTimeoutMillis), LibraryUiState())

    init {
        viewModelScope.launch { documents.purgeExpired() }
    }

    fun onFilterChange(filter: LibraryFilter) = input.update { it.copy(filter = filter, selectedId = null) }

    fun restore(id: String) {
        viewModelScope.launch { documents.restore(id) }
    }

    fun deleteForever(id: String) {
        viewModelScope.launch { documents.deleteForever(id) }
    }

    fun onQueryChange(query: String) = input.update { it.copy(query = query) }

    /** Muestra u oculta el buscador; al ocultarlo se borra la búsqueda. */
    fun onToggleSearch() = input.update {
        it.copy(searching = !it.searching, query = "")
    }

    fun onSelect(id: String?) = input.update { it.copy(selectedId = id) }

    fun create(template: TemplateKind) {
        viewModelScope.launch {
            val id = documents.create(template)
            input.update { it.copy(documentToOpen = id) }
        }
    }

    fun onDocumentOpened() = input.update { it.copy(documentToOpen = null) }

    fun rename(id: String, title: String) {
        viewModelScope.launch { documents.rename(id, title) }
    }

    fun duplicate(id: String) {
        viewModelScope.launch { documents.duplicate(id) }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        viewModelScope.launch { documents.setFavorite(id, favorite) }
    }

    fun moveToTrash(id: String) {
        viewModelScope.launch {
            documents.moveToTrash(id)
            undoTimer?.cancel()
            input.update { it.copy(trashedId = id) }
            undoTimer = viewModelScope.launch {
                delay(UndoWindowMillis)
                input.update { it.copy(trashedId = null) }
            }
        }
    }

    fun undoTrash() {
        val id = input.value.trashedId ?: return
        undoTimer?.cancel()
        input.update { it.copy(trashedId = null) }
        viewModelScope.launch { documents.restore(id) }
    }
}
