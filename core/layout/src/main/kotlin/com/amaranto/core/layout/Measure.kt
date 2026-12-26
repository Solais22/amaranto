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
    val doubleUnderline: Boolean = false,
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
    /** Si el párrafo se escribe de derecha a izquierda. */
    val rightToLeft: Boolean = false,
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
    /**
     * Si no es null, el hueco de cada una de las primeras [wrapLines] líneas sale de este contorno
     * (texto «estrecho» pegado a la figura) en lugar de [wrapStart] y [wrapEnd].
     */
    val wrapContour: WrapContour? = null,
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


/**
 * Hueco que una figura deja al texto, línea a línea. [widths] son muestras del ancho ocupado
 * cada [step] unidades de alto desde la parte alta de la figura; [offset] es lo que el párrafo
 * empieza por debajo de esa parte alta. El hueco está del lado de [atStart].
 */
data class WrapContour(val atStart: Boolean, val widths: List<Float>, val step: Float, val offset: Float) {
    init {
        require(step > 0f) { "El paso del contorno debe ser positivo" }
    }

    /** Ancho que ocupa la figura en una línea que va de [top] a [bottom] (relativos al párrafo). */
    fun insetFor(top: Float, bottom: Float): Float {
        if (widths.isEmpty()) return 0f
        val first = ((offset + top) / step).toInt().coerceAtLeast(0)
        val last = ((offset + bottom - 0.01f) / step).toInt().coerceAtLeast(first)
        var widest = 0f
        for (i in first..minOf(last, widths.lastIndex)) widest = maxOf(widest, widths[i])
        return widest
    }

    /** Hueco al inicio de la línea. */
    fun startFor(top: Float, bottom: Float): Float = if (atStart) insetFor(top, bottom) else 0f

    /** Hueco al final de la línea. */
    fun endFor(top: Float, bottom: Float): Float = if (atStart) 0f else insetFor(top, bottom)
}
