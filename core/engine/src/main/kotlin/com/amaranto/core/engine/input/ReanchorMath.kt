package com.amaranto.core.engine.input

/**
 * Cuentas de índices al volver a anclar una imagen: el documento de vista previa es el original
 * con la imagen quitada de [from] y puesta en [dest]. Sirven para saber, desde lo que se ve en
 * pantalla, a qué bloque del documento original corresponde cada cosa.
 */
object ReanchorMath {
    /** El índice que tenía en el documento original el bloque [preview] de la vista previa. */
    fun originalIndex(preview: Int, from: Int, dest: Int): Int {
        if (preview == dest) return from
        // Sin la imagen, los bloques que le seguían bajan un lugar.
        val without = if (preview > dest) preview - 1 else preview
        return if (without >= from) without + 1 else without
    }

    /** El lugar final de la imagen para dejarla justo antes del bloque original [target]. */
    fun destinationBefore(target: Int, from: Int): Int = if (target > from) target - 1 else target
}
