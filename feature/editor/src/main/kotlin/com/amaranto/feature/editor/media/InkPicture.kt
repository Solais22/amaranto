package com.amaranto.feature.editor.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.amaranto.feature.editor.ui.InkStroke
import java.io.ByteArrayOutputStream

/** El dibujo de una página ya recortado: su PNG y dónde va, en unidades de maquetación. */
class InkImage(val bytes: ByteArray, val left: Float, val top: Float, val width: Float, val height: Float)

object InkPicture {
    private const val MaxSide = 2048f
    private const val MaxDensity = 3f
    private const val Padding = 2f
    private const val Lossless = 100

    fun render(strokes: List<InkStroke>): InkImage {
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        for (stroke in strokes) {
            val reach = stroke.width / 2f + Padding
            for (point in stroke.points) {
                left = minOf(left, point.x - reach)
                top = minOf(top, point.y - reach)
                right = maxOf(right, point.x + reach)
                bottom = maxOf(bottom, point.y + reach)
            }
        }
        left = maxOf(0f, left)
        top = maxOf(0f, top)
        val width = maxOf(1f, right - left)
        val height = maxOf(1f, bottom - top)
        val scale = minOf(MaxDensity, MaxSide / maxOf(width, height))
        val bitmap = Bitmap.createBitmap(
            maxOf(1, (width * scale).toInt()), maxOf(1, (height * scale).toInt()), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.translate(-left, -top)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (stroke in strokes) {
            paint.color = stroke.color
            paint.alpha = (stroke.alpha * 255).toInt()
            paint.strokeWidth = stroke.width
            if (stroke.points.size == 1) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(stroke.points[0].x, stroke.points[0].y, stroke.width / 2f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                val path = Path()
                path.moveTo(stroke.points[0].x, stroke.points[0].y)
                for (point in stroke.points.drop(1)) path.lineTo(point.x, point.y)
                canvas.drawPath(path, paint)
            }
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, Lossless, out)
        bitmap.recycle()
        return InkImage(out.toByteArray(), left, top, width, height)
    }
}
