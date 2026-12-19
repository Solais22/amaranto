package com.amaranto.core.engine

import com.amaranto.core.model.merge.MergeFields
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MergeCommandsTest {
    @Test
    fun `el campo se escribe en el cursor y el cursor queda despues`() {
        val editor = editor("Estimado ,")
        editor.select(0, 9)
        assertTrue(editor.run("correspondencia.insertarCampo", "Nombre"))
        assertEquals("Estimado «Nombre»,", editor.paragraph(0).text)
        editor.run("correspondencia.insertarCampo", "Ciudad")
        assertEquals("Estimado «Nombre»«Ciudad»,", editor.paragraph(0).text)
        assertEquals(listOf("Nombre", "Ciudad"), MergeFields.names(editor.state.document))
    }

    @Test
    fun `los signos reservados se quitan del nombre y un nombre vacio no hace nada`() {
        val editor = editor("x")
        editor.select(0, 1)
        assertTrue(editor.run("correspondencia.insertarCampo", " Código: postal| "))
        assertEquals("x«Código postal»", editor.paragraph(0).text)
        assertFalse(editor.run("correspondencia.insertarCampo", " :| "))
    }
}
