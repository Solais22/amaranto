package com.amaranto.feature.editor.canvas

import com.amaranto.core.designsystem.motion.RubberBand
import com.amaranto.core.model.style.Alignment

/**
 * Las cuentas del arrastre de objetos, sin nada de pantalla: así se pueden probar solas.
 * Todas las medidas van en las mismas unidades (las de maquetación o píxeles, pero no mezcladas).
 */
internal object ObjectDragMath {

    /** [value] llevado al recorrido permitido; si el máximo queda por debajo del mínimo, manda el mínimo. */
    fun inside(value: Float, min: Float, max: Float): Float = value.coerceIn(min, maxOf(min, max))

    /**
     * Donde se ve el contorno: igual que el dedo dentro del recorrido y, pasado el borde, estirado
     * con resistencia de banda elástica hasta un máximo de [reach] más allá de él.
     */
    fun stretch(value: Float, min: Float, max: Float, reach: Float): Float {
        val limit = inside(value, min, max)
        return limit + RubberBand.displacement(value - limit, reach)
    }

    /**
     * El lado en que queda una imagen soltada a [share] del ancho de la hoja (0 izquierda, 1 derecha):
     * en la franja de [band] de cada borde pasa a ese lado y en el centro queda sola entre párrafos.
     */
    fun sideFor(share: Float, band: Float): Alignment = when {
        share < band -> Alignment.START
        share > 1f - band -> Alignment.END
        else -> Alignment.CENTER
    }

    /** Qué parte de [size] cabe en [room]: 1 si cabe entera y 0 si no hay sitio (nunca negativo). */
    fun fitRatio(room: Float, size: Float): Float = if (size <= 0f) 1f else minOf(1f, maxOf(0f, room) / size)
}
