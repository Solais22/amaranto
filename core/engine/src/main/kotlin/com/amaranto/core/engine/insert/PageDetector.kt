package com.amaranto.core.engine.insert

import com.amaranto.core.model.block.Crop

/**
 * Busca una hoja clara sobre un fondo más oscuro en una foto, para recortarle lo que sobra.
 * Trabaja con la luminosidad (0 a 255) de cada punto, de una copia reducida de la foto.
 */
object PageDetector {
    /** Lado mayor al que conviene reducir la foto antes de buscar. */
    const val WorkSize = 240

    private const val BrightShare = 0.75
    private const val RowShare = 0.4
    private const val Inset = 0.005f

    /** Lo que hay que recortar a la foto para quedarse con la hoja, o null si no se distingue. */
    fun find(lum: IntArray, width: Int, height: Int): Crop? {
        if (width < 8 || height < 8 || lum.size < width * height) return null
        val sorted = lum.copyOf(width * height).also { it.sort() }
        val threshold = sorted[(sorted.size * 9 / 10).coerceAtMost(sorted.size - 1)] * BrightShare
        val rows = IntArray(height)
        val cols = IntArray(width)
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (lum[y * width + x] >= threshold) {
                    rows[y]++
                    cols[x]++
                }
            }
        }
        val top = rows.indexOfFirst { it >= RowShare * width }
        val bottom = rows.indexOfLast { it >= RowShare * width }
        val left = cols.indexOfFirst { it >= RowShare * height }
        val right = cols.indexOfLast { it >= RowShare * height }
        if (top < 0 || left < 0 || bottom <= top || right <= left) return null
        val boxW = (right - left + 1).toFloat() / width
        val boxH = (bottom - top + 1).toFloat() / height
        // Si la hoja llena casi toda la foto no hay nada que quitar; si es diminuta, no es una hoja.
        if (boxW >= 0.96f && boxH >= 0.96f) return null
        if (boxW * boxH < 0.2f) return null
        val crop = Crop(
            (left.toFloat() / width + Inset).coerceAtMost(0.45f),
            (top.toFloat() / height + Inset).coerceAtMost(0.45f),
            ((width - 1 - right).toFloat() / width + Inset).coerceAtMost(0.45f),
            ((height - 1 - bottom).toFloat() / height + Inset).coerceAtMost(0.45f),
        )
        return crop
    }
}
