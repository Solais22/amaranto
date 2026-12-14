package com.amaranto.core.layout

import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.VerticalPosition

/** Formato de un tramo ya resuelto: ningún valor queda por heredar. Tamaños en unidades. */
data class TextStyle(
    val fontFamily: String,
    val size: Float,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val verticalPosition: VerticalPosition = VerticalPosition.BASELINE,
    /** ARGB; null es el color automático del documento. */
    val color: Int? = null,
    val highlight: Int? = null,
    /** Espacio extra entre letras, en unidades de maquetación; 0 es el normal. */
    val letterSpacing: Float = 0f,
)

data class StyledRun(val text: String, val style: TextStyle)

/** Un tabulador personalizado ya en unidades de maquetación. */
data class LayoutTab(val position: Float, val align: TabAlign, val leader: TabLeader)

/**
 * Todo lo que influye en la forma de un párrafo. Es la clave de la caché: dos peticiones
 * iguales producen la misma maquetación.
 */
data class ParagraphRequest(
    val runs: List<StyledRun>,
    /** Formato que da la altura a un párrafo sin texto. */
    val emptyStyle: TextStyle,
    /** Ancho disponible, incluidas las sangrías de línea de abajo. */
    val width: Float,
    val alignment: Alignment = Alignment.START,
    val firstLineIndent: Float = 0f,
    val otherLinesIndent: Float = 0f,
    /** Múltiplo del interlineado sencillo. */
    val lineSpacing: Float = 1f,
    /** Distancia entre tabuladores. */
    val tabInterval: Float = DefaultTabInterval,
    /** Tabuladores personalizados, ordenados, medidos desde el borde izquierdo del párrafo. */
    val tabStops: List<LayoutTab> = emptyList(),
    /**
     * Las primeras [wrapLines] líneas dejan [wrapStart] libre al inicio y [wrapEnd] al final: es el
     * hueco de una imagen con el texto alrededor. Las demás líneas usan todo el ancho.
     */
    val wrapLines: Int = 0,
    val wrapStart: Float = 0f,
    val wrapEnd: Float = 0f,
    /** Si el párrafo puede partir palabras con guion al final de la línea. */
    val hyphenate: Boolean = false,
    /** Si la primera letra se dibuja grande ocupando este número de líneas; 0 es sin letra capital. */
    val dropCapLines: Int = 0,
) {
    val text: String get() = runs.joinToString("") { it.text }

    companion object {
        /** Media pulgada, el tabulador de Word. */
        val DefaultTabInterval = LayoutUnits.fromTwips(720)
    }
}

/**
 * Una línea ya medida. [start] y [end] son offsets en puntos de código; [end] es el inicio de
 * la línea siguiente. Las alturas son relativas al borde superior del párrafo.
 */
data class LineMetrics(val start: Int, val end: Int, val top: Float, val bottom: Float, val baseline: Float)

/** Resultado de medir un párrafo. La implementación de Android también sabe dibujarlo. */
interface MeasuredParagraph {
    /** Al menos una línea, aunque el párrafo esté vacío. */
    val lines: List<LineMetrics>

    /** Alto total, con el interlineado de la última línea incluido. */
    val height: Float

    /**
     * Posición horizontal del cursor antes del carácter [offset] de la línea [line], desde el
     * borde izquierdo del párrafo. Con `offset == lines[line].end` devuelve el final de la línea.
     */
    fun caretX(line: Int, offset: Int): Float
}

fun interface ParagraphMeasurer {
    fun measure(request: ParagraphRequest): MeasuredParagraph
}
