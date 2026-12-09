package com.amaranto.core.engine

import com.amaranto.core.engine.insert.linkUnderCaret
import com.amaranto.core.model.link.Hyperlinks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinkCommandsTest {

    @Test
    fun `se normalizan las direcciones y se rechazan las inseguras`() {
        assertEquals("https://ejemplo.com", Hyperlinks.normalize(" ejemplo.com "))
        assertEquals("https://a.org/x?y=1", Hyperlinks.normalize("https://a.org/x?y=1"))
        assertEquals("mailto:ana@ejemplo.com", Hyperlinks.normalize("ana@ejemplo.com"))
        assertEquals("tel:+5255123", Hyperlinks.normalize("tel:+5255123"))
        assertNull(Hyperlinks.normalize("javascript:alert(1)"))
        assertNull(Hyperlinks.normalize("file:///etc/passwd"))
        assertNull(Hyperlinks.normalize("dos palabras"))
        assertNull(Hyperlinks.normalize(""))
        assertNull(Hyperlinks.normalize("https:"))
    }

    @Test
    fun `un texto seleccionado se convierte en enlace`() {
        val editor = editor("Mira la web ahora")
        editor.select(0, 5, 11)
        assertTrue(editor.run("insertar.enlace", "ejemplo.com"))
        assertEquals("Mira la web ahora", editor.paragraph(0).text)
        editor.select(0, 7)
        assertEquals("https://ejemplo.com", editor.state.linkUnderCaret)
        editor.select(0, 1)
        assertNull(editor.state.linkUnderCaret)
    }

    @Test
    fun `sin seleccion se escribe la direccion como enlace`() {
        val editor = editor("Ver ")
        editor.select(0, 4)
        editor.run("insertar.enlace", "ejemplo.com")
        assertEquals("Ver ejemplo.com", editor.paragraph(0).text)
        assertEquals("https://ejemplo.com", editor.state.linkUnderCaret)
    }

    @Test
    fun `una direccion no valida no cambia nada`() {
        val editor = editor("texto")
        editor.select(0, 0, 5)
        assertFalse(editor.run("insertar.enlace", "javascript:x"))
        assertEquals("texto", editor.paragraph(0).text)
    }

    @Test
    fun `quitar el enlace en el cursor lo quita entero`() {
        val editor = editor("Mira la web ahora")
        editor.select(0, 5, 11)
        editor.run("insertar.enlace", "ejemplo.com")
        editor.select(0, 8)
        assertTrue(editor.commandState("insertar.quitarEnlace").enabled)
        editor.execute("insertar.quitarEnlace")
        editor.select(0, 8)
        assertNull(editor.state.linkUnderCaret)
        assertFalse(editor.commandState("insertar.quitarEnlace").enabled)
    }

    @Test
    fun `el enlace sobrevive a copiar y pegar`() {
        val editor = editor("ab cd")
        editor.select(0, 0, 2)
        editor.run("insertar.enlace", "ejemplo.com")
        editor.select(0, 0, 2)
        editor.execute("edicion.copiar")
        editor.select(0, 5)
        editor.execute("edicion.pegar")
        editor.select(0, 6)
        assertEquals("https://ejemplo.com", editor.state.linkUnderCaret)
    }
}
