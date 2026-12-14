package com.amaranto.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.amaranto.core.designsystem.motion.BounceOverscrollFactory
import com.amaranto.core.designsystem.motion.BounceSignal
import com.amaranto.core.designsystem.motion.LocalBounceSignal

/**
 * Tema de la app. Todo cambio en [settings] se refleja en vivo porque los componentes
 * leen de [LocalGlassSettings] y [LocalGlassPalette].
 */
@Composable
fun AmarantoTheme(
    settings: GlassSettings = GlassSettings(),
    content: @Composable () -> Unit,
) {
    val dark = isDarkTheme(settings.themeMode)
    val context = LocalContext.current
    val dynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val baseScheme = when {
        dynamic && dark -> dynamicDarkColorScheme(context)
        dynamic -> dynamicLightColorScheme(context)
        // Sin color dinámico, el esquema sale del acento elegido: así cada color cambia de verdad
        // las superficies y no solo los botones.
        else -> SeedScheme.of(settings.accent.color, dark)
    }
    // Con el color dinámico, el acento sale siempre del esquema claro: así es el mismo color en
    // el modo claro y en el oscuro (el esquema oscuro del sistema daría otro tono).
    val accent = if (dynamic) dynamicLightColorScheme(context).primary else settings.accent.color

    val material = settings.style == GlassStyle.Material
    // Material conserva sus colores. En Glass, cada acento trae su fondo; con el color dinámico se
    // genera uno a partir del color del sistema.
    val backdrop = when {
        material -> null
        dynamic -> remember(accent) { AccentBackdrop.from(accent) }
        else -> settings.accent.backdrop
    }

    val removed = !LocalInspectionMode.current && rememberSystemAnimationsRemoved()
    val effective = settings.copy(animationsRemoved = removed)

    val palette = remember(dark, settings.amoled, accent, backdrop, material, baseScheme) {
        val glass = glassPalette(isDark = dark, amoled = settings.amoled, accent = accent, backdrop = backdrop)
        if (material) materialPalette(glass, baseScheme, dark && settings.amoled) else glass
    }
    val scheme = baseScheme.copy(
        primary = accent,
        onPrimary = palette.onAccent,
        background = palette.backgroundBottom,
        onBackground = palette.content,
        surface = palette.sheet,
        onSurface = palette.content,
        onSurfaceVariant = palette.contentSecondary,
    )

    val signal = remember { BounceSignal() }
    val platformOverscroll = LocalOverscrollFactory.current
    val bounceOverscroll = remember(effective.speed) { BounceOverscrollFactory(effective.speed, signal) }

    MaterialTheme(colorScheme = scheme, typography = GlassTypography) {
        CompositionLocalProvider(
            LocalGlassSettings provides effective,
            LocalGlassPalette provides palette,
            LocalBounceSignal provides signal,
            LocalContentColor provides palette.content,
            // Con el rebote apagado se usa el efecto estándar de la plataforma.
            LocalOverscrollFactory provides
                if (effective.bounceActive) bounceOverscroll else platformOverscroll,
            content = content,
        )
    }
}

@Composable
fun isDarkTheme(mode: GlassThemeMode): Boolean = when (mode) {
    GlassThemeMode.System -> isSystemInDarkTheme()
    GlassThemeMode.Light -> false
    GlassThemeMode.Dark -> true
}

/** Estilo Material: superficies opacas con los colores del esquema, sin manchas. */
private fun materialPalette(base: GlassPalette, scheme: ColorScheme, amoled: Boolean): GlassPalette {
    val background = if (amoled) base.backgroundBottom else scheme.surface
    return base.copy(
        backgroundTop = background,
        backgroundMiddle = background,
        backgroundBottom = background,
        blobAlpha = 0f,
        content = scheme.onSurface,
        contentSecondary = scheme.onSurfaceVariant,
        contentTertiary = scheme.outline,
        sheet = if (amoled) base.sheet else scheme.surfaceContainerHighest,
        solidSurface = if (amoled) base.sheet else scheme.surfaceContainer,
        border = Color.Transparent,
        highlight = Color.Transparent,
        divider = scheme.outlineVariant,
        // La tarjeta «Sugerido» sigue el acento también en Material (oscurecido para que el texto blanco se lea).
        featuredStart = lerp(scheme.primary, Color.Black, 0.45f),
        featuredEnd = lerp(scheme.primary, Color.Black, 0.20f),
    )
}
