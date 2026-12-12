package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Fila de documento: miniatura, nombre, detalle y botones. Mantener pulsada abre el menú. */
@Composable
fun DocumentRow(
    title: String,
    subtitle: String,
    tint: DocumentTint,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
) {
    val palette = LocalGlassPalette.current
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            // El menú también se ofrece a los lectores de pantalla como acción propia.
            .semantics {
                if (onMenu != null) {
                    customActions = listOf(
                        CustomAccessibilityAction("Más opciones") {
                            onMenu()
                            true
                        },
                    )
                }
            }
            .pressClickable(
                onClick = onOpen,
                onClickLabel = "Abrir",
                onLongClick = onMenu,
                onLongClickLabel = "Más opciones",
                interactionSource = source,
                showRipple = false,
            )
            .glass(RoundedCornerShape(GlassTokens.Radius.Card), GlassElevation.Card)
            .shapedRipple(source, RoundedCornerShape(GlassTokens.Radius.Card))
            .heightIn(min = GlassTokens.Size.RowMinHeight)
            .padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.S),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DocumentThumbnail(tint)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = GlassTokens.Space.Xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        GlassIconButton(
            icon = AmarantoIcons.ArrowUpRight,
            description = "Abrir $title",
            onClick = onOpen,
            size = GlassTokens.Size.RoundButtonSmall,
            elevation = GlassElevation.Flat,
        )
    }
}

@LightDarkPreviews
@Composable
private fun DocumentRowPreview() = GlassPreview {
    DocumentRow(
        title = "Informe final",
        subtitle = "12 páginas · Hoy",
        tint = DocumentTint.Blue,
        onOpen = {},
        onMenu = {},
    )
}
