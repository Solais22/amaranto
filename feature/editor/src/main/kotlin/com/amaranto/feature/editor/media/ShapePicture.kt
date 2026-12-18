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
    DOUBLE_ARROW("Flecha doble", true),
    DIAMOND("Rombo", false),
    PENTAGON("Pentágono", false),
    HEXAGON("Hexágono", false),
    STAR("Estrella", false),
    CROSS("Cruz", false),
}

/**
 * Dibuja una forma sencilla. En pantalla y en PDF se dibuja como vector al tamaño que tenga;
 * además se guarda como imagen PNG con el documento para que viaje en Word.
 */
object ShapePicture {
    /** Cuánto se mete cada punta interior de la estrella respecto a las exteriores. */
    private const val StarInner = 0.42f

    /**
     * Un polígono de [sides] vértices dentro de [area], el primero a [start] grados. Con
     * [inner] menor que 1, los vértices impares se acercan al centro (estrella).
     */
    private fun polygon(
        canvas: Canvas,
        area: RectF,
        sides: Int,
        start: Double,
        inner: Float,
        paint: ((Paint) -> Unit, (Paint) -> Unit) -> Unit,
    ) {
        val path = Path()
        for (i in 0 until sides) {
            val angle = Math.toRadians(start + 360.0 * i / sides)
            val reach = if (i % 2 == 1) inner else 1f
            val x = area.centerX() + (area.width() / 2f) * reach * Math.cos(angle).toFloat()
            val y = area.centerY() + (area.height() / 2f) * reach * Math.sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        paint({ canvas.drawPath(path, it) }, { canvas.drawPath(path, it) })
    }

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
            ShapeKind.DIAMOND -> polygon(canvas, area, 4, 0.0, 1f, ::shape)
            ShapeKind.PENTAGON -> polygon(canvas, area, 5, -90.0, 1f, ::shape)
            ShapeKind.HEXAGON -> polygon(canvas, area, 6, 0.0, 1f, ::shape)
            ShapeKind.STAR -> polygon(canvas, area, 10, -90.0, StarInner, ::shape)
            ShapeKind.CROSS -> {
                val x1 = area.left + area.width() / 3f
                val x2 = area.right - area.width() / 3f
                val y1 = area.top + area.height() / 3f
                val y2 = area.bottom - area.height() / 3f
                val path = Path().apply {
                    moveTo(x1, area.top); lineTo(x2, area.top); lineTo(x2, y1); lineTo(area.right, y1)
                    lineTo(area.right, y2); lineTo(x2, y2); lineTo(x2, area.bottom); lineTo(x1, area.bottom)
                    lineTo(x1, y2); lineTo(area.left, y2); lineTo(area.left, y1); lineTo(x1, y1); close()
                }
                shape({ canvas.drawPath(path, it) }, { canvas.drawPath(path, it) })
            }
            ShapeKind.DOUBLE_ARROW -> {
                val y = area.centerY()
                if (hasStroke) {
                    canvas.drawLine(area.left, y, area.right, y, line)
                    canvas.drawLine(area.right - head, y - head, area.right, y, line)
                    canvas.drawLine(area.right - head, y + head, area.right, y, line)
                    canvas.drawLine(area.left + head, y - head, area.left, y, line)
                    canvas.drawLine(area.left + head, y + head, area.left, y, line)
                }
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
