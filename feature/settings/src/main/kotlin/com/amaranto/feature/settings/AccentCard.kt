package com.amaranto.feature.settings

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.onColorFor
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.ui.glassAccent
import com.amaranto.data.preferences.AccentChoice

/**
 * Las siete muestras de color. En pantallas angostas pasan a dos filas para que cada
 * una conserve una zona táctil de 48 dp. [selected] nulo: ninguna marcada.
 */
@Composable
internal fun AccentCard(
    selected: AccentChoice?,
    onSelect: (AccentChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = GlassTokens.Space.Xs, vertical = GlassTokens.Space.M),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val all = AccentChoice.entries
            val fitsInOneRow = maxWidth >= GlassTokens.Size.Touch * all.size
            val perRow = if (fitsInOneRow) all.size else (all.size + 1) / 2
            Column(Modifier.selectableGroup()) {
                all.chunked(perRow).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        row.forEach { accent ->
                            Swatch(accent, accent == selected) { onSelect(accent) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(accent: AccentChoice, selected: Boolean, onClick: () -> Unit) {
    val color = accent.glassAccent.color
    val ring = if (selected) {
        Modifier.border(GlassTokens.Stroke.SwatchRing, GlassTokens.Colors.GlassWhite, CircleShape)
    } else {
        Modifier
    }
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressClickable(onClick = onClick, role = Role.RadioButton, interactionSource = source, showRipple = false)
            .semantics {
                contentDescription = accent.glassAccent.label
                this.selected = selected
            }
            .size(GlassTokens.Size.Touch),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(GlassTokens.Size.Swatch)
                .background(color, CircleShape)
                .then(ring)
                .shapedRipple(source, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = AmarantoIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(GlassTokens.Size.IconSmall),
                    tint = onColorFor(color),
                )
            }
        }
    }
}
