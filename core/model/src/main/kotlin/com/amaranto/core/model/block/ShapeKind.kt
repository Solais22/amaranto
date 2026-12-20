package com.amaranto.core.model.block

/** Los grupos en que se reparte la galería de formas. */
enum class ShapeCategory(val label: String) {
    LINES("Líneas"),
    RECTANGLES("Rectángulos"),
    BASIC("Formas básicas"),
    BLOCK_ARROWS("Flechas de bloque"),
    FLOWCHART("Diagrama de flujo"),
    STARS("Cintas y estrellas"),
    CALLOUTS("Llamadas"),
}

/**
 * Cómo nace una forma: su tamaño en centímetros y si es una línea (sin relleno).
 * Un círculo o una estrella nacen cuadrados; una llave, alta; una línea, baja y larga.
 */
enum class ShapeForm(val widthCm: Double, val heightCm: Double, val isLine: Boolean = false) {
    BOX(5.0, 3.5),
    SQUARE(4.0, 4.0),
    TALL(2.5, 5.0),
    STRIP(6.0, 1.0, true),
    LINE_BOX(5.0, 2.5, true),
    LINE_TALL(1.5, 4.0, true),
}

/**
 * Las formas que se pueden insertar. El nombre es lo que se guarda en [ShapeSpec.kind]; nunca se
 * renombra una forma ya publicada, porque los documentos guardados la buscan por su nombre.
 */
enum class ShapeKind(val label: String, val category: ShapeCategory, val form: ShapeForm = ShapeForm.BOX) {
    // Líneas
    LINE("Línea", ShapeCategory.LINES, ShapeForm.STRIP),
    ARROW("Flecha", ShapeCategory.LINES, ShapeForm.STRIP),
    DOUBLE_ARROW("Flecha doble", ShapeCategory.LINES, ShapeForm.STRIP),
    ELBOW("Conector en codo", ShapeCategory.LINES, ShapeForm.LINE_BOX),
    ELBOW_ARROW("Conector en codo con flecha", ShapeCategory.LINES, ShapeForm.LINE_BOX),
    CURVE("Curva", ShapeCategory.LINES, ShapeForm.LINE_BOX),
    CURVE_ARROW("Curva con flecha", ShapeCategory.LINES, ShapeForm.LINE_BOX),

    // Rectángulos
    RECTANGLE("Rectángulo", ShapeCategory.RECTANGLES),
    SQUARE("Cuadrado", ShapeCategory.RECTANGLES, ShapeForm.SQUARE),
    ROUNDED("Rectángulo redondeado", ShapeCategory.RECTANGLES),
    SNIP_ONE("Una esquina cortada", ShapeCategory.RECTANGLES),
    SNIP_TOP("Dos esquinas cortadas arriba", ShapeCategory.RECTANGLES),
    SNIP_DIAGONAL("Esquinas cortadas en diagonal", ShapeCategory.RECTANGLES),
    ROUND_ONE("Una esquina redonda", ShapeCategory.RECTANGLES),
    ROUND_TOP("Dos esquinas redondas arriba", ShapeCategory.RECTANGLES),
    ROUND_DIAGONAL("Esquinas redondas en diagonal", ShapeCategory.RECTANGLES),

    // Formas básicas
    OVAL("Óvalo", ShapeCategory.BASIC),
    CIRCLE("Círculo", ShapeCategory.BASIC, ShapeForm.SQUARE),
    TRIANGLE("Triángulo", ShapeCategory.BASIC),
    RIGHT_TRIANGLE("Triángulo rectángulo", ShapeCategory.BASIC),
    PARALLELOGRAM("Paralelogramo", ShapeCategory.BASIC),
    TRAPEZOID("Trapecio", ShapeCategory.BASIC),
    DIAMOND("Rombo", ShapeCategory.BASIC),
    PENTAGON("Pentágono", ShapeCategory.BASIC, ShapeForm.SQUARE),
    HEXAGON("Hexágono", ShapeCategory.BASIC, ShapeForm.SQUARE),
    HEPTAGON("Heptágono", ShapeCategory.BASIC, ShapeForm.SQUARE),
    OCTAGON("Octágono", ShapeCategory.BASIC, ShapeForm.SQUARE),
    DECAGON("Decágono", ShapeCategory.BASIC, ShapeForm.SQUARE),
    DODECAGON("Dodecágono", ShapeCategory.BASIC, ShapeForm.SQUARE),
    PIE("Sector circular", ShapeCategory.BASIC, ShapeForm.SQUARE),
    CHORD("Segmento circular", ShapeCategory.BASIC, ShapeForm.SQUARE),
    TEAR("Lágrima", ShapeCategory.BASIC, ShapeForm.SQUARE),
    FRAME("Marco", ShapeCategory.BASIC),
    HALF_FRAME("Medio marco", ShapeCategory.BASIC, ShapeForm.SQUARE),
    L_SHAPE("Forma de L", ShapeCategory.BASIC, ShapeForm.SQUARE),
    DIAGONAL_STRIPE("Raya diagonal", ShapeCategory.BASIC, ShapeForm.SQUARE),
    CROSS("Cruz", ShapeCategory.BASIC, ShapeForm.SQUARE),
    CAN("Cilindro", ShapeCategory.BASIC, ShapeForm.TALL),
    CUBE("Cubo", ShapeCategory.BASIC, ShapeForm.SQUARE),
    BEVEL("Bisel", ShapeCategory.BASIC),
    DONUT("Anillo", ShapeCategory.BASIC, ShapeForm.SQUARE),
    NO_SYMBOL("Prohibido", ShapeCategory.BASIC, ShapeForm.SQUARE),
    BLOCK_ARC("Arco grueso", ShapeCategory.BASIC),
    FOLDED_CORNER("Esquina doblada", ShapeCategory.BASIC),
    SMILEY("Carita sonriente", ShapeCategory.BASIC, ShapeForm.SQUARE),
    HEART("Corazón", ShapeCategory.BASIC, ShapeForm.SQUARE),
    LIGHTNING("Rayo", ShapeCategory.BASIC, ShapeForm.SQUARE),
    SUN("Sol", ShapeCategory.BASIC, ShapeForm.SQUARE),
    MOON("Luna", ShapeCategory.BASIC, ShapeForm.SQUARE),
    CLOUD("Nube", ShapeCategory.BASIC),
    BRACKET_LEFT("Corchete izquierdo", ShapeCategory.BASIC, ShapeForm.LINE_TALL),
    BRACKET_RIGHT("Corchete derecho", ShapeCategory.BASIC, ShapeForm.LINE_TALL),
    BRACE_LEFT("Llave izquierda", ShapeCategory.BASIC, ShapeForm.LINE_TALL),
    BRACE_RIGHT("Llave derecha", ShapeCategory.BASIC, ShapeForm.LINE_TALL),

    // Flechas de bloque
    BLOCK_RIGHT("Flecha a la derecha", ShapeCategory.BLOCK_ARROWS),
    BLOCK_LEFT("Flecha a la izquierda", ShapeCategory.BLOCK_ARROWS),
    BLOCK_UP("Flecha hacia arriba", ShapeCategory.BLOCK_ARROWS, ShapeForm.TALL),
    BLOCK_DOWN("Flecha hacia abajo", ShapeCategory.BLOCK_ARROWS, ShapeForm.TALL),
    BLOCK_LEFT_RIGHT("Flecha en ambos sentidos", ShapeCategory.BLOCK_ARROWS),
    BLOCK_UP_DOWN("Flecha arriba y abajo", ShapeCategory.BLOCK_ARROWS, ShapeForm.TALL),
    BLOCK_QUAD("Flecha en cuatro sentidos", ShapeCategory.BLOCK_ARROWS, ShapeForm.SQUARE),
    BLOCK_BENT("Flecha doblada", ShapeCategory.BLOCK_ARROWS, ShapeForm.SQUARE),
    BLOCK_U_TURN("Flecha de retorno", ShapeCategory.BLOCK_ARROWS, ShapeForm.SQUARE),
    CHEVRON("Cheurón", ShapeCategory.BLOCK_ARROWS),
    HOME_PLATE("Pentágono de flecha", ShapeCategory.BLOCK_ARROWS),
    NOTCHED_ARROW("Flecha con muesca", ShapeCategory.BLOCK_ARROWS),

    // Diagrama de flujo
    FLOW_PROCESS("Proceso", ShapeCategory.FLOWCHART),
    FLOW_ALT_PROCESS("Proceso alternativo", ShapeCategory.FLOWCHART),
    FLOW_DECISION("Decisión", ShapeCategory.FLOWCHART),
    FLOW_DATA("Datos", ShapeCategory.FLOWCHART),
    FLOW_TERMINATOR("Terminador", ShapeCategory.FLOWCHART),
    FLOW_PREPARATION("Preparación", ShapeCategory.FLOWCHART),
    FLOW_PREDEFINED("Proceso predefinido", ShapeCategory.FLOWCHART),
    FLOW_DOCUMENT("Documento", ShapeCategory.FLOWCHART),
    FLOW_MANUAL_INPUT("Entrada manual", ShapeCategory.FLOWCHART),
    FLOW_CONNECTOR("Conector", ShapeCategory.FLOWCHART, ShapeForm.SQUARE),
    FLOW_OFFPAGE("Conector de otra página", ShapeCategory.FLOWCHART),
    FLOW_DELAY("Retraso", ShapeCategory.FLOWCHART),
    FLOW_MERGE("Combinar", ShapeCategory.FLOWCHART),
    FLOW_EXTRACT("Extraer", ShapeCategory.FLOWCHART),
    FLOW_SUMMING("Unión de suma", ShapeCategory.FLOWCHART, ShapeForm.SQUARE),
    FLOW_OR("O", ShapeCategory.FLOWCHART, ShapeForm.SQUARE),
    FLOW_DATABASE("Base de datos", ShapeCategory.FLOWCHART, ShapeForm.TALL),

    // Cintas y estrellas
    STAR("Estrella de 5 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_4("Estrella de 4 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_6("Estrella de 6 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_7("Estrella de 7 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_8("Estrella de 8 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_10("Estrella de 10 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_12("Estrella de 12 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_16("Estrella de 16 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_24("Estrella de 24 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    STAR_32("Estrella de 32 puntas", ShapeCategory.STARS, ShapeForm.SQUARE),
    EXPLOSION("Explosión", ShapeCategory.STARS, ShapeForm.SQUARE),
    WAVE("Onda", ShapeCategory.STARS),
    DOUBLE_WAVE("Onda doble", ShapeCategory.STARS),
    RIBBON("Cinta con muescas", ShapeCategory.STARS),

    // Llamadas
    CALLOUT_RECT("Llamada rectangular", ShapeCategory.CALLOUTS),
    CALLOUT_ROUNDED("Llamada redondeada", ShapeCategory.CALLOUTS),
    CALLOUT_OVAL("Llamada ovalada", ShapeCategory.CALLOUTS),
    CALLOUT_CLOUD("Llamada de nube", ShapeCategory.CALLOUTS),
    ;

    val isLine: Boolean get() = form.isLine

    /** Nace con los mismos lados: un círculo, una estrella, un cuadrado. */
    val isSquare: Boolean get() = form == ShapeForm.SQUARE

    companion object {
        /** La forma de nombre [name], o el rectángulo si el documento trae una que esta versión no conoce. */
        fun named(name: String): ShapeKind = entries.firstOrNull { it.name == name } ?: RECTANGLE

        fun inCategory(category: ShapeCategory): List<ShapeKind> = entries.filter { it.category == category }
    }
}
