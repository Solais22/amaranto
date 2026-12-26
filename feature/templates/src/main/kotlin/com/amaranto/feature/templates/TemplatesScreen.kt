package com.amaranto.feature.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.GlassSearchField
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.staggeredAppear
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.data.model.TemplateCategory

private const val TemplatesOrigin = "plantillas"
private const val MinColumns = 2
private const val MaxColumns = 4

@Composable
fun TemplatesScreen(
    onOpenDocument: (id: String, origin: String) -> Unit,
    viewModel: TemplatesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val columns = with(LocalDensity.current) {
        val content = minOf(windowWidth.toDp(), GlassTokens.Size.MaxContentWidth)
        (content / GlassTokens.Size.GridCell).toInt().coerceIn(MinColumns, MaxColumns)
    }

    // El campo manda: cada cambio de texto se envía al ViewModel.
    val search = remember { TextFieldState(state.query) }
    LaunchedEffect(search) {
        snapshotFlow { search.text.toString() }.collect(viewModel::onQueryChange)
    }

    LaunchedEffect(state.documentToOpen) {
        state.documentToOpen?.let { id ->
            viewModel.onDocumentOpened()
            onOpenDocument(id, TemplatesOrigin)
        }
    }

    LaunchedEffect(Unit) { viewModel.refreshOwn() }

    GlassScaffold(
        title = "Plantillas",
        actions = {
            GlassIconButton(
                icon = if (state.searching) AmarantoIcons.Close else AmarantoIcons.Search,
                description = if (state.searching) "Cerrar búsqueda" else "Buscar plantillas",
                onClick = {
                    search.clearText()
                    viewModel.onToggleSearch()
                },
            )
        },
    ) {
        if (state.searching) {
            item(key = "buscador") {
                GlassSearchField(
                    state = search,
                    placeholder = "Buscar plantillas…",
                )
            }
        }
        item(key = "categorias") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
                // Margen interior para que el difuminado del óvalo seleccionado no se corte en los bordes.
                contentPadding = PaddingValues(horizontal = GlassTokens.Shadow.Spread, vertical = GlassTokens.Space.S),
            ) {
                item(key = "todas") {
                    GlassChip(
                        label = "Todas",
                        selected = state.category == null,
                        onClick = { viewModel.onCategoryChange(null) },
                    )
                }
                items(TemplateCategory.entries, key = { it.name }) { category ->
                    GlassChip(
                        label = category.label,
                        selected = state.category == category,
                        onClick = { viewModel.onCategoryChange(category) },
                    )
                }
            }
        }
        if (state.own.isNotEmpty() && state.category == null && !state.searching) {
            item(key = "propias") { Text("Mis plantillas", style = MaterialTheme.typography.titleMedium) }
            items(state.own.size, key = { "propia-" + state.own[it].id }) { index ->
                val template = state.own[index]
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { viewModel.createOwn(template) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        GlassIconButton(
                            icon = AmarantoIcons.Close,
                            description = "Borrar la plantilla ${template.name}",
                            onClick = { viewModel.deleteOwn(template) },
                        )
                    }
                }
            }
        }
        if (state.templates.isEmpty()) {
            item(key = "vacio") {
                Text("No hay plantillas que coincidan.", style = MaterialTheme.typography.bodyLarge)
            }
        }
        val rows = state.templates.chunked(columns)
        items(rows.size, key = { rows[it].first().name }) { rowIndex ->
            val row = rows[rowIndex]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredAppear(rowIndex),
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
            ) {
                row.forEach { template ->
                    TemplateCard(
                        template = template,
                        onClick = { viewModel.create(template) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Huecos para que la última fila no estire sus tarjetas.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
