package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Fila de ajustes: icono en círculo, título, explicación y flecha. */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick, interactionSource = source, showRipple = false)
            .glass(shape, GlassElevation.Card)
            .shapedRipple(source, shape)
            .heightIn(min = GlassTokens.Size.RowMinHeight)
            .padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.S),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(GlassTokens.Size.RoundButtonSmall)
                .glass(CircleShape, GlassElevation.Flat),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(GlassTokens.Size.IconSmall))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentSecondary,
            )
        }
        Icon(
            imageVector = AmarantoIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(GlassTokens.Size.IconSmall),
            tint = palette.contentTertiary,
        )
    }
}

@LightDarkPreviews
@Composable
private fun SettingsRowPreview() = GlassPreview {
    SettingsRow(
        icon = AmarantoIcons.Palette,
        title = "Apariencia",
        subtitle = "Estilo, colores y animaciones",
        shape = groupShape(0, 1),
        onClick = {},
    )
}
