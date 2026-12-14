package com.amaranto.feature.editor.text

import android.text.TextPaint
import android.text.style.MetricAffectingSpan

/** Espacio extra entre letras, en múltiplos del tamaño de la letra (em); negativo las junta. */
internal class LetterSpacingSpan(private val em: Float) : MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) {
        paint.letterSpacing = em
    }

    override fun updateDrawState(paint: TextPaint) {
        paint.letterSpacing = em
    }
}
