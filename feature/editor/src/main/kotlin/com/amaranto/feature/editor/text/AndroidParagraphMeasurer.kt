package com.amaranto.feature.editor.text

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.CharacterStyle
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.LineHeightSpan
import android.text.style.MetricAffectingSpan
import android.text.style.ReplacementSpan
import android.text.style.StrikethroughSpan
import android.text.style.TabStopSpan
import android.text.style.UnderlineSpan
import com.amaranto.core.designsystem.R
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.layout.LineMetrics
import com.amaranto.core.layout.DropCap
import com.amaranto.core.layout.MeasuredParagraph
import com.amaranto.core.layout.ParagraphMeasurer
import com.amaranto.core.layout.ParagraphRequest
import com.amaranto.core.layout.TextStyle
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.VerticalPosition
import java.lang.ref.SoftReference
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Marca invisible que da altura a un párrafo sin texto. */
private const val EmptyParagraph = "​"

/** Diferencia, en unidades, a partir de la cual se considera que una línea no está justificada. */
private const val JustifyTolerance = 1.5f

/** Con qué letra se dibuja cada familia del documento. */
private enum class Face { CARLITO, ARIMO, SERIF, MONOSPACE }

private val SerifFamilies = setOf("times new roman", "cambria", "georgia", "tinos", "caladea", "liberation serif", "serif")
private val MonospaceFamilies = setOf("courier new", "consolas", "cousine", "liberation mono", "monospace")
private val ArialFamilies = setOf("arial", "arimo", "helvetica", "liberation sans")

/**
 * Mide párrafos con [StaticLayout] en unidades de maquetación (cuartos de punto). El zoom se
 * aplica al dibujar, así que nunca cambia los cortes de línea.
 *
 * [measure] se llama desde un único hilo de fondo. Lo que devuelve guarda solo las líneas (poca
 * memoria aun con cientos de miles de párrafos); para dibujarlo o mover el cursor, el hilo
 * principal reconstruye el [StaticLayout] y el sistema puede soltarlo cuando falte memoria.
 */
class AndroidParagraphMeasurer(
    private val inkColor: Int,
    private val resources: Resources,
) : ParagraphMeasurer {

    private val typefaces = HashMap<Pair<Face, Int>, Typeface>()

    override fun measure(request: ParagraphRequest): MeasuredParagraph {
        val source = request.text
        val justified = request.alignment == Alignment.JUSTIFY
        // El párrafo guarda solo sus líneas; el StaticLayout se reconstruye si hace falta dibujarlo.
        val dropCap = dropCapOf(request, source)
        return AndroidMeasuredParagraph(source, buildLayout(request, source), justified, dropCap) { buildLayout(request, source) }
    }

    /** Pincel del texto normal del párrafo. */
    private fun bodyPaint(request: ParagraphRequest): TextPaint {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
        paint.hinting = Paint.HINTING_OFF
        paint.color = inkColor
        paint.textSize = request.emptyStyle.size
        paint.typeface = typeface(request.emptyStyle)
        return paint
    }

    /** La letra capital del párrafo, si lleva: qué letra, con qué pincel y cuánto hueco pide. */
    private fun dropCapOf(request: ParagraphRequest, source: String): DropCapLetter? {
        if (request.dropCapLines < 2 || !DropCap.eligible(source)) return null
        val style = request.runs.firstOrNull()?.style ?: request.emptyStyle
        val body = bodyPaint(request)
        val lineHeight = body.fontSpacing * request.lineSpacing
        val paint = TextPaint(body)
        paint.typeface = typeface(style)
        paint.textSize = DropCap.letterSize(style.size, lineHeight, request.dropCapLines)
        style.color?.let { paint.color = it }
        val letter = String(Character.toChars(source.codePointAt(0)))
        val gap = paint.textSize * DropCap.GapRatio
        return DropCapLetter(letter, paint, paint.measureText(letter) + gap, request.firstLineIndent, request.dropCapLines)
    }

    /** Mide [request] con [StaticLayout]; es la parte cara y la que se reconstruye al dibujar. */
    private fun buildLayout(request: ParagraphRequest, source: String): StaticLayout {
        val paint = bodyPaint(request)

        val custom = request.tabStops.isNotEmpty() && source.indexOf('\t') >= 0
        var layout = layoutOf(styledText(request, source, defaultTabs = true), paint, request)
        if (custom) {
            // Segunda pasada: cada tabulador se sustituye por un hueco del ancho exacto que
            // pide su tope (izquierdo, centrado o derecho), calculado sobre la primera medida.
            val plans = planTabs(layout, source, request)
            if (plans.isNotEmpty()) {
                val text = styledText(request, source, defaultTabs = false)
                for (plan in plans) {
                    text.setSpan(TabSpan(plan.width, plan.leader), plan.index, plan.index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                layout = layoutOf(text, paint, request)
            }
        }
        return layout
    }

    private fun styledText(request: ParagraphRequest, source: String, defaultTabs: Boolean): SpannableString {
        val empty = source.isEmpty()
        val text = SpannableString(if (empty) EmptyParagraph else source)
        if (empty) {
            applyStyle(text, 0, text.length, request.emptyStyle)
        } else {
            var start = 0
            for (run in request.runs) {
                val end = start + run.text.length
                if (end > start) applyStyle(text, start, end, run.style)
                start = end
            }
        }
        applyParagraphSpans(text, request, defaultTabs)
        // La letra capital se dibuja aparte: en el texto su sitio queda sin ancho.
        if (request.dropCapLines >= 2 && DropCap.eligible(source)) {
            text.setSpan(HiddenSpan(), 0, Character.charCount(source.codePointAt(0)), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return text
    }

    private fun layoutOf(text: SpannableString, paint: TextPaint, request: ParagraphRequest): StaticLayout {
        val width = maxOf(1, request.width.roundToInt())
        // Las reglas de partir palabras dependen del idioma: aquí, el español.
        if (request.hyphenate) paint.textLocale = java.util.Locale.forLanguageTag("es")
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        val cap = dropCapOf(request, text.toString())
        // «Todas las líneas» llega como un número enorme: nunca hay más líneas que letras (más una
        // si está vacío), y el arreglo de sangrías no puede pedir gigas de memoria.
        val lines = minOf(maxOf(request.wrapLines, cap?.lines ?: 0), text.length + 1)
        if (lines > 0) {
            // El hueco de la imagen y el de la letra capital: sangría extra en las primeras líneas; la última cifra se repite.
            // Con contorno (texto «estrecho»), el hueco de cada línea sale de su altura estimada.
            val contour = request.wrapContour
            val rowHeight = (paint.fontMetrics.descent - paint.fontMetrics.ascent) * request.lineSpacing
            fun wrapStartOf(line: Int): Float = when {
                line >= request.wrapLines -> 0f
                contour != null -> contour.startFor(line * rowHeight, (line + 1) * rowHeight)
                else -> request.wrapStart
            }
            fun wrapEndOf(line: Int): Float = when {
                line >= request.wrapLines -> 0f
                contour != null -> contour.endFor(line * rowHeight, (line + 1) * rowHeight)
                else -> request.wrapEnd
            }
            val left = IntArray(lines + 1) {
                if (it >= lines) 0 else wrapStartOf(it).roundToInt() + (if (cap != null && it < cap.lines) cap.width.roundToInt() else 0)
            }
            val right = IntArray(lines + 1) { if (it >= lines) 0 else wrapEndOf(it).roundToInt() }
            builder.setIndents(left, right)
        }
        return builder
            .setAlignment(alignmentOf(request.alignment))
            .setTextDirection(
                if (request.rightToLeft) {
                    android.text.TextDirectionHeuristics.RTL
                } else {
                    android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR
                },
            )
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(
                if (request.hyphenate) Layout.HYPHENATION_FREQUENCY_NORMAL else Layout.HYPHENATION_FREQUENCY_NONE,
            )
            .setJustificationMode(
                if (request.alignment == Alignment.JUSTIFY) {
                    Layout.JUSTIFICATION_MODE_INTER_WORD
                } else {
                    Layout.JUSTIFICATION_MODE_NONE
                },
            )
            .build()
    }

    /** El hueco que ocupa un tabulador y el relleno que lleva. */
    private class TabPlan(val index: Int, val width: Int, val leader: TabLeader)

    private fun planTabs(layout: StaticLayout, source: String, request: ParagraphRequest): List<TabPlan> {
        val plans = ArrayList<TabPlan>()
        var shift = 0f
        var index = source.indexOf('\t')
        while (index >= 0) {
            val line = layout.getLineForOffset(index)
            val from = layout.getPrimaryHorizontal(index)
            val naturalWidth = layout.getPrimaryHorizontal(index + 1) - from
            val sameLine = layout.getLineForOffset(index + 1) == line
            val x = from + shift
            val stop = request.tabStops.firstOrNull { it.position > x + 0.5f }
            if (stop != null && sameLine) {
                // El texto que sigue al tabulador llega hasta el siguiente tabulador o fin de línea.
                var end = source.indexOf('\t', index + 1).let { if (it < 0) source.length else it }
                end = minOf(end, layout.getLineEnd(line))
                if (end > 0 && source[end - 1] == '\n') end--
                val segment = if (end > index + 1) {
                    layout.getPrimaryHorizontal(end) - layout.getPrimaryHorizontal(index + 1)
                } else {
                    0f
                }
                val room = when (stop.align) {
                    TabAlign.LEFT -> stop.position - x
                    TabAlign.CENTER -> stop.position - x - segment / 2
                    TabAlign.RIGHT -> stop.position - x - segment
                }
                // Se redondea hacia abajo: redondear hacia arriba pasaba el margen por menos de un píxel y el
                // número de página caía a otra línea.
                val width = floor(maxOf(1f, room)).toInt()
                plans.add(TabPlan(index, width, stop.leader))
                shift += width - naturalWidth
            } else {
                // Sin tope personalizado se sigue la rejilla normal, ya aplicada en la primera pasada.
                plans.add(TabPlan(index, maxOf(1f, naturalWidth).roundToInt(), TabLeader.NONE))
            }
            index = source.indexOf('\t', index + 1)
        }
        return plans
    }

    private fun applyStyle(text: SpannableString, start: Int, end: Int, style: TextStyle) {
        fun add(span: Any) = text.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        add(AbsoluteSizeSpan(style.size.roundToInt()))
        add(FontSpan(typeface(style)))
        if (style.verticalPosition != VerticalPosition.BASELINE) {
            add(ScriptSpan(style.size, style.verticalPosition == VerticalPosition.SUPERSCRIPT))
        }
        if (style.letterSpacing != 0f) add(LetterSpacingSpan(style.letterSpacing / style.size))
        if (style.underline) add(UnderlineSpan())
        if (style.doubleUnderline) add(DoubleUnderlineSpan())
        if (style.strikethrough) add(StrikethroughSpan())
        style.color?.let { add(ForegroundColorSpan(it)) }
        style.highlight?.let { add(BackgroundColorSpan(it)) }
    }

    private fun applyParagraphSpans(text: SpannableString, request: ParagraphRequest, defaultTabs: Boolean) {
        fun add(span: Any) = text.setSpan(span, 0, text.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)

        val first = request.firstLineIndent.roundToInt()
        val rest = request.otherLinesIndent.roundToInt()
        if (first != 0 || rest != 0) add(LeadingMarginSpan.Standard(first, rest))
        if (request.lineSpacing != 1f) add(SpacingSpan(request.lineSpacing))
        if (defaultTabs && text.indexOf('\t') >= 0 && request.tabInterval >= 1f) {
            var stop = request.tabInterval
            while (stop < request.width) {
                add(TabStopSpan.Standard(stop.roundToInt()))
                stop += request.tabInterval
            }
        }
    }

    private fun alignmentOf(alignment: Alignment): Layout.Alignment = when (alignment) {
        Alignment.START, Alignment.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
        Alignment.CENTER -> Layout.Alignment.ALIGN_CENTER
        Alignment.END -> Layout.Alignment.ALIGN_OPPOSITE
    }

    /**
     * Carlito (mismas medidas que Calibri) y Arimo (mismas que Arial) van dentro de la app: así
     * los acentos y las negritas se ven igual en cualquier teléfono. Las familias con remates o
     * de ancho fijo todavía se sustituyen por las del sistema.
     */
    private fun typeface(style: TextStyle): Typeface {
        val variant = when {
            style.bold && style.italic -> Typeface.BOLD_ITALIC
            style.bold -> Typeface.BOLD
            style.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val face = when (style.fontFamily.lowercase()) {
            in SerifFamilies -> Face.SERIF
            in MonospaceFamilies -> Face.MONOSPACE
            in ArialFamilies -> Face.ARIMO
            else -> Face.CARLITO
        }
        // Un párrafo medido puede reconstruirse en el hilo principal mientras el de fondo mide otros.
        return synchronized(typefaces) { typefaces.getOrPut(face to variant) {
            when (face) {
                Face.SERIF -> Typeface.create(Typeface.SERIF, variant)
                Face.MONOSPACE -> Typeface.create(Typeface.MONOSPACE, variant)
                Face.CARLITO, Face.ARIMO -> resources.getFont(fontResource(face, variant))
            }
        } }
    }

    private fun fontResource(face: Face, variant: Int): Int {
        val carlito = face == Face.CARLITO
        return when (variant) {
            Typeface.BOLD -> if (carlito) R.font.carlito_bold else R.font.arimo_bold
            Typeface.ITALIC -> if (carlito) R.font.carlito_italic else R.font.arimo_italic
            Typeface.BOLD_ITALIC -> if (carlito) R.font.carlito_bold_italic else R.font.arimo_bold_italic
            else -> if (carlito) R.font.carlito_regular else R.font.arimo_regular
        }
    }
}

/** Una letra capital: lo necesario para dibujarla y el hueco que deja en las primeras líneas. */
class DropCapLetter(val letter: String, val paint: TextPaint, val width: Float, val x: Float, val lines: Int)

/** Carácter sin ancho ni dibujo: aparta del texto la letra que se dibuja como capital. */
private class HiddenSpan : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int = 0

    override fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) = Unit
}

/**
 * Sustituye un carácter de tabulación por un hueco de ancho fijo y, si se pide, lo rellena con
 * puntos o con una línea hasta el texto siguiente.
 */
private class TabSpan(private val width: Int, private val leader: TabLeader) : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int = width

    override fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        when (leader) {
            TabLeader.NONE -> Unit
            TabLeader.DOTS -> {
                val step = paint.textSize * DotStep
                val dot = paint.measureText(".")
                var at = x + step / 2
                while (at + dot <= x + width) {
                    canvas.drawText(".", at, y.toFloat(), paint)
                    at += step
                }
            }
            TabLeader.LINE -> {
                val saved = paint.strokeWidth
                paint.strokeWidth = maxOf(1f, paint.textSize / LineThickness)
                canvas.drawLine(x, y + paint.textSize * LineDrop, x + width, y + paint.textSize * LineDrop, paint)
                paint.strokeWidth = saved
            }
        }
    }

    private companion object {
        const val DotStep = 0.33f
        const val LineThickness = 18f
        const val LineDrop = 0.08f
    }
}

/** Marca el texto con subrayado doble; no cambia cómo se mide. */
private class DoubleUnderlineSpan : CharacterStyle() {
    override fun updateDrawState(paint: TextPaint) = Unit
}

private class FontSpan(private val typeface: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(paint: TextPaint) {
        paint.typeface = typeface
    }

    override fun updateMeasureState(paint: TextPaint) {
        paint.typeface = typeface
    }
}

/** Superíndice o subíndice: letra más pequeña y desplazada respecto a la línea base. */
private class ScriptSpan(private val baseSize: Float, private val up: Boolean) : MetricAffectingSpan() {
    override fun updateDrawState(paint: TextPaint) = apply(paint)

    override fun updateMeasureState(paint: TextPaint) = apply(paint)

    private fun apply(paint: TextPaint) {
        paint.textSize = baseSize * GlassTokens.Editor.ScriptScale
        val shift = if (up) -GlassTokens.Editor.SuperscriptShift else GlassTokens.Editor.SubscriptShift
        paint.baselineShift += (baseSize * shift).roundToInt()
    }
}

/**
 * Interlineado múltiplo del sencillo, aplicado también a la última línea, como en Word.
 * [StaticLayout] llama a [chooseHeight] con las medidas propias de cada línea.
 */
private class SpacingSpan(private val multiple: Float) : LineHeightSpan {
    override fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanstartv: Int,
        lineHeight: Int,
        metrics: Paint.FontMetricsInt,
    ) {
        val extra = ((metrics.descent - metrics.ascent) * (multiple - 1f)).roundToInt()
        metrics.descent += extra
        metrics.bottom += extra
    }
}

/**
 * Párrafo medido, que además sabe dibujarse. Las [lines] y la [height] se calculan una vez y son
 * lo único que se conserva siempre; el [StaticLayout] (lo que más pesa) vive en una referencia
 * blanda y [rebuild] lo vuelve a crear cuando se necesita dibujar o medir un cursor.
 */
class AndroidMeasuredParagraph(
    private val source: String,
    firstLayout: StaticLayout,
    private val justified: Boolean,
    private val dropCap: DropCapLetter?,
    private val rebuild: () -> StaticLayout,
) : MeasuredParagraph {

    /** Todo lo que depende del [StaticLayout] y se puede volver a calcular. */
    private class Detail(val source: String, val layout: StaticLayout) {
        /** Offset en puntos de código de cada offset UTF-16, y su inversa. */
        val toCodePoint = IntArray(source.length + 1)
        val toUtf16: IntArray

        init {
            val units = ArrayList<Int>(source.length + 1)
            var unit = 0
            var point = 0
            while (unit < source.length) {
                val size = Character.charCount(source.codePointAt(unit))
                for (inner in 0 until size) toCodePoint[unit + inner] = point
                units.add(unit)
                unit += size
                point++
            }
            toCodePoint[source.length] = point
            units.add(source.length)
            toUtf16 = units.toIntArray()
        }
    }

    @Volatile
    private var cached: SoftReference<Detail>

    override val lines: List<LineMetrics>
    override val height: Float

    init {
        val detail = Detail(source, firstLayout)
        val layout = detail.layout
        lines = List(layout.lineCount) { line ->
            LineMetrics(
                start = detail.toCodePoint[layout.getLineStart(line).coerceAtMost(source.length)],
                end = detail.toCodePoint[layout.getLineEnd(line).coerceAtMost(source.length)],
                top = layout.getLineTop(line).toFloat(),
                bottom = layout.getLineBottom(line).toFloat(),
                baseline = layout.getLineBaseline(line).toFloat(),
            )
        }
        height = layout.height.toFloat()
        cached = SoftReference(detail)
    }

    /** El detalle vivo, o uno nuevo si el sistema soltó el anterior. */
    private fun detail(): Detail {
        cached.get()?.let { return it }
        return Detail(source, rebuild()).also { cached = SoftReference(it) }
    }

    override fun caretX(line: Int, offset: Int): Float {
        val detail = detail()
        val layout = detail.layout
        if (source.isEmpty()) return layout.getPrimaryHorizontal(0)
        val unit = detail.toUtf16[offset.coerceIn(0, detail.toUtf16.lastIndex)]
        val lineStart = layout.getLineStart(line)
        val lineEnd = layout.getLineEnd(line)
        val last = line == layout.lineCount - 1
        if (!last && unit >= lineEnd) {
            // El final de una línea intermedia: tras su último carácter visible.
            val visible = visibleEnd(lineStart, lineEnd)
            return if (visible < lineEnd) horizontal(layout, line, visible) else layout.getLineRight(line)
        }
        return horizontal(layout, line, unit.coerceIn(lineStart, lineEnd))
    }

    private fun visibleEnd(start: Int, end: Int): Int {
        var result = end
        while (result > start && source[result - 1].isWhitespace()) result--
        return result
    }

    /**
     * Posición horizontal dentro de la línea. Algunas versiones de Android no cuentan el
     * reparto del justificado: se detecta mirando dónde acaba la línea y se compensa.
     */
    private fun horizontal(layout: StaticLayout, line: Int, unit: Int): Float {
        val x = layout.getPrimaryHorizontal(unit)
        if (!justified || line == layout.lineCount - 1) return x
        val start = layout.getLineStart(line)
        val end = layout.getLineEnd(line)
        val visible = visibleEnd(start, end)
        if (visible >= end) return x
        val missing = layout.width - layout.getPrimaryHorizontal(visible)
        if (abs(missing) <= JustifyTolerance) return x
        var spaces = 0
        var before = 0
        for (index in start until visible) {
            if (source[index] == ' ') {
                spaces++
                if (index < unit) before++
            }
        }
        return if (spaces == 0) x else x + missing * before / spaces
    }

    /** Dibuja las líneas de [first] a [last]; las coordenadas son las del párrafo. */
    fun draw(canvas: Canvas, first: Int, last: Int) {
        val layout = detail().layout
        if (first == 0 && last == layout.lineCount - 1) {
            layout.draw(canvas)
            drawSecondUnderlines(canvas, layout, first, last)
            drawDropCap(canvas, layout)
            return
        }
        canvas.save()
        // A los lados se deja margen: una cursiva puede sobresalir de la caja del párrafo.
        canvas.clipRect(
            -layout.width.toFloat(),
            layout.getLineTop(first).toFloat(),
            layout.width * 2f,
            layout.getLineBottom(last).toFloat(),
        )
        layout.draw(canvas)
        drawSecondUnderlines(canvas, layout, first, last)
        if (first == 0) drawDropCap(canvas, layout)
        canvas.restore()
    }

    /** Android solo subraya con una línea: la segunda del subrayado doble se dibuja aparte. */
    private fun drawSecondUnderlines(canvas: Canvas, layout: StaticLayout, first: Int, last: Int) {
        val text = layout.text as? Spanned ?: return
        for (span in text.getSpans(0, text.length, DoubleUnderlineSpan::class.java)) {
            val from = text.getSpanStart(span)
            val to = text.getSpanEnd(span)
            val size = text.getSpans(from, to, AbsoluteSizeSpan::class.java).firstOrNull()?.size?.toFloat()
                ?: layout.paint.textSize
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = text.getSpans(from, to, ForegroundColorSpan::class.java).firstOrNull()?.foregroundColor
                ?: layout.paint.color
            paint.strokeWidth = size / 18f
            for (line in maxOf(first, layout.getLineForOffset(from))..minOf(last, layout.getLineForOffset(to))) {
                val start = maxOf(from, layout.getLineStart(line))
                val end = minOf(to, visibleEnd(layout.getLineStart(line), layout.getLineEnd(line)))
                if (start >= end) continue
                val y = layout.getLineBaseline(line) + size * 0.22f
                canvas.drawLine(horizontal(layout, line, start), y, horizontal(layout, line, end), y, paint)
            }
        }
    }

    /** La letra capital apoyada en la línea base de la última línea que ocupa. */
    private fun drawDropCap(canvas: Canvas, layout: StaticLayout) {
        val cap = dropCap ?: return
        val line = minOf(cap.lines, layout.lineCount) - 1
        canvas.drawText(cap.letter, cap.x, layout.getLineBaseline(line).toFloat(), cap.paint)
    }
}
