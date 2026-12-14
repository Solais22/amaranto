package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.onColorFor
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Avatar circular con la inicial del nombre. */
@Composable
fun GlassAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = GlassTokens.Size.Avatar,
    onClick: (() -> Unit)? = null,
    description: String = if (name.isBlank()) "Perfil" else "Perfil de $name",
) {
    // El avatar toma el color de acento de la app, en lugar de un rosa fijo.
    val background = LocalGlassPalette.current.accent
    val source = remember { MutableInteractionSource() }
    val clickable = if (onClick != null) {
        Modifier.pressClickable(onClick = onClick, interactionSource = source, showRipple = false)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(clickable)
            .semantics { contentDescription = description }
            .size(size)
            .background(background, CircleShape)
            .shapedRipple(source, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase().ifEmpty { "A" },
            style = MaterialTheme.typography.titleLarge,
            color = onColorFor(background),
        )
    }
}

@LightDarkPreviews
@Composable
private fun GlassAvatarPreview() = GlassPreview { GlassAvatar(name = "Nombre") }
