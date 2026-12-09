package com.amaranto.feature.editor.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.amaranto.core.model.block.ShapeSpec
import java.io.ByteArrayOutputStream

/** Las formas que se pueden insertar. */
enum class ShapeKind(val label: String, val isLine: Boolean) {
    RECTANGLE("Rectángulo", false),
    ROUNDED("Rectángulo redondeado", false),
    OVAL("Óvalo", false),
    TRIANGLE("Triángulo", false),
    LINE("Línea", true),
    ARROW("Flecha", true),
}

/**
 * Dibuja una forma sencilla. En pantalla y en PDF se dibuja como vector al tamaño que tenga;
 * además se guarda como imagen PNG con el documento para que viaje en Word.
 */
object ShapePicture {
    private const val Width = 960
    private const val BoxHeight = 640
    private const val LineHeight = 160
    private const val MaxSide = 1600
    private const val DesignTwips = 15f

    /** Medidas de la imagen en píxeles. */
    fun sizeOf(kind: ShapeKind): PixelSize = PixelSize(Width, if (kind.isLine) LineHeight else BoxHeight)

    /** Los bytes PNG de la forma descrita por [spec]: contorno, relleno (o transparente) y grosor. */
    fun render(spec: ShapeSpec): ByteArray {
        val kind = ShapeKind.valueOf(spec.kind)
        val size = sizeOf(kind)
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), spec, RectF(0f, 0f, size.width.toFloat(), size.height.toFloat()), 1f)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    /**
     * El PNG de la forma dibujada para una caja de [widthTwips] × [heightTwips]: conserva las
     * proporciones y el grosor del contorno, así que en Word no sale estirada. El lado mayor mide
     * como mucho [MaxSide] píxeles.
     */
    fun renderFor(spec: ShapeSpec, widthTwips: Int, heightTwips: Int): ByteArray? {
        if (widthTwips <= 0 || heightTwips <= 0) return null
        val scale = MaxSide.toFloat() / maxOf(widthTwips, heightTwips)
        val width = (widthTwips * scale).toInt().coerceAtLeast(1)
        val height = (heightTwips * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        // Un píxel de diseño equivale a 15 twips (ver ImageDrawing).
        draw(Canvas(bitmap), spec, RectF(0f, 0f, width.toFloat(), height.toFloat()), DesignTwips * scale)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    /**
     * Dibuja la forma como vector dentro de [bounds]. [unit] es lo que vale un píxel de diseño
     * (el grosor, las esquinas redondas y la punta de la flecha) en las unidades del lienzo: así,
     * al estirar la figura el contorno conserva su grosor y no se deforma ni se pixela.
     */
    fun draw(canvas: Canvas, spec: ShapeSpec, bounds: RectF, unit: Float) {
        val kind = ShapeKind.valueOf(spec.kind)
        val width = spec.strokeWidth * unit
        val inset = (maxOf(spec.strokeWidth / 2f, 2f) + 2f) * unit
        val area = RectF(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
        if (area.width() <= 0f || area.height() <= 0f) return
        val round = 90f * unit
        val head = 70f * unit
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.stroke
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.fill ?: 0
            style = Paint.Style.FILL
        }
        val hasFill = spec.fill != null && !kind.isLine
        val hasStroke = spec.strokeWidth > 0
        fun shape(drawFill: (Paint) -> Unit, drawLine: (Paint) -> Unit) {
            if (hasFill) drawFill(fill)
            if (hasStroke) drawLine(line)
        }
        when (kind) {
            ShapeKind.RECTANGLE -> shape({ canvas.drawRect(area, it) }, { canvas.drawRect(area, it) })
            ShapeKind.ROUNDED -> {
                // Las esquinas nunca pasan de la mitad del lado más corto.
                val radius = minOf(round, area.width() / 2f, area.height() / 2f)
                shape({ canvas.drawRoundRect(area, radius, radius, it) }, { canvas.drawRoundRect(area, radius, radius, it) })
            }
            ShapeKind.OVAL -> shape({ canvas.drawOval(area, it) }, { canvas.drawOval(area, it) })
            ShapeKind.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(area.centerX(), area.top)
                    lineTo(area.right, area.bottom)
                    lineTo(area.left, area.bottom)
                    close()
                }
                shape({ canvas.drawPath(path, it) }, { canvas.drawPath(path, it) })
            }
            ShapeKind.LINE -> if (hasStroke) canvas.drawLine(area.left, area.centerY(), area.right, area.centerY(), line)
            ShapeKind.ARROW -> {
                val y = area.centerY()
                if (hasStroke) {
                    canvas.drawLine(area.left, y, area.right, y, line)
                    canvas.drawLine(area.right - head, y - head, area.right, y, line)
                    canvas.drawLine(area.right - head, y + head, area.right, y, line)
                }
            }
        }
    }
}
