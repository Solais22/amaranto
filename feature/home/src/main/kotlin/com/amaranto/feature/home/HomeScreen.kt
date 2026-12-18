package com.amaranto.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassAvatar
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.GlassSearchField
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.SectionHeader
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.staggeredAppear
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.ui.DocumentListRow
import com.amaranto.data.format.DateLabels
import com.amaranto.data.model.DocumentSummary
import com.amaranto.data.model.TemplateKind
import java.time.ZoneId

private const val RecentOrigin = "inicio-recientes"

private enum class HomeSheet { None, Menu, Notifications, Filters, Suggested }

@Composable
fun HomeScreen(
    onOpenDocument: (id: String, origin: String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWordFile: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(HomeSheet.None) }
    val zone = ZoneId.systemDefault()
    val heading = headingFor(state.now.atZone(zone).hour, state.name)

    // El campo manda: cada cambio de texto se envía al ViewModel.
    val search = remember { TextFieldState(state.query) }
    LaunchedEffect(search) {
        snapshotFlow { search.text.toString() }.collect(viewModel::onQueryChange)
    }

    LaunchedEffect(state.documentToOpen) {
        state.documentToOpen?.let { id ->
            viewModel.onDocumentOpened()
            onOpenDocument(id, RecentOrigin)
        }
    }

    val menuButton: @Composable () -> Unit = {
        GlassIconButton(
            icon = AmarantoIcons.Menu,
            description = "Menú",
            onClick = { sheet = HomeSheet.Menu },
        )
    }
    val headerActions: @Composable () -> Unit = {
        GlassIconButton(
            icon = AmarantoIcons.Bell,
            description = "Notificaciones",
            onClick = { sheet = HomeSheet.Notifications },
        )
        GlassAvatar(name = state.name, onClick = onOpenSettings)
    }

    fun detail(document: DocumentSummary) =
        "${DateLabels.day(document.updatedAt, state.now, zone)} · ${DateLabels.pages(document.pageCount)}"

    GlassScaffold(
        title = heading.title,
        navigationIcon = menuButton,
        actions = { headerActions() },
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.L)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    menuButton()
                    Spacer(Modifier.weight(1f))
                    headerActions()
                }
                Column {
                    heading.overline?.let { greeting ->
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodyLarge,
                            color = LocalGlassPalette.current.contentSecondary,
                        )
                    }
                    Text(
                        text = heading.title,
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        overlay = {
            GlassSheet(
                visible = sheet == HomeSheet.Menu,
                title = "Menú",
                onDismiss = { sheet = HomeSheet.None },
            ) {
                SheetAction(AmarantoIcons.FolderOpen, "Abrir un archivo de Word", onClick = {
                    sheet = HomeSheet.None
                    onOpenWordFile()
                })
                if (state.featuredHidden) {
                    SheetAction(AmarantoIcons.Reading, "Volver a mostrar el sugerido", onClick = {
                        sheet = HomeSheet.None
                        viewModel.showFeatured()
                    })
                }
                SheetAction(AmarantoIcons.Grid, "Biblioteca", onClick = {
                    sheet = HomeSheet.None
                    onOpenLibrary()
                })
                SheetAction(AmarantoIcons.Document, "Plantillas", onClick = {
                    sheet = HomeSheet.None
                    onOpenTemplates()
                })
                SheetAction(AmarantoIcons.Settings, "Ajustes", onClick = {
                    sheet = HomeSheet.None
                    onOpenSettings()
                })
            }
            GlassSheet(
                visible = sheet == HomeSheet.Suggested,
                title = "Sugerido",
                onDismiss = { sheet = HomeSheet.None },
            ) {
                state.featured?.let { featured ->
                    SheetAction(AmarantoIcons.Reading, "Abrir ${featured.title}", onClick = {
                        sheet = HomeSheet.None
                        onOpenDocument(featured.id, FeaturedOrigin)
                    })
                    if (state.featuredPinned) {
                        SheetAction(AmarantoIcons.Unlock, "Dejar de fijar: sugerir el último que edité", onClick = {
                            sheet = HomeSheet.None
                            viewModel.unpinFeatured()
                        })
                    } else {
                        SheetAction(AmarantoIcons.Lock, "Fijar este documento como sugerido", onClick = {
                            sheet = HomeSheet.None
                            viewModel.pinFeatured(featured.id)
                        })
                    }
                    SheetAction(AmarantoIcons.Close, "Quitar el sugerido de Inicio", onClick = {
                        sheet = HomeSheet.None
                        viewModel.hideFeatured(featured.id)
                    })
                }
            }
            GlassSheet(
                visible = sheet == HomeSheet.Notifications,
                title = "Notificaciones",
                onDismiss = { sheet = HomeSheet.None },
            ) {
                Text("No tienes notificaciones.", style = MaterialTheme.typography.bodyLarge)
            }
            GlassSheet(
                visible = sheet == HomeSheet.Filters,
                title = "Mostrar",
                onDismiss = { sheet = HomeSheet.None },
            ) {
                SheetAction(
                    icon = AmarantoIcons.Document,
                    label = "Todos los documentos",
                    selected = !state.favoritesOnly,
                    onClick = {
                        viewModel.onFavoritesOnlyChange(false)
                        sheet = HomeSheet.None
                    },
                )
                SheetAction(
                    icon = AmarantoIcons.Star,
                    label = "Solo favoritos",
                    selected = state.favoritesOnly,
                    onClick = {
                        viewModel.onFavoritesOnlyChange(true)
                        sheet = HomeSheet.None
                    },
                )
            }
        },
    ) {
        item(key = "buscador") {
            GlassSearchField(
                state = search,
                onFilterClick = { sheet = HomeSheet.Filters },
            )
        }
        val results = state.results
        if (results != null) {
            item(key = "titulo-resultados") {
                SectionHeader(
                    title = if (state.favoritesOnly) "Favoritos" else "Resultados",
                    actionLabel = if (state.favoritesOnly) "Quitar filtro" else null,
                    onAction = { viewModel.onFavoritesOnlyChange(false) },
                )
            }
            if (results.isEmpty()) {
                item(key = "sin-resultados") {
                    Text("No hay documentos que coincidan.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            itemsIndexed(results, key = { _, document -> "resultado-${document.id}" }) { _, document ->
                DocumentListRow(
                    document = document,
                    subtitle = detail(document),
                    origin = RecentOrigin,
                    onOpen = { onOpenDocument(document.id, RecentOrigin) },
                )
            }
        } else {
            state.featured?.let { featured ->
                item(key = "destacado") {
                    FeaturedCard(
                        document = featured,
                        detail = "${DateLabels.relative(featured.updatedAt, state.now, zone)} · " +
                            DateLabels.pages(featured.pageCount),
                        pinned = state.featuredPinned,
                        onOpen = { onOpenDocument(featured.id, FeaturedOrigin) },
                        onMenu = { sheet = HomeSheet.Suggested },
                    )
                }
            }
            item(key = "titulo-plantillas") {
                SectionHeader("Empezar")
            }
            item(key = "accesos") {
                QuickActions(
                    actions = listOf(
                        QuickAction("En blanco", AmarantoIcons.Plus, "Crear un documento en blanco") {
                            viewModel.create(TemplateKind.Blank)
                        },
                        QuickAction("Abrir Word", AmarantoIcons.FolderOpen, "Abrir un archivo de Word", onOpenWordFile),
                        QuickAction("Favoritos", AmarantoIcons.Star, "Ver solo los favoritos") {
                            viewModel.onFavoritesOnlyChange(true)
                        },
                        QuickAction("Plantillas", AmarantoIcons.Document, "Ver todas las plantillas", onOpenTemplates),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.recents.isNotEmpty()) {
                item(key = "titulo-recientes") {
                    SectionHeader("Recientes", actionLabel = "Ver todo", onAction = onOpenLibrary)
                }
            }
            if (state.loaded && state.featured == null) {
                item(key = "sin-documentos") {
                    Text(
                        text = "Todavía no tienes documentos. Elige una plantilla para crear el primero.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            itemsIndexed(state.recents, key = { _, document -> document.id }) { index, document ->
                DocumentListRow(
                    document = document,
                    subtitle = detail(document),
                    origin = RecentOrigin,
                    onOpen = { onOpenDocument(document.id, RecentOrigin) },
                    modifier = Modifier.staggeredAppear(index),
                )
            }
        }
    }
}
