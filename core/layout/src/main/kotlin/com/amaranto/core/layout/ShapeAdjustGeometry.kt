package com.amaranto.core.layout

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeAdjust
import com.amaranto.core.model.block.ShapeKind
import com.amaranto.core.model.block.ShapePaint
import com.amaranto.core.model.block.ShapePoint
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dónde está el punto amarillo de una forma colocada en la hoja y qué ajuste da un dedo. Pasa de
 * las fracciones de [ShapeAdjust] a unidades de maquetación teniendo en cuenta el contorno, la
 * sombra y el giro de la figura, tal como la dibuja la pantalla: así el punto cae sobre la forma
 * aunque esté girada o lleve sombra.
 */
object ShapeAdjustGeometry {
    /** El cuadro de la forma ya girada: el centro, lo que mide sin girar y lo que se mete hacia dentro. */
    private class Frame(
        val centerX: Float,
        val centerY: Float,
        val width: Float,
        val height: Float,
        val inset: Float,
        val radians: Double,
    ) {
        val areaWidth: Float get() = width - 2f * inset
        val areaHeight: Float get() = height - 2f * inset
    }

    private fun frameOf(image: Image, bounds: LayoutRect, unit: Float): Frame? {
        val spec = image.shape ?: return null
        // Un cuarto de vuelta intercambia el ancho y el alto del hueco, igual que al dibujar.
        val turned = image.rotationDegrees == 90 || image.rotationDegrees == 270
        val width = if (turned) bounds.height else bounds.width
        val height = if (turned) bounds.width else bounds.height
        val inset = ShapePaint.inset(spec, unit)
        if (width - 2f * inset <= 0f || height - 2f * inset <= 0f) return null
        return Frame(
            (bounds.left + bounds.right) / 2f,
            (bounds.top + bounds.bottom) / 2f,
            width, height, inset,
            Math.toRadians(image.rotationDegrees.toDouble()),
        )
    }

    /** Si la forma de [image] tiene punto amarillo. */
    fun adjustable(image: Image): Boolean = image.shape?.let { ShapeAdjust.has(ShapeKind.named(it.kind)) } == true

    /**
     * El ajuste con que se dibuja [image]: el guardado o el de siempre. [unit] es lo que vale un
     * píxel de diseño de la figura en unidades de maquetación.
     */
    fun valueOf(image: Image, bounds: LayoutRect, unit: Float): Float? {
        val spec = image.shape ?: return null
        val frame = frameOf(image, bounds, unit) ?: return null
        return ShapeAdjust.effective(spec, frame.areaWidth, frame.areaHeight, unit)
    }

    /** Dónde está el punto de [image] con el ajuste [value], o null si la forma no se ajusta. */
    fun handle(image: Image, bounds: LayoutRect, unit: Float, value: Float): LayoutPoint? {
        val spec = image.shape ?: return null
        val frame = frameOf(image, bounds, unit) ?: return null
        val fraction: ShapePoint = ShapeAdjust.handle(ShapeKind.named(spec.kind), value, frame.areaWidth, frame.areaHeight) ?: return null
        // Sin girar y con el centro en el origen.
        val x = -frame.width / 2f + frame.inset + fraction.x * frame.areaWidth
        val y = -frame.height / 2f + frame.inset + fraction.y * frame.areaHeight
        val c = cos(frame.radians).toFloat()
        val s = sin(frame.radians).toFloat()
        return LayoutPoint(frame.centerX + x * c - y * s, frame.centerY + x * s + y * c)
    }

    /** El ajuste que corresponde a un dedo en ([px], [py]) sobre la forma de [image]. */
    fun valueAt(image: Image, bounds: LayoutRect, unit: Float, px: Float, py: Float): Float? {
        val spec = image.shape ?: return null
        val kind = ShapeKind.named(spec.kind)
        if (!ShapeAdjust.has(kind)) return null
        val frame = frameOf(image, bounds, unit) ?: return null
        // Se deshace el giro para medir sobre la forma derecha.
        val dx = px - frame.centerX
        val dy = py - frame.centerY
        val c = cos(frame.radians).toFloat()
        val s = sin(frame.radians).toFloat()
        val x = dx * c + dy * s
        val y = -dx * s + dy * c
        val fx = (x + frame.width / 2f - frame.inset) / frame.areaWidth
        val fy = (y + frame.height / 2f - frame.inset) / frame.areaHeight
        return ShapeAdjust.valueAt(kind, fx, fy, frame.areaWidth, frame.areaHeight)
    }
}
