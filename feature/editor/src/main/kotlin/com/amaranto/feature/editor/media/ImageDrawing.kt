package com.amaranto.feature.editor.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.amaranto.core.layout.ImageFragment
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ImageTone

/** Un solo [Paint] para imágenes: suavizado al escalar. */
private val ImagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

/**
 * Dibuja [fragment] con su recorte y su giro dentro del hueco que le dio la maquetación. Un
 * cuarto de vuelta cambia el ancho por el alto, igual que al maquetar.
 */
fun Canvas.drawImageFragment(fragment: ImageFragment, bitmap: Bitmap?) {
    drawImageFragment(fragment, fragment.bounds, bitmap)
}

/** Twips de un píxel de pantalla; una figura nace con la mitad de esa medida por píxel de diseño. */
private const val TwipsPerDesignPixel = 15

/** Un píxel de diseño de una figura, en unidades de maquetación: lo que mide al insertarla. */
internal val ShapeUnit = com.amaranto.core.layout.LayoutUnits.fromTwips(TwipsPerDesignPixel) / 2f

/** Igual que [drawImageFragment], pero en [bounds]: así una figura se ve cambiar de tamaño en vivo. */
fun Canvas.drawImageFragment(fragment: ImageFragment, bounds: com.amaranto.core.layout.LayoutRect, bitmap: Bitmap?) {
    val image = fragment.image
    // Una figura nunca se recorta: así su marco se ve entero aunque se haya achicado antes.
    val crop = if (image.shape != null) com.amaranto.core.model.block.Crop() else image.crop
    val turned = image.rotationDegrees == 90 || image.rotationDegrees == 270
    val width = if (turned) bounds.bottom - bounds.top else bounds.right - bounds.left
    val height = if (turned) bounds.right - bounds.left else bounds.bottom - bounds.top
    val centerX = (bounds.left + bounds.right) / 2
    val centerY = (bounds.top + bounds.bottom) / 2
    save()
    translate(centerX, centerY)
    rotate(image.rotationDegrees.toFloat())
    val spec = image.shape
    if (spec != null) {
        // Vector al tamaño actual: el contorno no se estira ni se pixela al cambiar de medida.
        ShapePicture.draw(this, spec, RectF(-width / 2, -height / 2, width / 2, height / 2), ShapeUnit)
        restore()
        return
    }
    if (bitmap != null) {
        val source = Rect(
            (bitmap.width * crop.left).toInt(),
            (bitmap.height * crop.top).toInt(),
            (bitmap.width * (1f - crop.right)).toInt().coerceAtLeast(1),
            (bitmap.height * (1f - crop.bottom)).toInt().coerceAtLeast(1),
        )
        val target = RectF(-width / 2, -height / 2, width / 2, height / 2)
        // Una foto redonda se recorta en óvalo antes de pintarla.
        if (image.oval) clipPath(android.graphics.Path().apply { addOval(target, android.graphics.Path.Direction.CW) })
        drawBitmap(bitmap, source, target, paintFor(image))
    }
    restore()
}

/** El pincel normal, o uno con el brillo, el contraste y el estilo de color de [image]. */
private fun paintFor(image: Image): Paint {
    if (image.brightness == 0 && image.contrast == 0 && image.tone == ImageTone.NORMAL) return ImagePaint
    val matrix = ColorMatrix()
    when (image.tone) {
        ImageTone.NORMAL -> Unit
        ImageTone.GRAYSCALE -> matrix.setSaturation(0f)
        ImageTone.SEPIA -> matrix.set(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        ImageTone.INVERT -> matrix.set(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
    // Contraste: escala alrededor del gris medio; brillo: suma o resta luz.
    val scale = 1f + image.contrast / 100f
    val shift = 128f * (1f - scale) + image.brightness / 100f * 255f
    matrix.postConcat(
        ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, shift,
                0f, scale, 0f, 0f, shift,
                0f, 0f, scale, 0f, shift,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    return Paint(ImagePaint).apply { colorFilter = ColorMatrixColorFilter(matrix) }
}
