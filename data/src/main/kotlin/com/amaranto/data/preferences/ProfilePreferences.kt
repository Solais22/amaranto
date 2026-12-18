package com.amaranto.data.preferences

data class ProfilePreferences(
    /** Vacío mientras no se escriba uno: la app saluda entonces sin nombre. */
    val name: String = "",
    val supportBarDismissed: Boolean = false,
    /** Documento que el usuario fijó como Sugerido en Inicio; vacío si no hay. */
    val suggestedPinned: String = "",
    /** Documento cuyo Sugerido se quitó de Inicio; vacío si no hay. */
    val suggestedHidden: String = "",
)
