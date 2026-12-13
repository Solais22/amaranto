package com.amaranto.core.designsystem.motion

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.indication
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.amaranto.core.designsystem.theme.GlassStyle
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.MotionTokens

/**
 * Pulsación con escala 0,96, respuesta háptica y semántica. Debe ir antes de los
 * modificadores de fondo para que toda la superficie se encoja.
 */
@Suppress("ComposableModifierFactory")
@Composable
fun Modifier.pressClickable(
    onClick: () -> Unit,
    role: Role = Role.Button,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    /** En falso no se dibuja la onda: la dibuja [shapedRipple] sobre la forma visible del componente. */
    showRipple: Boolean = true,
): Modifier {
    val settings = LocalGlassSettings.current
    val haptics = LocalHapticFeedback.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) MotionTokens.PressScale else 1f,
        animationSpec = settings.motionSpring(stiffness = MotionTokens.StiffnessMedium),
        label = "presion",
    )
    return this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .combinedClickable(
            interactionSource = source,
            indication = if (showRipple && settings.style == GlassStyle.Material) ripple() else null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            },
        )
}

/**
 * Onda de pulsación del estilo Material recortada a la [shape] visible del componente, para que un
 * botón ovalado no se ilumine como un rectángulo. Va justo después del fondo (`glass`) y comparte la
 * [source] con el `pressClickable` que tiene `showRipple = false`.
 */
@Suppress("ComposableModifierFactory")
@Composable
fun Modifier.shapedRipple(source: InteractionSource, shape: Shape): Modifier =
    if (LocalGlassSettings.current.style == GlassStyle.Material) {
        this.clip(shape).indication(source, ripple())
    } else {
        this
    }

/**
 * Como [pressClickable], pero en el estilo Material la onda se recorta a [shape] (la forma visible del
 * componente) en lugar de iluminar un rectángulo. En el estilo Glass solo escala y vibra.
 */
@Suppress("ComposableModifierFactory")
@Composable
fun Modifier.shapedPressClickable(
    shape: Shape,
    onClick: () -> Unit,
    onClickLabel: String? = null,
    role: Role = Role.Button,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return this
        .pressClickable(onClick = onClick, role = role, onClickLabel = onClickLabel, interactionSource = source, showRipple = false)
        .shapedRipple(source, shape)
}
