package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.themeSnapSpec
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.MotionTokens

/**
 * Interruptor con perilla elástica: se alarga al pulsar y se desliza con un resorte.
 * Con [onCheckedChange] nulo es solo visual (la fila que lo contiene recibe el toque;
 * en ese caso puede pasarse [interactionSource] de la fila para que la perilla reaccione).
 */
@Composable
fun GlassToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    description: String? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val palette = LocalGlassPalette.current
    val settings = LocalGlassSettings.current
    val haptics = LocalHapticFeedback.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    val position = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = settings.motionSpring(damping = MotionTokens.BounceDamping),
        label = "perilla",
    )
    val stretch = animateFloatAsState(
        targetValue = if (pressed) MotionTokens.ToggleKnobStretch else 1f,
        animationSpec = settings.motionSpring(),
        label = "estiramiento",
    )
    val track by animateColorAsState(
        targetValue = if (checked) {
            palette.accent
        } else {
            palette.content.copy(alpha = GlassTokens.Alpha.SliderTrack)
        },
        animationSpec = themeSnapSpec(settings.fadeSpec()),
        label = "pista",
    )

    val interaction = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            interactionSource = source,
            indication = null,
            role = Role.Switch,
            onValueChange = { value ->
                haptics.performHapticFeedback(
                    if (value) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                )
                onCheckedChange(value)
            },
        )
    } else {
        Modifier
    }
    val described = if (description != null) {
        Modifier.semantics { contentDescription = description }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(interaction)
            .then(described)
            .size(width = GlassTokens.Size.ToggleWidth, height = GlassTokens.Size.Touch),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(GlassTokens.Size.ToggleWidth, GlassTokens.Size.ToggleHeight)) {
            val knob = GlassTokens.Size.ToggleKnob.toPx()
            val inset = (size.height - knob) / 2f
            val knobWidth = knob * stretch.value
            val travel = size.width - inset * 2f - knobWidth
            drawRoundRect(color = track, cornerRadius = CornerRadius(size.height / 2f))
            drawRoundRect(
                color = GlassTokens.Colors.GlassWhite,
                topLeft = Offset(inset + travel * position.value, inset),
                size = Size(knobWidth, knob),
                cornerRadius = CornerRadius(knob / 2f),
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun GlassTogglePreview() = GlassPreview {
    GlassToggle(checked = true, onCheckedChange = {}, description = "Rebote al desplazar")
}
