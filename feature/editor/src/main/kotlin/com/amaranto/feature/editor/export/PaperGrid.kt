package com.amaranto.feature.editor.export

import android.graphics.Canvas
import android.graphics.Paint
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.layout.PageLayout
import kotlin.math.roundToInt

/** Un color de papel cuadriculado: el de las líneas finas y el de la línea de cada centímetro. */
class PaperInk(val name: String, val light: Int, val strong: Int)

/** Papel cuadriculado que se imprime detrás del texto: cada cuadro mide [stepTwips]. */
class PaperGrid(val stepTwips: Int, val ink: PaperInk) {
    companion object {
        /** Los colores que se ofrecen: gris de cuaderno, azul de cuadro y verde milimétrico. */
        val Inks = listOf(
            PaperInk("Gris", 0xFFC4C4C4.toInt(), 0xFF8C8C8C.toInt()),
            PaperInk("Azul", 0xFFA9C8EA.toInt(), 0xFF6A9BD1.toInt()),
            PaperInk("Verde", 0xFFA6D4B1.toInt(), 0xFF5FAE76.toInt()),
        )

        private const val CentimeterTwips = 567
        private const val FineWidthPoints = 0.35f
        private const val StrongWidthPoints = 0.8f

        /** Dibuja las líneas sobre la hoja [page], en unidades de maquetación. */
        fun draw(canvas: Canvas, page: PageLayout, grid: PaperGrid) {
            val step = LayoutUnits.fromTwips(grid.stepTwips)
            if (step <= 0f) return
            val perCentimeter = (CentimeterTwips.toFloat() / grid.stepTwips).roundToInt().coerceAtLeast(1)
            val fine = Paint().apply {
                style = Paint.Style.STROKE
                color = grid.ink.light
                strokeWidth = LayoutUnits.PerPoint * FineWidthPoints
            }
            val strong = Paint().apply {
                style = Paint.Style.STROKE
                color = grid.ink.strong
                strokeWidth = LayoutUnits.PerPoint * StrongWidthPoints
            }
            var index = 1
            while (index * step < page.width) {
                val x = index * step
                canvas.drawLine(x, 0f, x, page.height, if (index % perCentimeter == 0) strong else fine)
                index++
            }
            index = 1
            while (index * step < page.height) {
                val y = index * step
                canvas.drawLine(0f, y, page.width, y, if (index % perCentimeter == 0) strong else fine)
                index++
            }
        }
    }
}
