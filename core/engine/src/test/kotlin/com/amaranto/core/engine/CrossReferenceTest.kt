package com.amaranto.core.engine

import com.amaranto.core.model.references.CrossReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CrossReferenceTest {

    private fun conLeyenda(): Editor {
        val editor = editor("Introducción", "texto uno", "Dibujo", "cierre")
        editor.select(0, 0)
        editor.run("estilo.aplicar", "Heading1")
        editor.select(2, 0)
        editor.run("referencias.leyenda", "Figura")
        return editor
    }

    @Test
    fun `los destinos son los titulos y las leyendas`() {
        val editor = conLeyenda()
        val destinos = CrossReference.targets(editor.document)
        assertEquals(listOf("Introducción", "Figura 1"), destinos.map { it.label })
    }

    @Test
    fun `citar una leyenda inserta su texto con enlace al destino`() {
        val editor = conLeyenda()
        val leyenda = CrossReference.targets(editor.document).last().block
        editor.select(editor.texts.lastIndex, 0)
        assertTrue(editor.execute("referencias.referenciaCruzada", com.amaranto.core.engine.command.CommandArgs.Text("$leyenda\t")))
        assertEquals("Figura 1cierre", editor.texts.last())
        val enlace = editor.paragraph(editor.texts.lastIndex).runs.first().annotations.link
        assertNotNull(enlace)
    }

    @Test
    fun `citar la pagina inserta pagina y el numero`() {
        val editor = conLeyenda()
        editor.select(editor.texts.lastIndex, 0)
        assertTrue(editor.execute("referencias.referenciaCruzada", com.amaranto.core.engine.command.CommandArgs.Text("0\t4")))
        assertEquals("página 4cierre", editor.texts.last())
    }

    @Test
    fun `al renumerar las leyendas la referencia se pone al dia`() {
        val editor = conLeyenda()
        val leyenda = CrossReference.targets(editor.document).last().block
        editor.select(editor.texts.lastIndex, 0)
        editor.execute("referencias.referenciaCruzada", com.amaranto.core.engine.command.CommandArgs.Text("$leyenda\t"))
        // Otra figura antes de la primera: la primera pasa a ser la 2.
        editor.select(1, 0)
        editor.run("referencias.leyenda", "Figura")
        assertTrue(editor.texts.last().startsWith("Figura 2"), editor.texts.last())
    }

    @Test
    fun `un destino que no existe o una pagina mala no hacen nada`() {
        val editor = conLeyenda()
        editor.select(editor.texts.lastIndex, 0)
        assertFalse(editor.execute("referencias.referenciaCruzada", com.amaranto.core.engine.command.CommandArgs.Text("1\t")))
        assertFalse(editor.execute("referencias.referenciaCruzada", com.amaranto.core.engine.command.CommandArgs.Text("0\t0")))
        assertFalse(editor.execute("referencias.referenciaCruzada", com.amaranto.core.engine.command.CommandArgs.Text("x\t")))
    }
}
