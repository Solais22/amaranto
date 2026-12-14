package com.amaranto.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Esquema de colores propio generado desde un color semilla (el acento). Conserva el matiz del
 * acento: las superficies llevan solo un toque del tinte y el color vivo queda en el contenedor
 * primario. Cada capa de superficie se separa de la siguiente por al menos 4 puntos de luminosidad.
 */
internal object SeedScheme {

    fun of(seed: Color, dark: Boolean): ColorScheme {
        val hue = hueOf(seed)
        fun tone(saturation: Float, lightness: Float) = hsl(hue, saturation, lightness)
        return if (dark) {
            darkColorScheme(
                primary = tone(0.80f, 0.74f),
                onPrimary = tone(0.60f, 0.14f),
                primaryContainer = tone(0.55f, 0.30f),
                onPrimaryContainer = tone(0.80f, 0.90f),
                secondary = tone(0.30f, 0.72f),
                onSecondary = tone(0.30f, 0.14f),
                secondaryContainer = tone(0.25f, 0.28f),
                onSecondaryContainer = tone(0.40f, 0.90f),
                background = tone(0.25f, 0.06f),
                onBackground = tone(0.15f, 0.92f),
                surface = tone(0.25f, 0.06f),
                onSurface = tone(0.15f, 0.92f),
                surfaceVariant = tone(0.15f, 0.26f),
                onSurfaceVariant = tone(0.15f, 0.76f),
                surfaceContainerLowest = tone(0.25f, 0.04f),
                surfaceContainerLow = tone(0.25f, 0.10f),
                surfaceContainer = tone(0.25f, 0.12f),
                surfaceContainerHigh = tone(0.22f, 0.17f),
                surfaceContainerHighest = tone(0.20f, 0.22f),
                outline = tone(0.12f, 0.58f),
                outlineVariant = tone(0.15f, 0.30f),
            )
        } else {
            lightColorScheme(
                primary = tone(0.62f, 0.42f),
                onPrimary = Color.White,
                primaryContainer = tone(0.85f, 0.90f),
                onPrimaryContainer = tone(0.80f, 0.10f),
                secondary = tone(0.25f, 0.40f),
                onSecondary = Color.White,
                secondaryContainer = tone(0.45f, 0.90f),
                onSecondaryContainer = tone(0.50f, 0.12f),
                background = tone(0.60f, 0.98f),
                onBackground = tone(0.25f, 0.10f),
                surface = tone(0.60f, 0.98f),
                onSurface = tone(0.25f, 0.10f),
                surfaceVariant = tone(0.30f, 0.90f),
                onSurfaceVariant = tone(0.15f, 0.30f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = tone(0.50f, 0.96f),
                surfaceContainer = tone(0.50f, 0.94f),
                surfaceContainerHigh = tone(0.45f, 0.92f),
                surfaceContainerHighest = tone(0.40f, 0.90f),
                outline = tone(0.10f, 0.46f),
                outlineVariant = tone(0.20f, 0.80f),
            )
        }
    }

    /** Matiz (0..360) de un color; en grises devuelve 0. */
    private fun hueOf(color: Color): Float {
        val max = maxOf(color.red, color.green, color.blue)
        val min = minOf(color.red, color.green, color.blue)
        val delta = max - min
        if (delta < 1e-4f) return 0f
        val hue = when (max) {
            color.red -> ((color.green - color.blue) / delta) % 6f
            color.green -> (color.blue - color.red) / delta + 2f
            else -> (color.red - color.green) / delta + 4f
        }
        return (hue * 60f + 360f) % 360f
    }

    /** HSL a color: matiz 0..360, saturación y luminosidad 0..1. */
    private fun hsl(hue: Float, saturation: Float, lightness: Float): Color {
        val chroma = (1f - abs(2f * lightness - 1f)) * saturation
        val x = chroma * (1f - abs((hue / 60f) % 2f - 1f))
        val m = lightness - chroma / 2f
        val (r, g, b) = when ((hue / 60f).toInt().coerceIn(0, 5)) {
            0 -> Triple(chroma, x, 0f)
            1 -> Triple(x, chroma, 0f)
            2 -> Triple(0f, chroma, x)
            3 -> Triple(0f, x, chroma)
            4 -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }
}
