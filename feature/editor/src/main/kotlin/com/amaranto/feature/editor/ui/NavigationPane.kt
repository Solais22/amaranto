package com.amaranto.feature.editor.ui

import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.model.Outline
import com.amaranto.core.model.ReadingTime
import com.amaranto.core.model.TextStatistics

/**
 * Panel de navegación: lista los títulos del documento, marca la sección donde está el cursor y
 * salta al pulsar uno. Se actualiza al editar o mover el cursor. Va fijo junto a la hoja en una
 * pantalla ancha o, en un teléfono apaisado, flota encima ([overlay]). [right] lo pone en el lado
 * derecho; [onSwapSide] lo cambia de lado y [onClose] lo cierra (solo cuando flota).
 */
@Composable
fun NavigationPane(
    host: EditorHost,
    right: Boolean,
    overlay: Boolean,
    onSwapSide: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val headings = host.observe { Outline.of(state.document) }
    val block = host.observe { state.selection.focus.blockIndex }
    val current = remember(headings, block) { Outline.indexAt(headings, block) }
    val words = host.observe { TextStatistics.of(state.document).words }
    val minutes = ReadingTime.minutes(words)

    Column(
        modifier = modifier
            .padding(
                start = if (right) 0.dp else GlassTokens.Space.S,
                end = if (right) GlassTokens.Space.S else 0.dp,
                bottom = GlassTokens.Space.S,
            )
            .width(GlassTokens.Size.NavPaneWidth)
            .fillMaxHeight()
            .glass(RoundedCornerShape(GlassTokens.Radius.Card), GlassElevation.Card)
            .padding(GlassTokens.Space.M)
            .semantics { paneTitle = "Navegación" },
        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Navegación",
                style = MaterialTheme.typography.titleMedium,
                color = palette.content,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                AmarantoIcons.SwapSides,
                if (right) "Pasar el panel a la izquierda" else "Pasar el panel a la derecha",
                onClick = onSwapSide,
                size = GlassTokens.Size.RoundButtonSmall,
            )
            if (overlay) {
                GlassIconButton(
                    AmarantoIcons.Close, "Cerrar el panel", onClick = onClose,
                    size = GlassTokens.Size.RoundButtonSmall,
                )
            }
        }
        Text(
            if (minutes > 0) "Lectura de unos $minutes min · $words palabras" else "Sin texto todavía",
            style = MaterialTheme.typography.bodySmall,
            color = palette.content,
        )
        if (headings.isEmpty()) {
            Text(
                "Aplica los estilos Título 1, 2 o 3 y aquí aparecerán tus títulos.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.content,
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            itemsIndexed(headings) { position, heading ->
                val chosen = position == current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = GlassTokens.Size.Touch)
                        .shapedPressClickable(
                            RoundedCornerShape(GlassTokens.Radius.GroupInner),
                            onClick = {
                                host.goTo(heading)
                                // Un panel flotante se aparta al elegir, para dejar ver la hoja.
                                if (overlay) onClose()
                            },
                        )
                        .semantics { selected = chosen }
                        .glass(
                            shape = RoundedCornerShape(GlassTokens.Radius.GroupInner),
                            elevation = GlassElevation.Flat,
                            tint = if (chosen) palette.accent else null,
                        )
                        // Cada nivel entra un poco más.
                        .padding(
                            start = GlassTokens.Space.S + GlassTokens.Space.M * (heading.level - 1).coerceAtLeast(0),
                            end = GlassTokens.Space.S,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        heading.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (chosen) palette.onAccent else palette.content,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
