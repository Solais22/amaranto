package com.amaranto.feature.editor.export

import android.graphics.Canvas
import android.graphics.Paint
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PaperStyle

/**
 * Dibujo del papel de una hoja (rayado, cuadriculado, de puntos o milimétrico). Lo comparten la
 * pantalla, el PDF y las imágenes, así que se ve igual en los tres. Las medidas salen en unidades
 * de maquetación y se calculan una vez por tamaño de hoja.
 */
object PaperPattern {
    private const val RuledTwips = 397
    private const val GridTwips = 283
    private const val MillimeterTwips = 57
    private const val CentimeterTwips = 567
    private const val FineWidthPoints = 0.35f
    private const val StrongWidthPoints = 0.8f
    private const val DotWidthPoints = 1.4f
    private const val MaxCached = 12

    private const val FineColor = 0xFFC9D6E8.toInt()
    private const val StrongColor = 0xFF9DB4D6.toInt()

    private class Marks(val fine: FloatArray, val strong: FloatArray, val dots: FloatArray)

    private val cache = HashMap<String, Marks>()

    private val finePaint = Paint().apply {
        style = Paint.Style.STROKE
        color = FineColor
        strokeWidth = LayoutUnits.PerPoint * FineWidthPoints
    }
    private val strongPaint = Paint().apply {
        style = Paint.Style.STROKE
        color = StrongColor
        strokeWidth = LayoutUnits.PerPoint * StrongWidthPoints
    }
    private val dotPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = StrongColor
        strokeWidth = LayoutUnits.PerPoint * DotWidthPoints
    }

    /** Dibuja el papel de [setup] en una hoja de [width] por [height] unidades de maquetación. */
    fun draw(canvas: Canvas, setup: PageSetup, width: Float, height: Float) {
        if (setup.paperStyle == PaperStyle.PLAIN) return
        val marks = marksFor(setup, width, height)
        if (marks.fine.isNotEmpty()) canvas.drawLines(marks.fine, finePaint)
        if (marks.strong.isNotEmpty()) canvas.drawLines(marks.strong, strongPaint)
        if (marks.dots.isNotEmpty()) canvas.drawPoints(marks.dots, dotPaint)
    }

    @Synchronized
    private fun marksFor(setup: PageSetup, width: Float, height: Float): Marks {
        val key = "${setup.paperStyle}:${width.toInt()}:${height.toInt()}:${setup.margins.top}:${setup.margins.bottom}"
        cache[key]?.let { return it }
        if (cache.size >= MaxCached) cache.clear()
        return build(setup, width, height).also { cache[key] = it }
    }

    private fun build(setup: PageSetup, width: Float, height: Float): Marks {
        val fine = ArrayList<Float>()
        val strong = ArrayList<Float>()
        val dots = ArrayList<Float>()
        when (setup.paperStyle) {
            PaperStyle.PLAIN -> Unit
            PaperStyle.RULED -> {
                // Las rayas van entre el margen de arriba y el de abajo, como en un cuaderno.
                val step = LayoutUnits.fromTwips(RuledTwips)
                val top = LayoutUnits.fromTwips(setup.margins.top)
                val bottom = height - LayoutUnits.fromTwips(setup.margins.bottom)
                var y = top + step
                while (y <= bottom) {
                    fine.addLine(0f, y, width, y)
                    y += step
                }
            }
            PaperStyle.GRID -> {
                val step = LayoutUnits.fromTwips(GridTwips)
                lines(fine, strong, step, perCentimeter = 0, width, height)
            }
            PaperStyle.MILLIMETER -> {
                val step = LayoutUnits.fromTwips(MillimeterTwips)
                lines(fine, strong, step, perCentimeter = CentimeterTwips / MillimeterTwips, width, height)
            }
            PaperStyle.DOTS -> {
                val step = LayoutUnits.fromTwips(GridTwips)
                var x = step
                while (x < width) {
                    var y = step
                    while (y < height) {
                        dots.add(x)
                        dots.add(y)
                        y += step
                    }
                    x += step
                }
            }
        }
        return Marks(fine.toFloatArray(), strong.toFloatArray(), dots.toFloatArray())
    }

    /** Líneas verticales y horizontales cada [step]; cada [perCentimeter] la línea es más marcada (0: ninguna). */
    private fun lines(
        fine: MutableList<Float>,
        strong: MutableList<Float>,
        step: Float,
        perCentimeter: Int,
        width: Float,
        height: Float,
    ) {
        if (step <= 0f) return
        var index = 1
        while (index * step < width) {
            val x = index * step
            val target = if (perCentimeter > 0 && index % perCentimeter == 0) strong else fine
            target.addLine(x, 0f, x, height)
            index++
        }
        index = 1
        while (index * step < height) {
            val y = index * step
            val target = if (perCentimeter > 0 && index % perCentimeter == 0) strong else fine
            target.addLine(0f, y, width, y)
            index++
        }
    }

    private fun MutableList<Float>.addLine(x0: Float, y0: Float, x1: Float, y1: Float) {
        add(x0); add(y0); add(x1); add(y1)
    }
}
