package com.amaranto.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.amaranto.core.designsystem.motion.MotionMath

enum class GlassStyle { Material, Glass }

enum class GlassThemeMode { System, Light, Dark }

/** Preferencias de apariencia que leen todos los componentes. */
@Immutable
data class GlassSettings(
    val style: GlassStyle = GlassStyle.Glass,
    val themeMode: GlassThemeMode = GlassThemeMode.Light,
    val accent: GlassAccent = GlassAccent.Violet,
    val dynamicColor: Boolean = false,
    val transparencyPercent: Int = 62,
    val animationSpeedPercent: Int = 100,
    val amoled: Boolean = false,
    val bounceEnabled: Boolean = true,
    /** El sistema tiene activado "Quitar animaciones". Lo rellena el tema. */
    val animationsRemoved: Boolean = false,
) {
    val speed: Float get() = MotionMath.speedFactor(animationSpeedPercent)
    val bounceActive: Boolean get() = bounceEnabled && !animationsRemoved
}

val LocalGlassSettings = staticCompositionLocalOf { GlassSettings() }
