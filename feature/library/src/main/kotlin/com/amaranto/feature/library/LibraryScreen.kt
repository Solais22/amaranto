package com.amaranto.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.GlassSearchField
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.ui.CreateDocumentSheet
import com.amaranto.core.ui.DocumentListRow
import com.amaranto.data.format.DateLabels
import java.time.ZoneId

private const val LibraryOrigin = "biblioteca"

@Composable
fun LibraryScreen(
    onOpenDocument: (id: String, origin: String) -> Unit,
    onOpenWordFile: () -> Unit,
    onSaveAsWord: (id: String, title: String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Se lee al abrir la lista: lo protegido cambia en el editor, no aquí.
    val externalIds = remember { viewModel.externalOriginals() }
    val settings = LocalGlassSettings.current
    var creating by rememberSaveable { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val inTrash = state.filter == LibraryFilter.Trash

    // El campo manda: cada cambio de texto se envía al ViewModel.
    val search = remember { TextFieldState(state.query) }
    LaunchedEffect(search) {
        snapshotFlow { search.text.toString() }.collect(viewModel::onQueryChange)
    }

    LaunchedEffect(state.documentToOpen) {
        state.documentToOpen?.let { id ->
            viewModel.onDocumentOpened()
            onOpenDocument(id, LibraryOrigin)
        }
    }

    GlassScaffold(
        title = "Mis documentos",
        actions = {
            GlassIconButton(
                icon = if (state.searching) AmarantoIcons.Close else AmarantoIcons.Search,
                description = if (state.searching) "Cerrar búsqueda" else "Buscar",
                onClick = {
                    search.clearText()
                    viewModel.onToggleSearch()
                },
            )
            GlassIconButton(
                icon = AmarantoIcons.Plus,
                description = "Nuevo documento",
                onClick = { creating = true },
            )
        },
        overlay = {
            UndoBar(
                visible = state.trashedId != null,
                onUndo = viewModel::undoTrash,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            DocumentMenuSheet(
                document = state.selected,
                onDismiss = { viewModel.onSelect(null) },
                onRename = viewModel::rename,
                onDuplicate = viewModel::duplicate,
                onFavorite = viewModel::setFavorite,
                onTrash = viewModel::moveToTrash,
                onRestore = viewModel::restore,
                onDelete = viewModel::deleteForever,
                onSaveAsWord = onSaveAsWord,
            )
            CreateDocumentSheet(
                visible = creating,
                onDismiss = { creating = false },
                onCreate = { template ->
                    creating = false
                    viewModel.create(template)
                },
                onOpenFile = {
                    creating = false
                    onOpenWordFile()
                },
            )
        },
    ) {
        if (state.searching) {
            item(key = "buscador") {
                GlassSearchField(state = search)
            }
        }
        item(key = "filtros") {
            LazyRow(
                // El margen va dentro para que la sombra de los chips no se recorte.
                contentPadding = PaddingValues(horizontal = GlassTokens.Space.Xs, vertical = GlassTokens.Space.Xs),
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
            ) {
                items(LibraryFilter.entries, key = { it.name }) { filter ->
                    GlassChip(
                        label = filter.label,
                        selected = filter == state.filter,
                        onClick = { viewModel.onFilterChange(filter) },
                    )
                }
            }
        }
        if (inTrash) {
            item(key = "aviso-papelera") {
                Text(
                    text = "Lo que está aquí se borra a los 30 días.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            item(key = "crear") { CreateCard(onClick = { creating = true }) }
        }
        if (state.loaded && state.documents.isEmpty()) {
            item(key = "vacio") {
                Text(
                    text = when {
                        state.query.isNotBlank() -> "No hay documentos que coincidan."
                        inTrash -> "La papelera está vacía."
                        else -> "No hay documentos en esta lista."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        items(state.documents, key = { it.id }, contentType = { "documento" }) { document ->
            val trashedAt = document.trashedAt
            val fromOutside = document.id in externalIds
            DocumentListRow(
                document = document,
                subtitle = DateLabels.pages(document.pageCount) + " · " + (
                    if (trashedAt != null) {
                        DateLabels.daysUntilDeletion(daysLeftInTrash(trashedAt, state.now))
                    } else {
                        DateLabels.day(document.updatedAt, state.now, zone)
                    }
                    ) + if (fromOutside) " · De otra app, protegido" else "",
                origin = LibraryOrigin,
                // Lo de la papelera no se abre: primero se restaura.
                onOpen = {
                    if (trashedAt != null) {
                        viewModel.onSelect(document.id)
                    } else {
                        onOpenDocument(document.id, LibraryOrigin)
                    }
                },
                onMenu = { viewModel.onSelect(document.id) },
                modifier = Modifier
                    .animateItem(
                        fadeInSpec = settings.fadeSpec(),
                        placementSpec = settings.motionSpring(
                            visibilityThreshold = IntOffset.VisibilityThreshold,
                        ),
                        fadeOutSpec = settings.fadeSpec(),
                    ),
            )
        }
    }
}
