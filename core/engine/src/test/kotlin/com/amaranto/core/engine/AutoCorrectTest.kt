package com.amaranto.core.engine

import com.amaranto.core.engine.input.AutoCorrect
import com.amaranto.core.engine.input.AutoCorrectLanguage
import com.amaranto.core.engine.input.SmartReplacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AutoCorrectTest {
    private val es = AutoCorrectLanguage.SPANISH
    private val en = AutoCorrectLanguage.ENGLISH

    @Test
    fun `corrige las erratas comunes al terminar la palabra`() {
        assertEquals(SmartReplacement(7, "también "), AutoCorrect.replacement("hoy tambien", " ", es))
        assertEquals(SmartReplacement(7, "también."), AutoCorrect.replacement("hoy tambien", ".", es))
        assertEquals(SmartReplacement(11, "información "), AutoCorrect.replacement("la informacion", " ", es))
        assertEquals(SmartReplacement(7, "versión "), AutoCorrect.replacement("la version", " ", es))
    }

    @Test
    fun `una oracion empieza con mayuscula salvo tras una abreviatura`() {
        assertEquals(SmartReplacement(4, "Hola "), AutoCorrect.replacement("hola", " ", es))
        assertEquals(SmartReplacement(4, "Como "), AutoCorrect.replacement("Hola. como", " ", es))
        assertEquals(SmartReplacement(4, "Como "), AutoCorrect.replacement("¿Si? como", " ", es))
        assertEquals(SmartReplacement(4, "Como "), AutoCorrect.replacement("Uno\ncomo", " ", es))
        assertNull(AutoCorrect.replacement("Vea etc. y", " ", es))
        assertNull(AutoCorrect.replacement("Es la 3. y", " ", es))
        assertNull(AutoCorrect.replacement("J. perez", ".", es))
    }

    @Test
    fun `una palabra con dos mayusculas iniciales pierde la segunda`() {
        assertEquals(SmartReplacement(4, "Todo "), AutoCorrect.replacement("Hola TOdo", " ", es))
        assertNull(AutoCorrect.replacement("Hola NASA", " ", es))
        assertNull(AutoCorrect.replacement("Hola PDFs", " ", es))
    }

    @Test
    fun `direcciones, usuarios y numeros se dejan como estan`() {
        assertNull(AutoCorrect.replacement("ver www.tambien", ".", es))
        assertNull(AutoCorrect.replacement("a@tambien", " ", es))
        assertNull(AutoCorrect.replacement("5tambien", " ", es))
        assertNull(AutoCorrect.replacement("#tambien", " ", es))
    }

    @Test
    fun `sin terminador o sin errata no se hace nada`() {
        assertNull(AutoCorrect.replacement("hoy tambien", "x", es))
        assertNull(AutoCorrect.replacement("Hola", " ", es))
        assertNull(AutoCorrect.replacement("Hola amigo", "ab", es))
        assertNull(AutoCorrect.replacement("hola ", " ", es))
    }

    @Test
    fun `respeta las mayusculas de la errata`() {
        assertEquals(SmartReplacement(7, "También "), AutoCorrect.replacement("Tambien", " ", es))
        assertNull(AutoCorrect.replacement("hoy TAMBIEN", " ", es))
    }

    @Test
    fun `el ingles usa sus propias reglas`() {
        assertEquals(SmartReplacement(3, "the "), AutoCorrect.replacement("i think teh", " ", en))
        assertEquals(SmartReplacement(4, "don't "), AutoCorrect.replacement("we dont", " ", en))
        assertEquals(SmartReplacement(1, "I "), AutoCorrect.replacement("i", " ", en))
        assertNull(AutoCorrect.replacement("hoy tambien", " ", en))
    }

    @Test
    fun `un teclado que entrega la palabra con su espacio tambien se corrige`() {
        assertEquals("también ", AutoCorrect.correctedText("hoy ", "tambien ", es))
        assertNull(AutoCorrect.correctedText("hoy tam", "bien ", es))
        assertNull(AutoCorrect.correctedText("hoy ", "tambien", es))
        assertNull(AutoCorrect.correctedText("hoy ", "ya ", es))
    }

    @Test
    fun `la sesion corrige al escribir solo si esta activada`() {
        val on = session("")
        on.autoCorrect = true
        for (c in "hoy tambien vengo. ademas no asi.") on.commitText(c.toString())
        assertEquals(listOf("Hoy también vengo. Además no así."), on.texts)

        val off = session("")
        for (c in "hoy tambien ") off.commitText(c.toString())
        assertEquals(listOf("hoy tambien "), off.texts)
    }

    @Test
    fun `la sesion corrige la palabra que el teclado estaba componiendo`() {
        val session = session("hoy ")
        session.autoCorrect = true
        session.cursorAt(0, 4)
        session.setComposingText("tambien")
        session.commitText("tambien ")
        assertEquals(listOf("hoy también "), session.texts)
    }
}
