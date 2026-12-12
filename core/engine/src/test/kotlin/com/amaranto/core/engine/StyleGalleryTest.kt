package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.StyleCatalog
import com.amaranto.core.model.style.StyleNames
import com.amaranto.core.model.style.StyleType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StyleGalleryTest {
    private fun Editor.paragraph(index: Int = 0) = document.blocks[index] as Paragraph

    @Test
    fun `un estilo del catalogo se anade al documento al aplicarlo`() {
        val editor = editor("hola mundo")
        assertNull(editor.document.styles["Cita"])
        assertTrue(editor.execute("estilo.aplicar", CommandArgs.Text("Cita")))
        assertNotNull(editor.document.styles["Cita"])
        assertEquals("Cita", editor.paragraph().styleId)
    }

    @Test
    fun `un estilo de caracter del catalogo marca solo la seleccion`() {
        val editor = editor("hola mundo")
        editor.select(0, 5, 10)
        assertTrue(editor.execute("estilo.aplicar", CommandArgs.Text("Enfasis")))
        val runs = editor.paragraph().runs
        assertEquals(listOf("hola ", "mundo"), runs.map { it.text })
        assertEquals(listOf(null, "Enfasis"), runs.map { it.styleId })
        assertEquals(StyleType.CHARACTER, editor.document.styles["Enfasis"]?.type)
    }

    @Test
    fun `un id desconocido no hace nada`() {
        val editor = editor("hola")
        assertFalse(editor.execute("estilo.aplicar", CommandArgs.Text("NoExiste")))
    }

    @Test
    fun `quitar el estilo de caracter deja el texto sin estilo`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        editor.execute("estilo.aplicar", CommandArgs.Text("Codigo"))
        assertTrue(editor.execute("estilo.quitarCaracter"))
        assertTrue(editor.paragraph().runs.all { it.styleId == null })
        assertFalse(editor.execute("estilo.quitarCaracter"))
    }

    @Test
    fun `crear un estilo de caracter desde la seleccion`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        editor.execute("formato.negrita")
        assertTrue(editor.execute("estilo.crearDeCaracter", CommandArgs.Text("  Mi   énfasis ")))
        val style = editor.document.styles["MiEnfasis"]
        assertNotNull(style)
        assertEquals("Mi énfasis", style.name)
        assertEquals(true, style.charFormat.bold)
        val first = editor.paragraph().runs.first()
        assertEquals("MiEnfasis", first.styleId)
        assertEquals(CharFormat(), first.format)
    }

    @Test
    fun `sin formato directo no hay estilo que crear`() {
        val editor = editor("hola")
        editor.select(0, 0, 4)
        assertFalse(editor.execute("estilo.crearDeCaracter", CommandArgs.Text("Nada")))
        assertFalse(editor.execute("estilo.crearDeCaracter", CommandArgs.Text("   ")))
    }

    @Test
    fun `crear un estilo de parrafo desde el parrafo`() {
        val editor = editor("uno", "dos")
        editor.select(0, 1)
        editor.execute("parrafo.centrar")
        assertTrue(editor.execute("estilo.crearDeParrafo", CommandArgs.Text("Centrado mío")))
        val style = editor.document.styles["CentradoMio"]
        assertNotNull(style)
        assertEquals(com.amaranto.core.model.style.Alignment.CENTER, style.paragraphProperties.alignment)
        assertEquals("CentradoMio", editor.paragraph(0).styleId)
        assertEquals("Normal", editor.paragraph(1).styleId)
        assertNull(editor.paragraph(0).properties.alignment)
    }

    @Test
    fun `actualizar un estilo con el formato actual`() {
        val editor = editor("hola")
        editor.select(0, 0, 4)
        editor.execute("estilo.aplicar", CommandArgs.Text("Enfasis"))
        editor.execute("formato.negrita")
        assertTrue(editor.execute("estilo.redefinir", CommandArgs.Text("Enfasis")))
        val format = editor.document.styles["Enfasis"]!!.charFormat
        assertEquals(true, format.bold)
        assertEquals(true, format.italic)
    }

    @Test
    fun `los ids salen del nombre sin acentos y sin repetirse`() {
        assertEquals("MiTitulo", StyleNames.idFor("Mi título", emptySet()))
        assertEquals("MiTitulo2", StyleNames.idFor("Mi título", setOf("MiTitulo")))
        assertEquals("MiTitulo3", StyleNames.idFor("mi titulo", setOf("MiTitulo", "MiTitulo2")))
        assertEquals("Estilo", StyleNames.idFor("¿?", emptySet()))
        assertEquals("a b", StyleNames.clean("  a   b "))
        assertNull(StyleNames.clean("   "))
    }

    @Test
    fun `el catalogo tiene ids unicos y estilos de ambos tipos`() {
        assertEquals(StyleCatalog.all.size, StyleCatalog.all.map { it.id }.toSet().size)
        assertTrue(StyleCatalog.paragraph.all { it.type == StyleType.PARAGRAPH })
        assertTrue(StyleCatalog.character.all { it.type == StyleType.CHARACTER })
    }
}

class StyleAvailabilityTest {
    @Test
    fun `la galeria une los estilos del documento con los del catalogo que faltan`() {
        val sheet = com.amaranto.core.model.style.StyleSheet.builtIn()
        val paragraphs = StyleCatalog.available(sheet, StyleType.PARAGRAPH).map { it.id }
        assertEquals(listOf("Normal", "Title", "Subtitle", "Heading1", "Heading2", "Heading3"), paragraphs.take(6))
        assertTrue("Cita" in paragraphs)
        val withCita = sheet.put(StyleCatalog.find("Cita")!!)
        val again = StyleCatalog.available(withCita, StyleType.PARAGRAPH).map { it.id }
        assertEquals(1, again.count { it == "Cita" })
        assertTrue(StyleCatalog.available(sheet, StyleType.CHARACTER).map { it.id }.containsAll(listOf("Enfasis", "Codigo")))
    }
}
