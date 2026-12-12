package com.amaranto.feature.settings

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.components.GlassBadge
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassDivider
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.data.preferences.StyleChoice

/** Selector Glass | Material: la opción activa es una píldora de acento con marca. */
@Composable
internal fun StyleCard(
    selected: StyleChoice,
    onSelect: (StyleChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        contentPadding = PaddingValues(GlassTokens.Space.S),
    ) {
        StyleOption("Glass", badge = "Predeterminado", selected = selected == StyleChoice.Glass) {
            onSelect(StyleChoice.Glass)
        }
        GlassDivider(Modifier.padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.Xs))
        StyleOption("Material", badge = null, selected = selected == StyleChoice.Material) {
            onSelect(StyleChoice.Material)
        }
    }
}

@Composable
private fun StyleOption(label: String, badge: String?, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    val color = if (selected) palette.onAccent else palette.content
    val fill = if (selected) {
        Modifier.glass(CircleShape, GlassElevation.Flat, tint = palette.accent)
    } else {
        Modifier
    }
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick, role = Role.RadioButton, interactionSource = source, showRipple = false)
            .semantics { this.selected = selected }
            .then(fill)
            .shapedRipple(source, CircleShape)
            .heightIn(min = GlassTokens.Size.SearchHeight)
            .padding(horizontal = GlassTokens.Space.M),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = color)
        if (badge != null) GlassBadge(badge, color = color)
        Spacer(Modifier.weight(1f))
        if (selected) {
            Box(
                modifier = Modifier
                    .size(GlassTokens.Size.RoundButtonSmall)
                    .background(palette.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AmarantoIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(GlassTokens.Size.IconSmall),
                    tint = palette.onAccent,
                )
            }
        }
    }
}
