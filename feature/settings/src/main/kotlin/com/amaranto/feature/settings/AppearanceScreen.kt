package com.amaranto.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.components.GlassDivider
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.ToggleRow
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.data.preferences.AppearancePreferences
import com.amaranto.data.preferences.StyleChoice
import com.amaranto.data.preferences.ThemeChoice

private val ThemeLabels = listOf(
    ThemeChoice.Dark to "Oscuro",
    ThemeChoice.Light to "Claro",
    ThemeChoice.System to "Automático",
)

/**
 * Apariencia: todo se guarda en DataStore y se refleja en vivo en toda la app. La barra
 * inferior permanece visible en esta pantalla y sirve de vista previa.
 */
@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    viewModel: AppearanceViewModel = hiltViewModel(),
) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()

    GlassScaffold(
        title = "Apariencia",
        navigationIcon = { BackButton(onBack) },
    ) {
        val current = appearance ?: return@GlassScaffold
        styleItems(current, viewModel)
        sliderItems(current, viewModel)
        item(key = "interruptores") { ToggleCard(current, viewModel) }
    }
}

private fun LazyListScope.styleItems(current: AppearancePreferences, viewModel: AppearanceViewModel) {
    item(key = "rotulo-estilo") { SectionLabel("Estilo de la aplicación") }
    item(key = "estilo") {
        StyleCard(
            selected = current.style,
            onSelect = { style -> viewModel.save { it.copy(style = style) } },
        )
    }
    item(key = "rotulo-tema") { SectionLabel("Tema") }
    item(key = "tema") {
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
            ThemeLabels.forEach { (theme, label) ->
                GlassChip(
                    label = label,
                    selected = current.theme == theme,
                    onClick = { viewModel.save { it.copy(theme = theme) } },
                )
            }
        }
    }
    item(key = "rotulo-acento") { SectionLabel("Color de acento") }
    item(key = "acento") {
        val dynamicActive = current.dynamicColor && dynamicColorAvailable()
        AccentCard(
            // Con color dinámico manda el sistema: ninguna muestra queda marcada.
            selected = current.accent.takeUnless { dynamicActive },
            onSelect = { accent -> viewModel.save { it.copy(accent = accent, dynamicColor = false) } },
        )
    }
}

private fun LazyListScope.sliderItems(current: AppearancePreferences, viewModel: AppearanceViewModel) {
    // La transparencia solo afecta al vidrio: en Material no hace nada y se oculta.
    if (current.style == StyleChoice.Glass) {
        item(key = "rotulo-transparencia") { SectionLabel("Transparencia del vidrio") }
        item(key = "transparencia") {
            TransparencyCard(
                percent = current.transparencyPercent,
                onChange = { value -> viewModel.preview { it.copy(transparencyPercent = value) } },
                onChangeFinished = { viewModel.save() },
            )
        }
    }
    item(key = "rotulo-velocidad") { SectionLabel("Velocidad de animación") }
    item(key = "velocidad") {
        SpeedCard(
            percent = current.animationSpeedPercent,
            onChange = { value -> viewModel.preview { it.copy(animationSpeedPercent = value) } },
            onChangeFinished = { viewModel.save() },
        )
    }
}

private fun dynamicColorAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
private fun ToggleCard(current: AppearancePreferences, viewModel: AppearanceViewModel) {
    val animationsRemoved = LocalGlassSettings.current.animationsRemoved
    val dynamicAvailable = dynamicColorAvailable()
    GlassCard {
        ToggleRow(
            title = "Color dinámico",
            subtitle = if (dynamicAvailable) null else "Disponible desde Android 12",
            checked = current.dynamicColor && dynamicAvailable,
            enabled = dynamicAvailable,
            onCheckedChange = { value -> viewModel.save { it.copy(dynamicColor = value) } },
        )
        GlassDivider()
        ToggleRow(
            title = "AMOLED oscuro",
            subtitle = if (current.theme == ThemeChoice.Light) {
                "Solo aplica al tema oscuro"
            } else {
                "Fondo negro en el tema oscuro"
            },
            checked = current.amoled && current.theme != ThemeChoice.Light,
            enabled = current.theme != ThemeChoice.Light,
            onCheckedChange = { value -> viewModel.save { it.copy(amoled = value) } },
        )
        GlassDivider()
        ToggleRow(
            title = "Icono del color de acento",
            subtitle = "El icono de la app cambia con el color y con el modo claro u oscuro. Con color dinámico usa el más parecido",
            checked = current.iconFollowsAccent,
            onCheckedChange = { value -> viewModel.save { it.copy(iconFollowsAccent = value) } },
        )
        GlassDivider()
        ToggleRow(
            title = "Rebote al desplazar",
            subtitle = if (animationsRemoved) {
                "Desactivado por «Quitar animaciones» del sistema"
            } else {
                null
            },
            checked = current.bounce,
            onCheckedChange = { value -> viewModel.save { it.copy(bounce = value) } },
        )
    }
}
