package com.amaranto.feature.editor.media

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.amaranto.core.layout.CellFragment
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle

/**
 * Dibuja una celda que es esquina de una tabla con esquinas redondeadas: el fondo recortado a la
 * curva, los lados rectos acortados y un arco en cada esquina redonda. Lo usan la hoja y el PDF,
 * así que ambos enseñan lo mismo.
 */
object RoundedCell {
    private const val EighthsPerPoint = 8f

    /** [ink] es el color de un borde sin color propio. */
    fun draw(canvas: Canvas, cell: CellFragment, ink: Int) {
        val bounds = cell.bounds
        val corners = cell.corners.fitted(bounds.right - bounds.left, bounds.bottom - bounds.top)
        val left = bounds.left
        val top = bounds.top
        val right = bounds.right
        val bottom = bounds.bottom

        cell.shading?.let {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = it }
            val shape = Path()
            shape.addRoundRect(
                RectF(left, top, right, bottom),
                floatArrayOf(
                    corners.topStart, corners.topStart, corners.topEnd, corners.topEnd,
                    corners.bottomEnd, corners.bottomEnd, corners.bottomStart, corners.bottomStart,
                ),
                Path.Direction.CW,
            )
            canvas.drawPath(shape, fill)
        }

        // Lados rectos: se acortan lo que ocupa cada esquina redonda.
        cell.top?.let { line(canvas, it, ink, left + corners.topStart, top, right - corners.topEnd, top) }
        cell.bottom?.let { line(canvas, it, ink, left + corners.bottomStart, bottom, right - corners.bottomEnd, bottom) }
        line(canvas, cell.start, ink, left, top + corners.topStart, left, bottom - corners.bottomStart)
        line(canvas, cell.end, ink, right, top + corners.topEnd, right, bottom - corners.bottomEnd)

        // Arcos: cada uno usa el borde horizontal de su esquina y, si no tiene, el lado.
        arc(canvas, cell.top ?: cell.start, ink, RectF(left, top, left + 2 * corners.topStart, top + 2 * corners.topStart), 180f, corners.topStart)
        arc(canvas, cell.top ?: cell.end, ink, RectF(right - 2 * corners.topEnd, top, right, top + 2 * corners.topEnd), 270f, corners.topEnd)
        arc(canvas, cell.bottom ?: cell.end, ink, RectF(right - 2 * corners.bottomEnd, bottom - 2 * corners.bottomEnd, right, bottom), 0f, corners.bottomEnd)
        arc(canvas, cell.bottom ?: cell.start, ink, RectF(left, bottom - 2 * corners.bottomStart, left + 2 * corners.bottomStart, bottom), 90f, corners.bottomStart)
    }

    private fun paintOf(border: Border, ink: Int): Paint {
        val dash = LayoutUnits.PerPoint * 3f
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = border.color ?: ink
            strokeWidth = border.widthEighthPoints * LayoutUnits.PerPoint / EighthsPerPoint
            if (border.style == BorderStyle.DASHED) pathEffect = DashPathEffect(floatArrayOf(dash, dash), 0f)
        }
    }

    private fun line(canvas: Canvas, border: Border, ink: Int, x1: Float, y1: Float, x2: Float, y2: Float) {
        if (border.style == BorderStyle.NONE) return
        if (x2 < x1 || y2 < y1) return
        canvas.drawLine(x1, y1, x2, y2, paintOf(border, ink))
    }

    private fun arc(canvas: Canvas, border: Border, ink: Int, box: RectF, start: Float, radius: Float) {
        if (radius <= 0f || border.style == BorderStyle.NONE) return
        canvas.drawArc(box, start, 90f, false, paintOf(border, ink))
    }
}
