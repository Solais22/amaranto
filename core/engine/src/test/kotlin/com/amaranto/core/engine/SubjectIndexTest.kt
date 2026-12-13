package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.references.SubjectIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubjectIndexTest {

    private fun conMarcas(): Editor {
        val editor = editor("La energía solar crece", "Sin marcas aquí", "Otra Energía distinta", "Zorro y árbol")
        editor.select(0, 3, 10)
        editor.execute("referencias.marcarEntrada")
        editor.select(2, 5, 12)
        editor.execute("referencias.marcarEntrada")
        editor.select(3, 0, 5)
        editor.execute("referencias.marcarEntrada")
        editor.select(3, 8, 13)
        editor.execute("referencias.marcarEntrada")
        return editor
    }

    @Test
    fun `marcar guarda el texto elegido como termino`() {
        val editor = conMarcas()
        assertEquals(listOf("energía", "Energía", "Zorro", "árbol"), SubjectIndex.marks(editor.document).map { it.term })
    }

    @Test
    fun `el indice se ordena sin distinguir acentos ni mayusculas y junta terminos iguales`() {
        val editor = conMarcas()
        editor.select(1, 0)
        assertTrue(editor.execute("referencias.insertarIndiceAnalitico"))
        val titulo = editor.texts.indexOf("Índice analítico")
        assertEquals(listOf("Índice analítico", "árbol", "energía", "Zorro"), editor.texts.slice(titulo..titulo + 3))
        assertEquals("Index1", editor.paragraph(titulo + 1).styleId)
    }

    @Test
    fun `con paginas cada entrada lista las de todas sus marcas`() {
        val editor = conMarcas()
        editor.select(1, 0)
        editor.execute("referencias.insertarIndiceAnalitico", CommandArgs.PageList(listOf(1, 3, 2, 2)))
        val titulo = editor.texts.indexOf("Índice analítico")
        assertEquals(listOf("árbol\t2", "energía\t1, 3", "Zorro\t2"), editor.texts.slice(titulo + 1..titulo + 3))
        assertEquals(1, editor.paragraph(titulo + 1).properties.tabStops.size)
    }

    @Test
    fun `insertar de nuevo regenera sin duplicar y refleja marcas quitadas`() {
        val editor = conMarcas()
        editor.select(1, 0)
        editor.execute("referencias.insertarIndiceAnalitico")
        val antes = editor.texts.size
        editor.execute("referencias.insertarIndiceAnalitico")
        assertEquals(antes, editor.texts.size)
        editor.select(0, 5)
        assertTrue(editor.commandState("referencias.quitarEntrada").enabled)
        assertTrue(editor.execute("referencias.quitarEntrada"))
        editor.execute("referencias.insertarIndiceAnalitico")
        assertEquals(antes, editor.texts.size) // «Energía» sigue marcada
        assertEquals(3, SubjectIndex.marks(editor.document).size)
    }

    @Test
    fun `no se marca texto vacio, de varios parrafos o que ya es un marcador`() {
        val editor = editor("Un titulo", "otro texto")
        editor.execute("referencias.marcador", CommandArgs.Text("inicio"))
        editor.select(0, 0, 3)
        editor.run("referencias.marcador", "inicio")
        editor.select(0, 0, 3)
        assertFalse(editor.execute("referencias.marcarEntrada"))
        editor.select(at(0, 0), at(1, 3))
        assertFalse(editor.execute("referencias.marcarEntrada"))
        editor.select(1, 2)
        assertFalse(editor.execute("referencias.marcarEntrada"))
    }

    @Test
    fun `sin marcas el indice avisa`() {
        val editor = editor("Texto")
        editor.execute("referencias.insertarIndiceAnalitico")
        assertTrue(editor.texts[2].startsWith("Aún no hay entradas"))
    }
}
