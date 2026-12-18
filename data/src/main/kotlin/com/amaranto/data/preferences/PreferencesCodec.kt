package com.amaranto.data.preferences

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/**
 * Traduce entre DataStore y los objetos de preferencias. Los valores desconocidos o
 * fuera de rango vuelven al valor por omisión.
 */
internal object PreferencesCodec {

    private val Style = stringPreferencesKey("apariencia.estilo")
    private val Theme = stringPreferencesKey("apariencia.tema")
    private val Accent = stringPreferencesKey("apariencia.acento")
    private val DynamicColor = booleanPreferencesKey("apariencia.color_dinamico")
    private val Transparency = intPreferencesKey("apariencia.transparencia")
    private val Speed = intPreferencesKey("apariencia.velocidad")
    private val Amoled = booleanPreferencesKey("apariencia.amoled")
    private val Bounce = booleanPreferencesKey("apariencia.rebote")
    private val IconAccent = booleanPreferencesKey("apariencia.icono_acento")

    private val SuggestedPinned = stringPreferencesKey("inicio.sugerido_fijado")
    private val SuggestedHidden = stringPreferencesKey("inicio.sugerido_oculto")

    private val Autocorrect = booleanPreferencesKey("edicion.autocorreccion")
    private val SmartTyping = booleanPreferencesKey("edicion.escrituraInteligente")
    private val SpellCheck = booleanPreferencesKey("edicion.corrector")
    private val Language = stringPreferencesKey("edicion.idioma")
    private val ZoomIndicator = booleanPreferencesKey("edicion.indicador_zoom")
    private val NavigationRight = booleanPreferencesKey("edicion.navegacion_derecha")
    private val ManualSave = booleanPreferencesKey("edicion.guardado_manual")

    private val Name = stringPreferencesKey("perfil.nombre")
    private val SupportDismissed = booleanPreferencesKey("perfil.apoyo_cerrado")

    fun readAppearance(preferences: Preferences): AppearancePreferences {
        val defaults = AppearancePreferences()
        return AppearancePreferences(
            style = preferences[Style].toEnum(defaults.style),
            theme = preferences[Theme].toEnum(defaults.theme),
            accent = preferences[Accent].toEnum(defaults.accent),
            dynamicColor = preferences[DynamicColor] ?: defaults.dynamicColor,
            transparencyPercent = (preferences[Transparency] ?: defaults.transparencyPercent)
                .coerceIn(0, 100),
            animationSpeedPercent = (preferences[Speed] ?: defaults.animationSpeedPercent)
                .coerceIn(50, 150),
            amoled = preferences[Amoled] ?: defaults.amoled,
            bounce = preferences[Bounce] ?: defaults.bounce,
            iconFollowsAccent = preferences[IconAccent] ?: defaults.iconFollowsAccent,
        )
    }

    fun writeAppearance(target: MutablePreferences, value: AppearancePreferences) {
        target[Style] = value.style.name
        target[Theme] = value.theme.name
        target[Accent] = value.accent.name
        target[DynamicColor] = value.dynamicColor
        target[Transparency] = value.transparencyPercent
        target[Speed] = value.animationSpeedPercent
        target[Amoled] = value.amoled
        target[Bounce] = value.bounce
        target[IconAccent] = value.iconFollowsAccent
    }

    fun readEditing(preferences: Preferences): EditingPreferences {
        val defaults = EditingPreferences()
        return EditingPreferences(
            autocorrect = preferences[Autocorrect] ?: defaults.autocorrect,
            smartTyping = preferences[SmartTyping] ?: defaults.smartTyping,
            offlineSpellCheck = preferences[SpellCheck] ?: defaults.offlineSpellCheck,
            language = preferences[Language].toEnum(defaults.language),
            zoomIndicator = preferences[ZoomIndicator] ?: defaults.zoomIndicator,
            navigationRight = preferences[NavigationRight] ?: defaults.navigationRight,
            manualSave = preferences[ManualSave] ?: defaults.manualSave,
        )
    }

    fun writeEditing(target: MutablePreferences, value: EditingPreferences) {
        target[Autocorrect] = value.autocorrect
        target[SmartTyping] = value.smartTyping
        target[SpellCheck] = value.offlineSpellCheck
        target[Language] = value.language.name
        target[ZoomIndicator] = value.zoomIndicator
        target[NavigationRight] = value.navigationRight
        target[ManualSave] = value.manualSave
    }

    fun readProfile(preferences: Preferences): ProfilePreferences {
        val defaults = ProfilePreferences()
        return ProfilePreferences(
            name = preferences[Name]?.takeIf { it.isNotBlank() && it != OldPlaceholderName }
                ?: defaults.name,
            supportBarDismissed = preferences[SupportDismissed] ?: defaults.supportBarDismissed,
            suggestedPinned = preferences[SuggestedPinned] ?: defaults.suggestedPinned,
            suggestedHidden = preferences[SuggestedHidden] ?: defaults.suggestedHidden,
        )
    }

    fun writeProfile(target: MutablePreferences, value: ProfilePreferences) {
        target[Name] = value.name.trim()
        target[SupportDismissed] = value.supportBarDismissed
        target[SuggestedPinned] = value.suggestedPinned
        target[SuggestedHidden] = value.suggestedHidden
    }

    /** Relleno que las primeras versiones llegaban a guardar como si fuera un nombre. */
    private const val OldPlaceholderName = "Nombre"

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
        enumValues<T>().firstOrNull { it.name == this } ?: default
}
