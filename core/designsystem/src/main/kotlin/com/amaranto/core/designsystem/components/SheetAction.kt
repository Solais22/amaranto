package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Opción de una hoja. Si está [selected] se rellena con el acento y muestra una marca. */
@Composable
fun SheetAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val palette = LocalGlassPalette.current
    val color = if (selected) palette.onAccent else palette.content
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick, interactionSource = source, showRipple = false)
            .semantics { this.selected = selected }
            .glass(
                shape = CircleShape,
                elevation = GlassElevation.Flat,
                tint = if (selected) palette.accent else null,
            )
            .shapedRipple(source, CircleShape)
            .heightIn(min = GlassTokens.Size.SearchHeight)
            .padding(horizontal = GlassTokens.Space.L),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(GlassTokens.Size.Icon), tint = color)
        Text(label, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(
                imageVector = AmarantoIcons.Check,
                contentDescription = null,
                modifier = Modifier.size(GlassTokens.Size.IconSmall),
                tint = color,
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun SheetActionPreview() = GlassPreview {
    SheetAction(icon = AmarantoIcons.Edit, label = "Cambiar nombre", onClick = {})
}
