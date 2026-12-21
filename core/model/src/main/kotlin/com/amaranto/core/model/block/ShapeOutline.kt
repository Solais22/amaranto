package com.amaranto.core.model.block

import java.util.Locale

/**
 * Siluetas libres de las formas que vienen de un documento de Word (banners, píldoras…). Se guardan
 * como texto: trazos separados por `|`, puntos separados por espacio y cada punto como `x,y` entre
 * 0 y 1, de modo que la forma se estira a cualquier tamaño sin perder su dibujo.
 */
object ShapeOutline {
    const val Kind = "CUSTOM"
    const val MediaId = "forma-libre"
    const val MaxLength = 6000
    private const val MaxPoints = 1500

    /** Los trazos normalizados (0..1) hechos texto; null si no hay ninguno o no caben. */
    fun encode(paths: List<List<ShapePoint>>): String? {
        val usable = paths.filter { it.size >= 3 }
        if (usable.isEmpty() || usable.sumOf { it.size } > MaxPoints) return null
        val text = usable.joinToString("|") { path ->
            path.joinToString(" ") { point -> "%.3f,%.3f".format(Locale.ROOT, point.x.coerceIn(0f, 1f), point.y.coerceIn(0f, 1f)) }
        }
        return text.takeIf { it.length <= MaxLength }
    }

    /** Los trazos de [text] a un cuadro de [width] × [height]. Un texto dañado da menos trazos, no un error. */
    fun decode(text: String, width: Float, height: Float): List<ShapePath> =
        text.split('|').mapNotNull { part ->
            val points = part.trim().split(' ').mapNotNull { pair ->
                val x = pair.substringBefore(',').toFloatOrNull()
                val y = pair.substringAfter(',', "").toFloatOrNull()
                if (x == null || y == null || !x.isFinite() || !y.isFinite()) null
                else ShapePoint(x.coerceIn(0f, 1f) * width, y.coerceIn(0f, 1f) * height)
            }
            if (points.size < 3) null else ShapePath(points, closed = true)
        }
}
