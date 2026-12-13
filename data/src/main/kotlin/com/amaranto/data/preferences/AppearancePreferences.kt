package com.amaranto.data.preferences

enum class StyleChoice { Material, Glass }

enum class ThemeChoice { System, Light, Dark }

/** En el mismo orden que las muestras de la pantalla Apariencia. */
enum class AccentChoice { Red, Orange, Green, Sky, Violet, Purple, Pink }

data class AppearancePreferences(
    val style: StyleChoice = StyleChoice.Glass,
    val theme: ThemeChoice = ThemeChoice.Light,
    val accent: AccentChoice = AccentChoice.Violet,
    val dynamicColor: Boolean = false,
    val transparencyPercent: Int = 62,
    val animationSpeedPercent: Int = 100,
    val amoled: Boolean = false,
    val bounce: Boolean = true,
    /** El icono de la app toma el color de acento elegido (o el dinámico del sistema). */
    val iconFollowsAccent: Boolean = true,
)
