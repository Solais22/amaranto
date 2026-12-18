package com.amaranto.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.data.documents.matching
import com.amaranto.data.model.TemplateKind
import com.amaranto.data.preferences.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val RecentCount = 8
private const val StopTimeoutMillis = 5_000L

private data class HomeInput(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val documentToOpen: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val documents: DocumentRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {

    private val input = MutableStateFlow(HomeInput())

    val uiState: StateFlow<HomeUiState> =
        combine(documents.documents, preferences.profile, input) { all, profile, current ->
            val filtering = current.query.isNotBlank() || current.favoritesOnly
            val pinned = all.firstOrNull { it.id == profile.suggestedPinned }
            val suggested = pinned ?: all.firstOrNull()
            val hidden = suggested != null && suggested.id == profile.suggestedHidden
            val shown = suggested.takeUnless { hidden }
            HomeUiState(
                loaded = true,
                name = profile.name,
                query = current.query,
                favoritesOnly = current.favoritesOnly,
                featured = shown,
                featuredPinned = pinned != null && !hidden,
                featuredHidden = hidden,
                recents = all.filter { it.id != shown?.id }.take(RecentCount),
                results = if (filtering) {
                    all.matching(current.query).filter { !current.favoritesOnly || it.favorite }
                } else {
                    null
                },
                now = Instant.now(),
                documentToOpen = current.documentToOpen,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(StopTimeoutMillis), HomeUiState())

    fun onQueryChange(query: String) = input.update { it.copy(query = query) }

    fun onFavoritesOnlyChange(favoritesOnly: Boolean) =
        input.update { it.copy(favoritesOnly = favoritesOnly) }

    fun create(template: TemplateKind) {
        viewModelScope.launch {
            val id = documents.create(template)
            input.update { it.copy(documentToOpen = id) }
        }
    }

    /** Deja [id] como el Sugerido hasta que se suelte. */
    fun pinFeatured(id: String) {
        viewModelScope.launch {
            preferences.updateProfile { it.copy(suggestedPinned = id, suggestedHidden = "") }
        }
    }

    /** Vuelve a sugerir el último documento modificado. */
    fun unpinFeatured() {
        viewModelScope.launch { preferences.updateProfile { it.copy(suggestedPinned = "") } }
    }

    /** Quita la tarjeta de Sugerido de Inicio. */
    fun hideFeatured(id: String) {
        viewModelScope.launch { preferences.updateProfile { it.copy(suggestedHidden = id) } }
    }

    /** Vuelve a enseñar la tarjeta de Sugerido. */
    fun showFeatured() {
        viewModelScope.launch { preferences.updateProfile { it.copy(suggestedHidden = "") } }
    }

    fun onDocumentOpened() = input.update { it.copy(documentToOpen = null) }
}
