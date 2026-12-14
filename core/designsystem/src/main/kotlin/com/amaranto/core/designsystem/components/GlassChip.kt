package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.themeSnapSpec
import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.glass.softShadow
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens

/**
 * Píldora seleccionable. Regla única de selección: la activa se rellena con el acento
 * y tiene un brillo suave; las demás son vidrio muy tenue.
 */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val settings = LocalGlassSettings.current
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(
        targetValue = if (selected) {
            palette.accent
        } else {
            // En fondo claro el blanco no se ve: se usa un toque del color del texto, igual en todos los chips.
            if (palette.isDark) {
                GlassTokens.Colors.GlassWhite.copy(alpha = GlassTokens.Alpha.FaintChip)
            } else {
                palette.content.copy(alpha = GlassTokens.Alpha.FaintChip)
            }
        },
        animationSpec = themeSnapSpec(settings.fadeSpec()),
        label = "chip",
    )
    val glow = if (selected) {
        Modifier.softShadow(
            shape = CircleShape,
            color = palette.accent.copy(alpha = GlassTokens.Alpha.SelectedGlow),
            offset = GlassTokens.Space.Xxs,
            spread = GlassTokens.Shadow.Glow,
        )
    } else {
        Modifier
    }

    // La zona táctil mide 48 dp aunque la píldora visible sea más baja.
    Box(
        modifier = modifier
            .pressClickable(onClick = onClick, role = Role.Tab, interactionSource = source, showRipple = false)
            .semantics { this.selected = selected }
            .heightIn(min = GlassTokens.Size.Touch),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .then(glow)
                .glass(CircleShape, GlassElevation.Flat, tint = fill)
                .shapedRipple(source, CircleShape)
                .heightIn(min = GlassTokens.Size.ChipHeight)
                .padding(horizontal = GlassTokens.Space.M),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.onAccent else palette.content,
                maxLines = 1,
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun GlassChipPreview() = GlassPreview {
    Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
        GlassChip(label = "Todos", selected = true, onClick = {})
        GlassChip(label = "Favoritos", selected = false, onClick = {})
    }
}
