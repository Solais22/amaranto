package com.amaranto.core.layout

/** Reglas de la letra capital que comparten la maquetación y el dibujo. */
object DropCap {
    /** Altura de una mayúscula respecto al tamaño de la letra. */
    const val CapHeightRatio = 0.7f

    /** Aire entre la letra capital y el texto, como parte de su tamaño. */
    const val GapRatio = 0.1f

    /**
     * Tamaño de la letra capital para que su mayúscula vaya desde lo alto de la primera línea hasta la
     * línea base de la última de las [lines] líneas.
     */
    fun letterSize(bodySize: Float, lineHeight: Float, lines: Int): Float =
        ((lines - 1) * lineHeight + CapHeightRatio * bodySize) / CapHeightRatio

    /** Si el párrafo [text] admite letra capital: su primer carácter debe ser una letra o un número. */
    fun eligible(text: String): Boolean = text.isNotEmpty() && Character.isLetterOrDigit(text.codePointAt(0))
}
