package com.amaranto.feature.home

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.ui.icon
import com.amaranto.data.model.TemplateKind

/** Las cinco plantillas de Inicio, en el orden de la referencia. */
private val Shortcuts = listOf(
    TemplateKind.Blank,
    TemplateKind.Letter,
    TemplateKind.Resume,
    TemplateKind.Report,
    TemplateKind.Essay,
)

@Composable
internal fun TemplateShortcuts(
    onCreate: (TemplateKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        // El margen va dentro para que la sombra de los círculos no se recorte.
        contentPadding = PaddingValues(horizontal = GlassTokens.Shadow.Spread, vertical = GlassTokens.Space.S),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items(Shortcuts, key = { it.name }) { template ->
            val source = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .width(GlassTokens.Size.TemplateItemWidth)
                    .pressClickable(
                        onClick = { onCreate(template) },
                        onClickLabel = "Crear: ${template.title}",
                        interactionSource = source,
                        // La onda del estilo Material se dibuja solo sobre el círculo, no sobre el rectángulo.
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
                        imageVector = template.icon,
                        contentDescription = null,
                        modifier = Modifier.size(GlassTokens.Size.IconLarge),
                    )
                }
                Text(
                    text = template.shortTitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
