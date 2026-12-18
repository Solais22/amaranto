package com.amaranto.feature.home

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.motion.shapedRipple
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Un acceso rápido de Inicio: un círculo con su icono y su nombre debajo. */
internal class QuickAction(val label: String, val icon: ImageVector, val description: String, val onClick: () -> Unit)

/** Lo que más se hace al abrir la app: empezar un documento, abrir un archivo o ver los favoritos. */
@Composable
internal fun QuickActions(actions: List<QuickAction>, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        // El margen va dentro para que la sombra de los círculos no se recorte.
        contentPadding = PaddingValues(horizontal = GlassTokens.Shadow.Spread, vertical = GlassTokens.Space.S),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items(actions, key = { it.label }) { action ->
            val source = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .width(GlassTokens.Size.TemplateItemWidth)
                    .pressClickable(
                        onClick = action.onClick,
                        onClickLabel = action.description,
                        interactionSource = source,
                        showRipple = false,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
            ) {
                Box(
                    modifier = Modifier
                        .size(GlassTokens.Size.TemplateCircle)
                        .glass(CircleShape, GlassElevation.Card)
                        .shapedRipple(source, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        modifier = Modifier.size(GlassTokens.Size.IconLarge),
                    )
                }
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
