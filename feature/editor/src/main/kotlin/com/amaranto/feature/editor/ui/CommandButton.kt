package com.amaranto.feature.editor.ui

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.amaranto.core.designsystem.components.ButtonHint
import com.amaranto.core.designsystem.components.hintWhenDisabled
import com.amaranto.core.designsystem.components.rememberHintState
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.engine.input.EditorSession

/**
 * Botón que ejecuta un comando del motor y refleja su estado: relleno con el acento si el
 * formato está puesto, a medias si solo lo tiene parte de la selección.
 *
 * [revision] cambia con cada edición; el botón solo se vuelve a componer si cambia su estado.
 * Los comandos con [toggles] en false (como deshacer) no se anuncian como activables.
 */
@Composable
fun CommandButton(
    session: EditorSession,
    revision: () -> Int,
    command: String,
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    toggles: Boolean = true,
) {
    val state by remember(session, command) {
        derivedStateOf {
            revision()
            session.editor.commandState(command)
        }
    }
    BarButton(
        icon = icon,
        description = description,
        onClick = { session.execute(command) },
        modifier = modifier,
        enabled = state.enabled,
        toggle = if (toggles) state.toggle else null,
    )
}

/**
 * Botón redondo de una barra; la zona táctil mide al menos 48 dp. Al mantenerlo presionado,
 * encendido o apagado, enseña [description].
 */
@Composable
fun BarButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    toggle: ToggleState? = null,
) {
    val palette = LocalGlassPalette.current
    val hint = rememberHintState()
    val fill = when (toggle) {
        ToggleState.ON -> palette.accent
        ToggleState.MIXED -> palette.accent.copy(alpha = GlassTokens.Alpha.SelectedGlow)
        ToggleState.OFF, null -> Color.Transparent
    }
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressClickable(
                onClick = onClick,
                enabled = enabled,
                onLongClickLabel = "Ver el nombre",
                onLongClick = hint::show,
                interactionSource = source,
                showRipple = false,
            )
            .hintWhenDisabled(enabled, hint)
            .semantics {
                contentDescription = description
                if (toggle != null) {
                    toggleableState = when (toggle) {
                        ToggleState.ON -> ToggleableState.On
                        ToggleState.OFF -> ToggleableState.Off
                        ToggleState.MIXED -> ToggleableState.Indeterminate
                    }
                }
            }
            .sizeIn(minWidth = GlassTokens.Size.Touch, minHeight = GlassTokens.Size.Touch),
        contentAlignment = Alignment.Center,
    ) {
        ButtonHint(description, hint)
        Box(
            modifier = Modifier
                .size(GlassTokens.Size.RoundButtonSmall)
                .alpha(if (enabled) 1f else GlassTokens.Alpha.Disabled)
                .background(fill, CircleShape)
                .shapedRipple(source, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(GlassTokens.Size.Icon),
                tint = if (toggle == ToggleState.ON) palette.onAccent else palette.content,
            )
        }
    }
}
