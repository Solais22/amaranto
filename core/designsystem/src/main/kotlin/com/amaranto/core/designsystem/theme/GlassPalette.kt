package com.amaranto.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Colores ya resueltos para el modo (claro, oscuro, AMOLED) y el acento activos. */
@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundMiddle: Color,
    val backgroundBottom: Color,
    val blobPink: Color,
    val blobSky: Color,
    val blobAlpha: Float,
    val content: Color,
    val contentSecondary: Color,
    val contentTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val sheet: Color,
    /** Relleno opaco de las superficies en el estilo Material. */
    val solidSurface: Color,
    val border: Color,
    val highlight: Color,
    val divider: Color,
    /** Degradado de la tarjeta destacada de Inicio. */
    val featuredStart: Color = GlassTokens.Colors.FeaturedStart,
    val featuredEnd: Color = GlassTokens.Colors.FeaturedEnd,
)

/** Texto oscuro sobre acentos claros (naranja, verde, celeste) para conservar el contraste. */
private const val LightAccentLuminance = 0.36f

fun onColorFor(background: Color): Color = if (background.luminance() > LightAccentLuminance) {
    GlassTokens.Colors.OnLight
} else {
    GlassTokens.Colors.OnDark
}

/** Cuánto se oscurece el fondo vivo de un tema en modo oscuro (0 = igual, 1 = negro). */
private const val DarkBackdropShade = 0.62f

/** Cuánto se oscurece el color de abajo del fondo para la hoja de menús y diálogos. */
private const val LightSheetShade = 0.12f
private const val DarkSheetShade = 0.50f

/**
 * [backdrop] nulo = colores originales de la app (estilo Material). Con [backdrop] el fondo es de
 * color intenso en modo claro y una versión más profunda en modo oscuro; el texto es blanco en ambos.
 */
fun glassPalette(
    isDark: Boolean,
    amoled: Boolean,
    accent: Color,
    backdrop: AccentBackdrop? = null,
): GlassPalette {
    val black = isDark && amoled
    val themed = backdrop != null && !black
    val lightContent = isDark || themed
    val content = if (lightContent) GlassTokens.Colors.OnDark else GlassTokens.Colors.OnLight
    val borderAlpha = if (lightContent) GlassTokens.Alpha.Border else GlassTokens.Alpha.LightBorder
    val shade = if (isDark) DarkBackdropShade else 0f
    val tinted: AccentBackdrop? = if (themed) {
        AccentBackdrop(
            top = lerp(backdrop!!.top, Color.Black, shade),
            middle = lerp(backdrop.middle, Color.Black, shade),
            bottom = lerp(backdrop.bottom, Color.Black, shade),
        )
    } else {
        null
    }
    val sheet = when {
        black -> GlassTokens.Colors.SheetAmoled
        themed -> lerp(backdrop!!.bottom, Color.Black, if (isDark) DarkSheetShade else LightSheetShade)
        isDark -> GlassTokens.Colors.SheetDark
        else -> GlassTokens.Colors.SheetLight
    }
    val featuredEndBase = lerp(accent, Color.White, 0.20f)
    return GlassPalette(
        isDark = lightContent,
        backgroundTop = when {
            black -> GlassTokens.Colors.AmoledBackground
            tinted != null -> tinted.top
            isDark -> GlassTokens.Colors.DarkBackgroundTop
            else -> GlassTokens.Colors.LightBackgroundTop
        },
        backgroundMiddle = when {
            black -> GlassTokens.Colors.AmoledBackground
            tinted != null -> tinted.middle
            isDark -> GlassTokens.Colors.DarkBackgroundMiddle
            else -> GlassTokens.Colors.LightBackgroundMiddle
        },
        backgroundBottom = when {
            black -> GlassTokens.Colors.AmoledBackground
            tinted != null -> tinted.bottom
            isDark -> GlassTokens.Colors.DarkBackgroundBottom
            else -> GlassTokens.Colors.LightBackgroundBottom
        },
        blobPink = if (tinted != null) lerp(tinted.top, Color.White, 0.30f) else GlassTokens.Colors.BlobPink,
        blobSky = if (tinted != null) lerp(tinted.bottom, Color.White, 0.20f) else GlassTokens.Colors.BlobSky,
        blobAlpha = when {
            black -> GlassTokens.Alpha.BlobAmoled
            lightContent -> GlassTokens.Alpha.BlobDark
            else -> GlassTokens.Alpha.BlobLight
        },
        content = content,
        contentSecondary = content.copy(alpha = GlassTokens.Alpha.ContentSecondary),
        contentTertiary = content.copy(alpha = GlassTokens.Alpha.ContentTertiary),
        accent = accent,
        onAccent = onColorFor(accent),
        sheet = sheet,
        solidSurface = sheet,
        border = GlassTokens.Colors.GlassWhite.copy(alpha = borderAlpha),
        highlight = GlassTokens.Colors.GlassWhite.copy(alpha = GlassTokens.Alpha.Highlight),
        divider = content.copy(alpha = GlassTokens.Alpha.Divider),
        featuredStart = if (tinted != null) lerp(tinted.top, accent, 0.15f) else GlassTokens.Colors.FeaturedStart,
        featuredEnd = if (tinted != null) lerp(featuredEndBase, Color.Black, shade * 0.65f) else GlassTokens.Colors.FeaturedEnd,
    )
}

val LocalGlassPalette = staticCompositionLocalOf {
    glassPalette(
        isDark = true,
        amoled = false,
        accent = GlassAccent.Violet.color,
        backdrop = GlassAccent.Violet.backdrop,
    )
}
