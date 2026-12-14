package com.amaranto.core.docx

/** Contenido de Word que Amaranto todavía no sabe conservar. [counted] indica si se cuentan casos. */
internal enum class Loss(val text: String, val counted: Boolean = true) {
    FOOTNOTES("Notas al final y notas al pie fuera del texto principal: no se importan"),
    SHAPES("Formas, gráficos y objetos incrustados: no se importan"),
    TEXT_BOXES("Cuadros de texto dentro de tablas, encabezados o pies: su texto queda como párrafos normales"),
    LINKS("Algunos enlaces: se conserva el texto, no el destino (solo se guardan los de páginas web y correos)"),
    EQUATIONS("Ecuaciones: se escriben en una línea de texto (por ejemplo a/b o x²), sin el dibujo de Word"),
    NESTED_TABLES("Tablas dentro de tablas: cada fila queda como una línea, con las celdas separadas por «|»"),
    FIELDS("Campos automáticos, como el índice: queda su texto actual"),
    HEADER_CONTENT("Imágenes y tablas dentro de encabezados y pies", counted = false),
    COLUMNS("Columnas de distinto ancho o más de tres: se muestran iguales o en una sola", counted = false),
    IMAGE_POSITION("Posición exacta de las imágenes flotantes", counted = false),
    FORMATTING(
        "Formato avanzado (versalitas, texto oculto, tabulaciones, bordes de párrafo, interlineado exacto)",
        counted = false,
    ),
}

internal class LossReport {
    private val counts = java.util.EnumMap<Loss, Int>(Loss::class.java)

    fun add(loss: Loss) {
        counts[loss] = (counts[loss] ?: 0) + 1
    }

    /** Frases para la persona, en un orden fijo. */
    fun messages(): List<String> =
        counts.map { (loss, count) -> if (loss.counted) "${loss.text} ($count)" else loss.text }
}
