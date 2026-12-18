package com.amaranto.core.model.text

import kotlin.test.Test
import kotlin.test.assertEquals

class EquationsTest {
    @Test
    fun potenciasYSubindices() {
        assertEquals("x² + y³", Equations.format("x^2 + y^3"))
        assertEquals("H₂O", Equations.format("H_2O"))
        assertEquals("10⁻³", Equations.format("10^-3"))
        assertEquals("eⁿ⁺¹", Equations.format("e^(n+1)"))
    }

    @Test
    fun palabrasYSignos() {
        assertEquals("π ≤ √(16)", Equations.format("pi <= sqrt(16)"))
        assertEquals("α ≠ β", Equations.format("alfa != beta"))
    }

    @Test
    fun fraccionesComunes() {
        assertEquals("½ + ¾", Equations.format("1/2 + 3/4"))
        assertEquals("7/9", Equations.format("7/9"))
        assertEquals("30°", Equations.format("30grados"))
    }

    @Test
    fun loQueNoTieneSignoSeQuedaIgual() {
        assertEquals("x^(abc)", Equations.format("x^(abc)"))
        assertEquals("pico", Equations.format("pico"))
    }
}
