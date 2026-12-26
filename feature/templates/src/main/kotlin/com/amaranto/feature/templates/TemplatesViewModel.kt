package com.amaranto.feature.templates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.data.documents.UserTemplate
import com.amaranto.data.documents.UserTemplates
import com.amaranto.data.model.TemplateCategory
import com.amaranto.data.model.TemplateKind
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class TemplatesViewModel @Inject constructor(
    private val documents: DocumentRepository,
    private val ownTemplates: UserTemplates,
) : ViewModel() {

    private val state = MutableStateFlow(TemplatesUiState())
    val uiState: StateFlow<TemplatesUiState> = state.asStateFlow()

    fun onCategoryChange(category: TemplateCategory?) = state.update {
        it.copy(category = category, templates = templatesFor(category, it.query))
    }

    fun onQueryChange(query: String) = state.update {
        it.copy(query = query, templates = templatesFor(it.category, query))
    }

    fun onToggleSearch() = state.update {
        it.copy(searching = !it.searching, query = "", templates = templatesFor(it.category, ""))
    }

    fun create(template: TemplateKind) {
        viewModelScope.launch {
            val id = documents.create(template)
            state.update { it.copy(documentToOpen = id) }
        }
    }

    /** Se vuelve a leer al entrar en la pantalla: se guardan desde el editor. */
    fun refreshOwn() {
        viewModelScope.launch {
            val own = withContext(Dispatchers.IO) { ownTemplates.list() }
            state.update { it.copy(own = own) }
        }
    }

    fun createOwn(template: UserTemplate) {
        viewModelScope.launch {
            val loaded = try {
                withContext(Dispatchers.IO) { ownTemplates.load(template.id) }
            } catch (_: IOException) {
                null
            }
            if (loaded == null) {
                refreshOwn()
                return@launch
            }
            val id = documents.add(template.name, loaded.first, loaded.second)
            state.update { it.copy(documentToOpen = id) }
        }
    }

    fun deleteOwn(template: UserTemplate) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ownTemplates.delete(template.id) }
            } catch (_: IOException) {
                // Si no se pudo borrar, seguirá en la lista.
            }
            refreshOwn()
        }
    }

    fun onDocumentOpened() = state.update { it.copy(documentToOpen = null) }
}
