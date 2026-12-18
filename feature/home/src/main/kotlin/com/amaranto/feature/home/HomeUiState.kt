package com.amaranto.feature.home

import com.amaranto.data.model.DocumentSummary
import java.time.Instant

data class HomeUiState(
    /** Falso hasta que se ha leído el índice de documentos. */
    val loaded: Boolean = false,
    val name: String = "",
    val query: String = "",
    val favoritesOnly: Boolean = false,
    /** Documento destacado: el último modificado. */
    val featured: DocumentSummary? = null,
    /** El Sugerido es uno que el usuario fijó. */
    val featuredPinned: Boolean = false,
    /** El usuario quitó el Sugerido: la tarjeta no se enseña. */
    val featuredHidden: Boolean = false,
    val recents: List<DocumentSummary> = emptyList(),
    /** Resultados cuando hay búsqueda o filtro; nulo en la vista normal. */
    val results: List<DocumentSummary>? = null,
    val now: Instant = Instant.EPOCH,
    /** Documento recién creado que hay que abrir. */
    val documentToOpen: String? = null,
)
