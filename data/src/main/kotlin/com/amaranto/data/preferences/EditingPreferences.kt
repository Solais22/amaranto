package com.amaranto.data.preferences

enum class SpellLanguage(val label: String) {
    SpanishMexico("Español (México)"),
    SpanishSpain("Español (España)"),
    English("Inglés"),
}

/**
 * Opciones de escritura. El editor ya usa [autocorrect], [language] y [zoomIndicator]; el corrector
 * sin conexión se guarda para una etapa posterior.
 */
data class EditingPreferences(
    val autocorrect: Boolean = true,
    /** Comillas curvas, raya, puntos suspensivos, © ® y flechas al escribir. */
    val smartTyping: Boolean = true,
    val offlineSpellCheck: Boolean = true,
    val language: SpellLanguage = SpellLanguage.SpanishMexico,
    /** Mostrar el porcentaje al cambiar el zoom de la hoja. */
    val zoomIndicator: Boolean = true,
    /** El panel de navegación del editor va a la derecha en vez de a la izquierda. */
    val navigationRight: Boolean = false,
    /** Los cambios solo se escriben al guardar o al confirmar al salir. */
    val manualSave: Boolean = false,
)
