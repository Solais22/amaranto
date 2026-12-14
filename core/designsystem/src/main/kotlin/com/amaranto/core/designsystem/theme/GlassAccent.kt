package com.amaranto.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Los tres tonos vivos del fondo de la app (arriba, medio y abajo): así se ve en modo claro. */
@Immutable
data class AccentBackdrop(val top: Color, val middle: Color, val bottom: Color) {
    companion object {
        /**
         * Fondo para un color cualquiera (el dinámico del sistema): conserva el matiz y lo oscurece
         * lo justo para que el texto blanco se lea bien arriba.
         */
        fun from(color: Color): AccentBackdrop {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color.toArgb(), hsv)
            val saturation = hsv[1].coerceIn(0.40f, 0.80f)
            fun tone(value: Float, shift: Float = 0f) = Color(
                android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + shift + 360f) % 360f, saturation, value)),
            )
            return AccentBackdrop(top = tone(0.60f), middle = tone(0.47f, -6f), bottom = tone(0.30f, -12f))
        }
    }
}

/**
 * Las 7 muestras de color de acento. Cada una trae su tema completo: [backdrop] tiñe el fondo y
 * las superficies. El modo oscuro usa los mismos tonos, más profundos. Coral, Amarillo dorado,
 * Verde esmeralda y Azul cian están oscurecidos lo justo para que el texto blanco se lea bien
 * (contraste de al menos 4.5 : 1 en el tono de arriba).
 */
enum class GlassAccent(val color: Color, val label: String, val backdrop: AccentBackdrop) {
    Red(
        Color(0xFFFF5A5A), "Coral",
        AccentBackdrop(Color(0xFFB65A45), Color(0xFF9B3E3E), Color(0xFF5C202C)),
    ),
    Orange(
        Color(0xFFFFAA3C), "Amarillo dorado",
        AccentBackdrop(Color(0xFF986C1B), Color(0xFF81510E), Color(0xFF4B2B06)),
    ),
    Green(
        Color(0xFF46D27A), "Verde esmeralda",
        AccentBackdrop(Color(0xFF198562), Color(0xFF0F624F), Color(0xFF083B35)),
    ),
    Sky(
        Color(0xFF64D2FF), "Azul cian",
        AccentBackdrop(Color(0xFF157F9A), Color(0xFF105A90), Color(0xFF0A315F)),
    ),
    Violet(
        Color(0xFF7C6CFF), "Violeta azul",
        AccentBackdrop(Color(0xFFA78BE8), Color(0xFF5B62D6), Color(0xFF3B3BA8)),
    ),
    Purple(
        Color(0xFFC064F0), "Orquídea",
        AccentBackdrop(Color(0xFF9E6BFF), Color(0xFFB36AE2), Color(0xFF4F5BD5)),
    ),
    Pink(
        Color(0xFFFF508C), "Rosa frambuesa",
        AccentBackdrop(Color(0xFFD8568C), Color(0xFFAD366E), Color(0xFF631942)),
    ),
}
