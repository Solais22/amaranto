package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Botón de texto en forma de píldora; el principal se rellena con el acento. */
@Composable
fun GlassButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val palette = LocalGlassPalette.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick, interactionSource = source, showRipple = false)
            .semantics { role = Role.Button }
            .glass(
                shape = CircleShape,
                elevation = GlassElevation.Flat,
                tint = if (primary) palette.accent else null,
            )
            .shapedRipple(source, CircleShape)
            .heightIn(min = GlassTokens.Size.SearchHeight)
            .padding(horizontal = GlassTokens.Space.M),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (primary) palette.onAccent else palette.content,
            textAlign = TextAlign.Center,
        )
    }
}

@LightDarkPreviews
@Composable
private fun GlassButtonPreview() = GlassPreview {
    GlassButton(label = "Instalar", onClick = {}, primary = true)
}
