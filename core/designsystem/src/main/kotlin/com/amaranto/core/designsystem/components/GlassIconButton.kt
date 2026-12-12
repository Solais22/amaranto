package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/**
 * Botón circular de vidrio. Con [accented] se rellena con el color de acento. Al mantenerlo
 * presionado enseña [description].
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accented: Boolean = false,
    size: Dp = GlassTokens.Size.RoundButton,
    elevation: GlassElevation = GlassElevation.Card,
) {
    val palette = LocalGlassPalette.current
    val hint = rememberHintState()
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressClickable(
                onClick = onClick,
                onLongClickLabel = "Ver el nombre",
                onLongClick = hint::show,
                interactionSource = source,
                showRipple = false,
            )
            .semantics { contentDescription = description }
            .size(maxOf(size, GlassTokens.Size.Touch)),
        contentAlignment = Alignment.Center,
    ) {
        ButtonHint(description, hint)
        Box(
            modifier = Modifier
                .size(size)
                .glass(CircleShape, elevation, tint = if (accented) palette.accent else null)
                .shapedRipple(source, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(GlassTokens.Size.Icon),
                tint = if (accented) palette.onAccent else palette.content,
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun GlassIconButtonPreview() = GlassPreview {
    GlassIconButton(icon = AmarantoIcons.Edit, description = "Editar", onClick = {}, accented = true)
}
