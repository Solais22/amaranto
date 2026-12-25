package com.amaranto.core.model

import com.amaranto.core.model.style.ColorTheme
import com.amaranto.core.model.style.StyleSet
import org.junit.Test
import kotlin.test.assertEquals

/** Las muestras de color de la cinta solo sirven si cada opción tiene el suyo. */
class MuestrasDeColorTest {
    @Test
    fun `cada tema de color tiene un acento propio`() {
        val acentos = ColorTheme.entries.map { it.accent }
        assertEquals(acentos.size, acentos.toSet().size)
    }

    @Test
    fun `los juegos de estilos distinguibles tienen color de titulos propio`() {
        // Clásico y Académico son casi negros a propósito; el resto debe distinguirse.
        val colores = StyleSet.entries.filter { it != StyleSet.ACADEMIC }.map { it.headingColor }
        assertEquals(colores.size, colores.toSet().size)
    }
}
