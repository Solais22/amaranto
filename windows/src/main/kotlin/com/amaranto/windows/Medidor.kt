package com.amaranto.windows

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.amaranto.core.layout.LineMetrics
import com.amaranto.core.layout.MeasuredParagraph
import com.amaranto.core.layout.ParagraphMeasurer
import com.amaranto.core.layout.ParagraphRequest
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.VerticalPosition
import androidx.compose.ui.text.TextStyle as ComposeStyle
import com.amaranto.core.layout.TextStyle as DocStyle

private fun familia(nombre: String) = FontFamily(
    Font("font/${nombre}_regular.ttf"),
    Font("font/${nombre}_bold.ttf", FontWeight.Bold),
    Font("font/${nombre}_italic.ttf", style = FontStyle.Italic),
    Font("font/${nombre}_bold_italic.ttf", FontWeight.Bold, FontStyle.Italic),
)

private val Carlito = familia("carlito")
private val Arimo = familia("arimo")

private fun letra(nombre: String): FontFamily = when (nombre.lowercase()) {
    "arial", "arimo", "helvetica", "liberation sans" -> Arimo
    "times new roman", "cambria", "georgia", "tinos", "caladea", "serif" -> FontFamily.Serif
    "courier new", "consolas", "cousine", "monospace" -> FontFamily.Monospace
    else -> Carlito
}

/** Alto natural de línea de Carlito respecto al tamaño de letra. */
private const val AltoNatural = 1.2207f

/**
 * Mide párrafos en unidades de maquetación (1 unidad = 1 px con densidad 1).
 * Aún no hace tabuladores propios, letra capital ni el contorno «estrecho».
 */
class Medidor : ParagraphMeasurer {
    private val medidor = TextMeasurer(createFontFamilyResolver(), Density(1f), LayoutDirection.Ltr, 0)

    override fun measure(request: ParagraphRequest): MeasuredParagraph {
        val texto = request.text
        // El hueco de una imagen se aproxima estrechando el párrafo entero.
        val inicio = if (request.wrapLines > 0) request.wrapStart else 0f
        val fin = if (request.wrapLines > 0) request.wrapEnd else 0f
        val ancho = (request.width - inicio - fin).toInt().coerceAtLeast(1)

        val anotado: AnnotatedString = buildAnnotatedString {
            for (run in request.runs) {
                pushStyle(tramo(run.style))
                append(run.text)
                pop()
            }
        }
        val mayor = request.runs.maxOfOrNull { it.style.size } ?: request.emptyStyle.size
        var estilo = ComposeStyle(
            fontFamily = letra(request.emptyStyle.fontFamily),
            fontSize = request.emptyStyle.size.sp,
            textAlign = when (request.alignment) {
                Alignment.START -> TextAlign.Start
                Alignment.CENTER -> TextAlign.Center
                Alignment.END -> TextAlign.End
                Alignment.JUSTIFY -> TextAlign.Justify
            },
            textIndent = TextIndent(request.firstLineIndent.sp, request.otherLinesIndent.sp),
        )
        if (request.lineSpacing != 1f) {
            estilo = estilo.merge(ParagraphStyle(lineHeight = (mayor * AltoNatural * request.lineSpacing).sp))
        }
        val resultado = medidor.measure(
            text = anotado,
            style = estilo,
            constraints = Constraints(minWidth = ancho, maxWidth = ancho),
        )
        return Parrafo(texto, resultado, inicio)
    }

    private fun tramo(estilo: DocStyle): SpanStyle {
        val indice = estilo.verticalPosition != VerticalPosition.BASELINE
        val rayas = listOfNotNull(
            TextDecoration.Underline.takeIf { estilo.underline },
            TextDecoration.LineThrough.takeIf { estilo.strikethrough },
        )
        return SpanStyle(
            color = estilo.color?.let { Color(it) } ?: Color(0xFF1D1B20),
            background = estilo.highlight?.let { Color(it) } ?: Color.Unspecified,
            fontFamily = letra(estilo.fontFamily),
            fontSize = (if (indice) estilo.size * 0.65f else estilo.size).sp,
            fontWeight = if (estilo.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (estilo.italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (rayas.isEmpty()) null else TextDecoration.combine(rayas),
            baselineShift = when (estilo.verticalPosition) {
                VerticalPosition.SUPERSCRIPT -> BaselineShift.Superscript
                VerticalPosition.SUBSCRIPT -> BaselineShift.Subscript
                else -> null
            },
            letterSpacing = estilo.letterSpacing.sp,
        )
    }
}

/** Párrafo medido. Los offsets de fuera son puntos de código; Compose usa UTF-16. */
class Parrafo(private val texto: String, val resultado: TextLayoutResult, val margen: Float) : MeasuredParagraph {
    private fun puntos(utf16: Int) = texto.codePointCount(0, utf16.coerceIn(0, texto.length))

    override val lines: List<LineMetrics> = List(resultado.lineCount) { i ->
        LineMetrics(
            start = puntos(resultado.getLineStart(i)),
            end = puntos(resultado.getLineEnd(i)),
            top = resultado.getLineTop(i),
            bottom = resultado.getLineBottom(i),
            baseline = resultado.getLineBaseline(i),
        )
    }

    override val height: Float = lines.last().bottom

    override fun caretX(line: Int, offset: Int): Float {
        if (texto.isEmpty()) return margen + resultado.getLineLeft(0)
        if (line < lines.lastIndex && offset >= lines[line].end) return margen + resultado.getLineRight(line)
        val utf16 = texto.offsetByCodePoints(0, offset.coerceIn(0, puntos(texto.length)))
        return margen + resultado.getHorizontalPosition(utf16, true)
    }
}
