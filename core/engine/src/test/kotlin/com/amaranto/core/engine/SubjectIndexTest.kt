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
    fun `se puede marcar un titulo que ya tiene marcador y no se marca dos veces`() {
        val editor = editor("Un título", "otro texto")
        editor.select(0, 0)
        editor.run("estilo.aplicar", "Heading1")
        editor.execute("referencias.insertarIndice")
        val titulo = editor.texts.lastIndexOf("Un título")
        editor.select(titulo, 0, 9)
        assertTrue(editor.execute("referencias.marcarEntrada"))
        assertEquals(listOf("Un título"), SubjectIndex.marks(editor.document).map { it.term })
        editor.select(titulo, 0, 4)
        assertFalse(editor.execute("referencias.marcarEntrada"))
    }

    @Test
    fun `no se marca texto vacio ni de varios parrafos`() {
        val editor = editor("Un titulo", "otro texto")
        editor.select(0, 2)
        assertFalse(editor.execute("referencias.marcarEntrada"))
        editor.select(at(0, 0), at(1, 3))
        assertFalse(editor.execute("referencias.marcarEntrada"))
    }

    @Test
    fun `las marcas de la 0_56_3 con marcador oculto se convierten`() {
        val viejo = com.amaranto.core.model.Document(
            listOf(
                com.amaranto.core.model.page.Section(
                    listOf(
                        com.amaranto.core.model.block.Paragraph(
                            listOf(
                                com.amaranto.core.model.block.Run("La "),
                                com.amaranto.core.model.block.Run("energía", annotations = com.amaranto.core.model.review.RunAnnotations(bookmark = "_Idx_1")),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val nuevo = SubjectIndex.migrateLegacy(viejo)
        assertEquals(listOf("energía"), SubjectIndex.marks(nuevo).map { it.term })
        assertEquals(null, (nuevo.block(0) as com.amaranto.core.model.block.Paragraph).runs[1].annotations.bookmark)
    }

    @Test
    fun `sin marcas el indice avisa`() {
        val editor = editor("Texto")
        editor.execute("referencias.insertarIndiceAnalitico")
        assertTrue(editor.texts[2].startsWith("Aún no hay entradas"))
    }
}
