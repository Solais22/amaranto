package com.amaranto.core.engine.insert

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image
import kotlin.math.roundToInt

/**
 * Cuentas de medidas de una imagen, todas en twips (567 twips son un centímetro). Devuelven la
 * forma nueva de la imagen, lista para el comando `imagen.deformar`, o null si la medida no cabe.
 */
object ImageMeasures {
    /** El lado más corto que se deja a una imagen: un cuarto de centímetro. */
    const val MinSide = 142

    /** Quita las medidas dadas de cada lado de lo que se ve de la imagen, sin estirarla. */
    fun trim(image: Image, left: Int, top: Int, right: Int, bottom: Int): CommandArgs.ImageShape? {
        if (image.shape != null) return null
        if (left < 0 || top < 0 || right < 0 || bottom < 0) return null
        val width = image.width - left - right
        val height = image.height - top - bottom
        if (width < MinSide || height < MinSide) return null
        val crop = image.crop
        val visibleW = 1f - crop.left - crop.right
        val visibleH = 1f - crop.top - crop.bottom
        val fullW = image.width / visibleW
        val fullH = image.height / visibleH
        val next = runCatching {
            Crop(
                crop.left + left / fullW,
                crop.top + top / fullH,
                crop.right + right / fullW,
                crop.bottom + bottom / fullH,
            )
        }.getOrNull() ?: return null
        return CommandArgs.ImageShape(width, height, next)
    }

    /** Recorta el centro de la imagen a la proporción [ratioW]:[ratioH], quitando lo mínimo. */
    fun toAspect(image: Image, ratioW: Int, ratioH: Int): CommandArgs.ImageShape? {
        if (ratioW <= 0 || ratioH <= 0) return null
        val targetWidth = (image.height.toLong() * ratioW / ratioH).toInt()
        return if (targetWidth <= image.width) {
            val cut = image.width - targetWidth
            trim(image, cut / 2, 0, cut - cut / 2, 0)
        } else {
            val targetHeight = (image.width.toLong() * ratioH / ratioW).toInt()
            val cut = image.height - targetHeight
            trim(image, 0, cut / 2, 0, cut - cut / 2)
        }
    }

    /** Deja la imagen a un ancho dado, con la altura que le toque para no deformarla. */
    fun fitWidth(image: Image, width: Int): CommandArgs.ImageShape? {
        if (image.shape != null && width < MinSide) return null
        val height = (image.height.toLong() * width / image.width).toInt()
        return resize(image, width, height)
    }

    /** Llena un tamaño exacto, como el de una foto impresa: recorta el centro y la ajusta. */
    fun fill(image: Image, width: Int, height: Int): CommandArgs.ImageShape? {
        if (width < MinSide || height < MinSide) return null
        if (image.shape != null) return resize(image, width, height)
        val cut = toAspect(image, width, height) ?: return null
        return CommandArgs.ImageShape(width, height, cut.crop)
    }

    /** Deja de la imagen entera solo lo que marcan las [crop] fracciones, a la misma escala. */
    fun cropTo(image: Image, crop: Crop): CommandArgs.ImageShape? {
        val whole = uncrop(image) ?: return null
        val width = (whole.width * (1f - crop.left - crop.right)).roundToInt()
        val height = (whole.height * (1f - crop.top - crop.bottom)).roundToInt()
        if (width < MinSide || height < MinSide) return null
        return CommandArgs.ImageShape(width, height, crop)
    }

    /** Quita el recorte y devuelve la imagen entera con la misma escala que tenía. */
    fun uncrop(image: Image): CommandArgs.ImageShape? {
        if (image.shape != null) return null
        val crop = image.crop
        val visibleW = 1f - crop.left - crop.right
        val visibleH = 1f - crop.top - crop.bottom
        return CommandArgs.ImageShape(
            (image.width / visibleW).roundToInt(),
            (image.height / visibleH).roundToInt(),
            Crop(),
        )
    }

    /** Pone la imagen a un tamaño exacto, estirándola si hace falta y conservando el recorte. */
    fun resize(image: Image, width: Int, height: Int): CommandArgs.ImageShape? =
        if (width < MinSide || height < MinSide) null else CommandArgs.ImageShape(width, height, image.crop)
}
