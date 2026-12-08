package com.amaranto.core.layout

import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image

/** Los ocho puntos que se arrastran en una imagen: las esquinas cambian el tamaño (sin deformar una foto, libremente una figura), los lados estiran el ancho o el alto y, en modo recorte, recortan. */
enum class ImageGrip(val isCorner: Boolean) {
    TOP_LEFT(true), TOP(false), TOP_RIGHT(true), RIGHT(false),
    BOTTOM_RIGHT(true), BOTTOM(false), BOTTOM_LEFT(true), LEFT(false),
}

/** La imagen tal como queda tras un arrastre, en las medidas del modelo. */
data class ImageReshape(val width: Int, val height: Int, val crop: Crop)

/** Cuentas de los puntos de arrastre de una imagen, sin nada de pantalla. */
object ImageGeometry {
    /** Lo menos que puede medir una imagen al arrastrar, en unidades de maquetación (unos 4 mm). */
    private const val MinSide = 12f

    /** Lo más que se recorta de un lado a otro: queda al menos una décima parte de la imagen. */
    private const val MaxCrop = 0.9f

    /** Dónde está cada punto de arrastre; los lados solo aparecen si [cropAllowed]. */
    fun points(bounds: LayoutRect, cropAllowed: Boolean): List<Pair<ImageGrip, LayoutPoint>> {
        val midX = (bounds.left + bounds.right) / 2
        val midY = (bounds.top + bounds.bottom) / 2
        val all = listOf(
            ImageGrip.TOP_LEFT to LayoutPoint(bounds.left, bounds.top),
            ImageGrip.TOP to LayoutPoint(midX, bounds.top),
            ImageGrip.TOP_RIGHT to LayoutPoint(bounds.right, bounds.top),
            ImageGrip.RIGHT to LayoutPoint(bounds.right, midY),
            ImageGrip.BOTTOM_RIGHT to LayoutPoint(bounds.right, bounds.bottom),
            ImageGrip.BOTTOM to LayoutPoint(midX, bounds.bottom),
            ImageGrip.BOTTOM_LEFT to LayoutPoint(bounds.left, bounds.bottom),
            ImageGrip.LEFT to LayoutPoint(bounds.left, midY),
        )
        return all.filter { cropAllowed || it.first.isCorner }
    }

    /** El punto de arrastre más cercano a ([x], [y]) dentro de [reach], o null. Gana la esquina en un empate. */
    fun gripAt(bounds: LayoutRect, x: Float, y: Float, reach: Float, cropAllowed: Boolean): ImageGrip? =
        points(bounds, cropAllowed)
            .map { (grip, point) -> Triple(grip, kotlin.math.hypot(point.x - x, point.y - y), grip.isCorner) }
            .filter { it.second <= reach }
            .minWithOrNull(compareBy<Triple<ImageGrip, Float, Boolean>> { it.second }.thenBy { !it.third })
            ?.first

    /**
     * La imagen después de mover [grip] una distancia ([dx], [dy]) en unidades de maquetación.
     * Las esquinas de una foto escalan sin deformar (las de una figura son libres) y los lados estiran solo el ancho o solo el alto. Con
     * [cropMode] los lados recortan (solo fotos) y encogen el hueco para que lo que queda a la
     * vista no se estire. [maxWidth] es el ancho disponible.
     */
    fun reshape(
        image: Image,
        bounds: LayoutRect,
        grip: ImageGrip,
        dx: Float,
        dy: Float,
        maxWidth: Float,
        cropMode: Boolean = false,
    ): ImageReshape {
        val width = bounds.width
        val height = bounds.height
        // Las figuras nunca se recortan, y una foto solo en modo recorte: si no, el lado estira.
        if (!grip.isCorner && (image.shape != null || !cropMode)) return stretch(image, bounds, grip, dx, dy, maxWidth)
        if (!grip.isCorner) return crop(image, grip, if (grip == ImageGrip.LEFT) dx else -dx, if (grip == ImageGrip.TOP) dy else -dy, width, height)
        val growX = if (grip == ImageGrip.TOP_RIGHT || grip == ImageGrip.BOTTOM_RIGHT) dx else -dx
        val growY = if (grip == ImageGrip.BOTTOM_LEFT || grip == ImageGrip.BOTTOM_RIGHT) dy else -dy
        val maxScale = maxOf(1f, maxWidth / width)
        if (image.shape != null) {
            // Una figura se redimensiona libre desde la esquina: cada eje sigue al dedo por separado.
            val sx = ((width + growX) / width).coerceIn(MinSide / width, maxScale)
            val sy = ((height + growY) / height).coerceAtLeast(MinSide / height)
            return ImageReshape(
                width = maxOf(1, (image.width * sx).toInt()),
                height = maxOf(1, (image.height * sy).toInt()),
                crop = image.crop,
            )
        }
        // Una foto conserva su forma. La escala sigue la proyección del dedo sobre la diagonal, así
        // cambia de forma continua y no a saltos según qué eje se haya movido más.
        var scale = 1f + (growX * width + growY * height) / (width * width + height * height)
        scale = scale.coerceAtLeast(MinSide / minOf(width, height)).coerceAtMost(maxScale)
        return ImageReshape(
            width = maxOf(1, (image.width * scale).toInt()),
            height = maxOf(1, (image.height * scale).toInt()),
            crop = image.crop,
        )
    }

    /** Cambia solo el ancho (lados izquierdo y derecho) o solo el alto (arriba y abajo). */
    private fun stretch(image: Image, bounds: LayoutRect, grip: ImageGrip, dx: Float, dy: Float, maxWidth: Float): ImageReshape {
        val horizontal = grip == ImageGrip.LEFT || grip == ImageGrip.RIGHT
        if (horizontal) {
            val grow = if (grip == ImageGrip.RIGHT) dx else -dx
            val scale = ((bounds.width + grow) / bounds.width)
                .coerceAtLeast(MinSide / bounds.width).coerceAtMost(maxOf(1f, maxWidth / bounds.width))
            return ImageReshape(maxOf(1, (image.width * scale).toInt()), image.height, image.crop)
        }
        val grow = if (grip == ImageGrip.BOTTOM) dy else -dy
        val scale = ((bounds.height + grow) / bounds.height).coerceAtLeast(MinSide / bounds.height)
        return ImageReshape(image.width, maxOf(1, (image.height * scale).toInt()), image.crop)
    }

    /** El hueco que ocupará la imagen tras [reshape]; el punto opuesto al elegido se queda quieto. */
    fun resultingBounds(image: Image, bounds: LayoutRect, grip: ImageGrip, reshape: ImageReshape): LayoutRect {
        val width = bounds.width * reshape.width / image.width
        val height = bounds.height * reshape.height / image.height
        val left = when (grip) {
            ImageGrip.TOP_LEFT, ImageGrip.BOTTOM_LEFT, ImageGrip.LEFT -> bounds.right - width
            ImageGrip.TOP, ImageGrip.BOTTOM -> bounds.left
            else -> bounds.left
        }
        val top = when (grip) {
            ImageGrip.TOP_LEFT, ImageGrip.TOP_RIGHT, ImageGrip.TOP -> bounds.bottom - height
            else -> bounds.top
        }
        return LayoutRect(left, top, left + width, top + height)
    }

    /** [inwardX] e [inwardY] son lo que se mete el borde elegido (positivo, hacia dentro). */
    private fun crop(image: Image, grip: ImageGrip, inwardX: Float, inwardY: Float, width: Float, height: Float): ImageReshape {
        val crop = image.crop
        var left = crop.left
        var right = crop.right
        var top = crop.top
        var bottom = crop.bottom
        val visibleX = 1f - left - right
        val visibleY = 1f - top - bottom
        when (grip) {
            ImageGrip.LEFT -> left = (left + inwardX / width * visibleX).coerceIn(0f, MaxCrop - right)
            ImageGrip.RIGHT -> right = (right + inwardX / width * visibleX).coerceIn(0f, MaxCrop - left)
            ImageGrip.TOP -> top = (top + inwardY / height * visibleY).coerceIn(0f, MaxCrop - bottom)
            else -> bottom = (bottom + inwardY / height * visibleY).coerceIn(0f, MaxCrop - top)
        }
        val newWidth = image.width * (1f - left - right) / visibleX
        val newHeight = image.height * (1f - top - bottom) / visibleY
        return ImageReshape(maxOf(1, newWidth.toInt()), maxOf(1, newHeight.toInt()), Crop(left, top, right, bottom))
    }
}
