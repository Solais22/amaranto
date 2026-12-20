package com.amaranto.core.model.style

/**
 * Espaciado entre párrafos de todo el documento: [spaceAfter] en twips y [lineSpacing]
 * con 240 como sencillo. Se aplica al estilo Normal.
 */
enum class SpacingPreset(val label: String, val spaceAfter: Int, val lineSpacing: Int) {
    DEFAULT("Predeterminado", 160, 259),
    NONE("Sin espacio", 0, 240),
    COMPACT("Compacto", 80, 240),
    OPEN("Abierto", 200, 276),
    RELAXED("Relajado", 120, 360),
    DOUBLE("Doble", 160, 480),
}

/** Juego de letras y colores para el texto normal y los títulos. */
enum class StyleSet(
    val label: String,
    val bodyFont: String,
    val headingFont: String,
    val headingColor: Int,
) {
    DEFAULT("Predeterminado", "Carlito", "Carlito", 0xFF2F4F9E.toInt()),
    CLASSIC("Clásico", "Times New Roman", "Times New Roman", 0xFF1A1A1A.toInt()),
    AMARANTH("Amaranto", "Carlito", "Cambria", 0xFF9F2B68.toInt()),
    ELEGANT("Elegante", "Georgia", "Carlito", 0xFF1F6F6B.toInt()),
    TYPEWRITER("Máquina de escribir", "Courier New", "Courier New", 0xFF333333.toInt()),
    MODERN("Moderno", "Arial", "Arial", 0xFF0B6E99.toInt()),
    ACADEMIC("Académico", "Times New Roman", "Cambria", 0xFF222222.toInt()),
    WARM("Cálido", "Georgia", "Georgia", 0xFFB5541C.toInt()),
}

/**
 * Color de acento del documento: lo toman los títulos. El título grande va más oscuro y el subtítulo
 * más suave, para que todo siga siendo legible sobre papel blanco.
 */
enum class ColorTheme(val label: String, val accent: Int) {
    BLUE("Azul", 0xFF2F4F9E.toInt()),
    AMARANTH("Amaranto", 0xFF9F2B68.toInt()),
    OCEAN("Océano", 0xFF0B6E99.toInt()),
    FOREST("Bosque", 0xFF2E7D4F.toInt()),
    SUNSET("Atardecer", 0xFFC2571A.toInt()),
    VIOLET("Violeta", 0xFF6A3FA0.toInt()),
    GOLD("Dorado", 0xFF8A6A00.toInt()),
    GRAPHITE("Grafito", 0xFF424242.toInt());

    /** El color del título grande: el acento al 70 % de claridad. */
    val titleColor: Int get() = mix(accent, BLACK, 0.3f)

    /** El color del subtítulo: el acento mezclado con gris. */
    val subtitleColor: Int get() = mix(accent, GRAY, 0.55f)

    private companion object {
        const val BLACK = 0xFF000000.toInt()
        const val GRAY = 0xFF6E6E6E.toInt()

        /** Mezcla [a] y [b]; [towardB] es cuánto de [b] entra (0 deja [a]). */
        fun mix(a: Int, b: Int, towardB: Float): Int {
            fun channel(shift: Int): Int {
                val from = (a ushr shift) and 0xFF
                val to = (b ushr shift) and 0xFF
                return (from + (to - from) * towardB).toInt().coerceIn(0, 255)
            }
            return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
    }
}

/** Fuentes que se ofrecen. Su nombre se guarda en el documento tal cual. */
object Fonts {
    val offered: List<String> = listOf(
        "Carlito",
        "Calibri",
        "Arial",
        "Times New Roman",
        "Cambria",
        "Georgia",
        "Courier New",
        "Consolas",
    )
}

/** Tamaños de letra habituales, en medios puntos. */
object FontSizes {
    val offered: List<Int> = listOf(8, 9, 10, 11, 12, 14, 16, 18, 20, 22, 24, 26, 28, 36, 48, 72).map { it * 2 }

    /** El siguiente tamaño de la lista desde [current]; fuera de ella avanza de diez en diez puntos. */
    fun step(current: Int, direction: Int): Int = if (direction > 0) {
        offered.firstOrNull { it > current } ?: minOf(current + 20, 3276)
    } else {
        when {
            current - 20 >= offered.last() -> current - 20
            else -> offered.lastOrNull { it < current } ?: maxOf(current - 2, 2)
        }
    }

    /** "11" o "10,5". */
    fun text(halfPoints: Int): String =
        if (halfPoints % 2 == 0) "${halfPoints / 2}" else "${halfPoints / 2},5"
}
