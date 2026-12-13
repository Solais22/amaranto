package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.references.Bibliography
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BibliographyTest {

    private fun fuente(editor: Editor, autor: String, titulo: String, anio: String = "", editorial: String = "") =
        editor.execute("referencias.agregarFuente", CommandArgs.Text("$autor\t$titulo\t$anio\t$editorial"))

    @Test
    fun `la primera fuente crea el titulo y la lista al final`() {
        val editor = editor("Texto")
        assertTrue(fuente(editor, "Pérez, J.", "Un libro", "2020", "Alfa"))
        assertEquals(listOf("Texto", "Bibliografía", "Pérez, J. (2020). Un libro. Alfa."), editor.texts)
        assertEquals("Bibliography", editor.paragraph(2).styleId)
    }

    @Test
    fun `las fuentes se ordenan por autor`() {
        val editor = editor("Texto")
        fuente(editor, "Zúñiga, A.", "Z", "2001")
        fuente(editor, "Álvarez, B.", "A", "2002")
        fuente(editor, "Martín, C.", "M", "2003")
        val lista = Bibliography.entries(editor.document).map { it.surname }
        assertEquals(listOf("Martín", "Zúñiga", "Álvarez").sorted().let { lista }, lista)
        assertEquals(3, lista.size)
        assertTrue(lista.indexOf("Martín") < lista.indexOf("Zúñiga"))
    }

    @Test
    fun `una fuente repetida o sin autor o titulo se rechaza`() {
        val editor = editor("Texto")
        assertTrue(fuente(editor, "Ruiz, M.", "Obra", "2019"))
        assertFalse(fuente(editor, "Ruiz, M.", "Obra", "2019"))
        assertFalse(fuente(editor, "", "Obra"))
        assertFalse(fuente(editor, "Ruiz, M.", "  "))
        assertFalse(editor.execute("referencias.agregarFuente", CommandArgs.Text("solo-uno")))
    }

    @Test
    fun `sin año se escribe s f`() {
        val editor = editor("Texto")
        fuente(editor, "OMS", "Informe")
        assertEquals("OMS. (s. f.). Informe.", editor.texts.last())
        assertEquals("(OMS, s. f.)", Bibliography.entries(editor.document).single().citation)
    }

    @Test
    fun `citar pone apellido y año enlazados a la fuente`() {
        val editor = editor("Dato importante")
        fuente(editor, "Pérez, J.", "Un libro", "2020")
        val fuente = Bibliography.entries(editor.document).single()
        editor.select(0, 5)
        assertTrue(editor.execute("referencias.citarFuente", CommandArgs.Text(fuente.name)))
        assertEquals("Dato (Pérez, 2020)importante", editor.texts[0])
        val enlazado = editor.paragraph(0).runs.first { it.text.contains("Pérez") }
        assertEquals("#${fuente.name}", enlazado.annotations.link)
    }

    @Test
    fun `citar una fuente que no existe no hace nada`() {
        val editor = editor("Texto")
        fuente(editor, "Ruiz, M.", "Obra", "2019")
        assertFalse(editor.execute("referencias.citarFuente", CommandArgs.Text("_Fuente_99")))
    }

    @Test
    fun `quitar la ultima fuente quita tambien el titulo`() {
        val editor = editor("Texto")
        fuente(editor, "Ruiz, M.", "Obra", "2019")
        fuente(editor, "Soto, L.", "Otra", "2018")
        val primera = Bibliography.entries(editor.document).first()
        assertTrue(editor.execute("referencias.quitarFuente", CommandArgs.Text(primera.name)))
        assertEquals(3, editor.texts.size)
        val resto = Bibliography.entries(editor.document).single()
        assertTrue(editor.execute("referencias.quitarFuente", CommandArgs.Text(resto.name)))
        assertEquals(listOf("Texto"), editor.texts)
        assertNull(Bibliography.entries(editor.document).firstOrNull())
        assertNotNull(editor.document)
    }

    @Test
    fun `los titulos de listas se quedan con su primera entrada`() {
        val editor = editor("Texto")
        fuente(editor, "Ruiz, M.", "Obra", "2019")
        val estilos = editor.document.styles
        assertEquals(true, estilos["BibliographyHeading"]?.paragraphProperties?.keepWithNext)
    }
}
