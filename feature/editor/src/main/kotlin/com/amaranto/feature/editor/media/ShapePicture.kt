package com.amaranto.feature.editor.media

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.amaranto.core.model.block.ShapeAdjust
import com.amaranto.core.model.block.ShapeDash
import com.amaranto.core.model.block.ShapeGeometry
import com.amaranto.core.model.block.ShapeKind
import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePaint
import com.amaranto.core.model.block.ShapePath
import com.amaranto.core.model.block.ShapeSpec
import java.io.ByteArrayOutputStream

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
    private const val MaxSide = 1600
    /** Un píxel de diseño mide 7,5 twips (ver ShapeUnit): igual en pantalla, en PDF y en la imagen. */
    private const val DesignTwips = 7.5f

    /** Medidas de la imagen en píxeles, con las proporciones con que nace la forma. */
    fun sizeOf(kind: ShapeKind): PixelSize =
        PixelSize(Width, maxOf(MinHeight, (Width * kind.form.heightCm / kind.form.widthCm).toInt()))

    private const val MinHeight = 80

    /** Los bytes PNG de la forma descrita por [spec]: contorno, relleno (o transparente) y grosor. */
    fun render(spec: ShapeSpec): ByteArray {
        val kind = ShapeKind.named(spec.kind)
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
        val outline = spec.outline
        if (outline != null) {
            drawFree(canvas, spec, outline, bounds, unit)
            drawLabel(canvas, spec, bounds, unit)
            return
        }
        if (!spec.shadow) {
            drawBody(canvas, spec, bounds, unit, blur = 0f)
            drawLabel(canvas, spec, bounds, unit)
            return
        }
        // La sombra cae abajo a la derecha: se deja sitio para ella y se dibuja la forma en gris y desenfocada.
        val box = RectF(bounds).apply { inset(ShadowReach * unit, ShadowReach * unit) }
        val gray = spec.copy(
            stroke = ShadowColor, fill = spec.fill?.let { ShadowColor }, fillEnd = null,
            dash = ShapeDash.SOLID, shadow = false, label = "",
        )
        canvas.save()
        canvas.translate(ShadowOffset * unit, ShadowOffset * unit)
        drawBody(canvas, gray, box, unit, blur = ShadowBlur * unit)
        canvas.restore()
        drawBody(canvas, spec.copy(shadow = false), box, unit, blur = 0f)
        drawLabel(canvas, spec, box, unit)
    }

    /** Una forma libre de Word: sus trazos llenan todo el cuadro, con relleno liso y contorno si lo trae. */
    private fun drawFree(canvas: Canvas, spec: ShapeSpec, outline: String, bounds: RectF, unit: Float) {
        val body = Path().apply { fillType = Path.FillType.WINDING }
        for (path in ShapeOutline.decode(outline, bounds.width(), bounds.height())) addTo(body, path, bounds)
        spec.fill?.let { color ->
            canvas.drawPath(body, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL })
        }
        if (spec.strokeWidth > 0) {
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.stroke
                style = Paint.Style.STROKE
                strokeWidth = spec.strokeWidth * unit
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(body, line)
        }
    }

    private const val ShadowReach = ShapePaint.ShadowReach
    private const val ShadowOffset = 6f
    private const val ShadowBlur = 8f
    private const val ShadowColor = 0x59000000

    /** El texto de la forma, centrado en su cuadro interior y con la letra más grande que quepa. */
    private fun drawLabel(canvas: Canvas, spec: ShapeSpec, bounds: RectF, unit: Float) {
        val kind = ShapeKind.named(spec.kind)
        if (spec.label.isBlank() || kind.isLine) return
        val chosen = spec.labelSize
        if (chosen != null) {
            drawSizedLabel(canvas, spec, bounds, chosen, LabelPixelsPerHalfPoint * unit)
            return
        }
        val inset = (maxOf(spec.strokeWidth / 2f, 2f) + 2f) * unit
        val area = RectF(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
        val fractions = ShapePaint.textBox(kind)
        val left = area.left + area.width() * fractions[0]
        val top = area.top + area.height() * fractions[1]
        val width = area.width() * (fractions[2] - fractions[0])
        val height = area.height() * (fractions[3] - fractions[1])
        if (width < 1f || height < 1f) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ShapePaint.labelColor(spec) }
        val smallest = MinLabelSize * unit
        var size = maxOf(smallest, minOf(height, ShapePaint.fitTextSize(spec.label, width, height, smallest) * 2f))
        var layout: StaticLayout
        while (true) {
            paint.textSize = size
            layout = StaticLayout.Builder.obtain(spec.label, 0, spec.label.length, paint, width.toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            val widest = (0 until layout.lineCount).maxOf { layout.getLineWidth(it) }
            if ((layout.height <= height && widest <= width + 0.5f) || size <= smallest) break
            size = maxOf(smallest, size * LabelShrink)
        }
        canvas.save()
        canvas.clipRect(left, top, left + width, top + height)
        canvas.translate(left, top + maxOf(0f, (height - layout.height) / 2f))
        layout.draw(canvas)
        canvas.restore()
    }

    /**
     * Texto con el tamaño del documento: como en Word, no se encoge, no se recorta ni se parte.
     * En un cuadro sin relleno los renglones se reparten a lo alto, así cada uno cae donde Word lo
     * pone (por ejemplo, un nombre en cada píldora de un dibujo de fondo).
     */
    private fun drawSizedLabel(canvas: Canvas, spec: ShapeSpec, bounds: RectF, halfPoints: Int, scale: Float) {
        if (bounds.width() < 1f || halfPoints * scale <= 0f) return
        val lines = spec.label.split('\n').mapIndexed { number, line ->
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ShapePaint.labelColor(spec)
                textSize = (spec.lineSizes.getOrNull(number) ?: halfPoints) * scale
            }
            // Nunca se parte: si la letra del teléfono es más ancha que el cuadro, sobresale.
            val width = maxOf(bounds.width(), Layout.getDesiredWidth(line, paint)).toInt() + 1
            StaticLayout.Builder.obtain(line, 0, line.length, paint, width)
                .setAlignment(if (spec.labelStart) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
                .build()
        }
        val total = lines.sumOf { it.height }
        val spread = spec.fill == null && lines.size > 1
        val gap = if (spread) maxOf(0f, (bounds.height() - total) / (lines.size - 1)) else 0f
        var top = if (spread && total <= bounds.height()) bounds.top else bounds.centerY() - total / 2f
        for (layout in lines) {
            val left = if (spec.labelStart) bounds.left else bounds.centerX() - layout.width / 2f
            canvas.save()
            canvas.translate(left, top)
            layout.draw(canvas)
            canvas.restore()
            top += layout.height + gap
        }
    }

    /** Medio punto son 10 twips. */
    private const val LabelPixelsPerHalfPoint = 10f / DesignTwips
    private const val MinLabelSize = 10f
    private const val LabelShrink = 0.9f

    private fun drawBody(canvas: Canvas, spec: ShapeSpec, bounds: RectF, unit: Float, blur: Float) {
        val kind = ShapeKind.named(spec.kind)
        val width = spec.strokeWidth * unit
        val inset = (maxOf(spec.strokeWidth / 2f, 2f) + 2f) * unit
        val area = RectF(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
        if (area.width() <= 0f || area.height() <= 0f) return
        val round = ShapeAdjust.LegacyRound * unit
        val head = 70f * unit
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.stroke
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        if (blur > 0f) line.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        // Un trazo discontinuo: los guiones miden tres veces el grosor; los puntos son redondos y pegados.
        when (spec.dash) {
            ShapeDash.SOLID -> Unit
            ShapeDash.DASHED -> line.pathEffect = DashPathEffect(floatArrayOf(3f * width.coerceAtLeast(unit), 2f * width.coerceAtLeast(unit)), 0f)
            ShapeDash.DOTTED -> line.pathEffect = DashPathEffect(floatArrayOf(0.01f, 2f * width.coerceAtLeast(unit)), 0f)
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.fill ?: 0
            style = Paint.Style.FILL
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            val colors = spec.gradientColors
            if (colors.size >= 2) shader = gradientShader(spec, colors.toIntArray(), area)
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
                // Con el punto amarillo la esquina es una fracción del lado corto; sin él, la de siempre.
                // Las esquinas nunca pasan de la mitad del lado más corto.
                val wanted = spec.adjust?.let { it * minOf(area.width(), area.height()) } ?: round
                val radius = minOf(wanted, area.width() / 2f, area.height() / 2f)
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
            ShapeKind.STAR -> polygon(canvas, area, 10, -90.0, spec.adjust?.let { ShapeAdjust.clamp(kind, it) } ?: StarInner, ::shape)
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
            else -> drawOutline(canvas, kind, area, head, spec.adjust, hasFill, hasStroke, fill, line)
        }
    }

    /**
     * El degradado de [spec] sobre [area]: lineal en la dirección de su ángulo, o radial del centro
     * hacia fuera (aplastado para llegar justo a los cuatro bordes). Los colores van a partes iguales.
     */
    private fun gradientShader(spec: ShapeSpec, colors: IntArray, area: RectF): Shader {
        if (!spec.radial) {
            val g = ShapePaint.gradientLine(spec.gradientAngle, area.width(), area.height())
            return LinearGradient(
                area.left + g[0], area.top + g[1], area.left + g[2], area.top + g[3],
                colors, null, Shader.TileMode.CLAMP,
            )
        }
        val shader = RadialGradient(area.centerX(), area.centerY(), area.width() / 2f, colors, null, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(
            Matrix().apply { setScale(1f, ShapePaint.radialScaleY(area.width(), area.height()), area.centerX(), area.centerY()) },
        )
        return shader
    }

    /**
     * Dibuja una forma de la galería a partir de su silueta: los cuerpos cerrados se rellenan juntos
     * con la regla par-impar (un marco queda hueco) y todos los trazos llevan contorno.
     */
    private fun drawOutline(
        canvas: Canvas, kind: ShapeKind, area: RectF, head: Float, adjust: Float?,
        hasFill: Boolean, hasStroke: Boolean, fill: Paint, line: Paint,
    ) {
        val paths = ShapeGeometry.outline(kind, area.width(), area.height(), head, adjust)
        val body = Path().apply { fillType = Path.FillType.EVEN_ODD }
        for (path in paths) if (path.isBody) addTo(body, path, area)
        if (hasFill) canvas.drawPath(body, fill)
        if (!hasStroke) return
        canvas.drawPath(body, line)
        for (path in paths) {
            if (path.isBody) continue
            canvas.drawPath(Path().also { addTo(it, path, area) }, line)
        }
    }

    private fun addTo(target: Path, path: ShapePath, area: RectF) {
        path.points.forEachIndexed { index, point ->
            val x = area.left + point.x
            val y = area.top + point.y
            if (index == 0) target.moveTo(x, y) else target.lineTo(x, y)
        }
        if (path.closed) target.close()
    }
}
