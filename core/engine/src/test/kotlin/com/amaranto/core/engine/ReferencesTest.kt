package com.amaranto.core.engine

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.references.Bookmarks
import com.amaranto.core.model.references.Footnotes
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.references.References
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ReferencesTest {

    private fun conTitulos(): Editor {
        val editor = editor("Intro", "texto", "Detalle", "más texto")
        editor.select(0, 0)
        editor.run("estilo.aplicar", "Heading1")
        editor.select(2, 0)
        editor.run("estilo.aplicar", "Heading2")
        return editor
    }

    @Test
    fun `el indice se inserta tras el bloque actual con una entrada por titulo`() {
        val editor = conTitulos()
        editor.select(1, 0)
        editor.execute("referencias.insertarIndice")
        assertEquals(listOf("Intro", "texto", "Índice", "Intro", "Detalle", "Detalle", "más texto"), editor.texts)
        assertEquals("TOC1", editor.paragraph(3).styleId)
        assertEquals("TOC2", editor.paragraph(4).styleId)
        assertEquals(2, editor.cursor.blockIndex)
    }

    @Test
    fun `con numeros de pagina cada entrada termina en tabulador con puntos y su numero`() {
        val editor = conTitulos()
        editor.select(1, 0)
        assertTrue(editor.execute("referencias.insertarIndice", CommandArgs.PageList(listOf(1, 3))))
        assertEquals(listOf("Intro\t1", "Detalle\t3"), editor.texts.slice(3..4))
        val stop = editor.paragraph(3).properties.tabStops.single()
        assertEquals(TabAlign.RIGHT, stop.align)
        assertEquals(TabLeader.DOTS, stop.leader)
        assertTrue(editor.execute("referencias.actualizarIndice", CommandArgs.PageList(listOf(2, 5))))
        assertEquals(listOf("Intro\t2", "Detalle\t5"), editor.texts.slice(3..4))
        // Sin números vuelve al índice simple.
        assertTrue(editor.execute("referencias.actualizarIndice"))
        assertEquals(listOf("Intro", "Detalle"), editor.texts.slice(3..4))
    }

    @Test
    fun `insertar otra vez regenera el indice sin duplicarlo`() {
        val editor = conTitulos()
        editor.execute("referencias.insertarIndice")
        val primero = editor.texts
        editor.execute("referencias.insertarIndice")
        assertEquals(primero, editor.texts)
    }

    @Test
    fun `actualizar refleja titulos nuevos y solo esta disponible con indice`() {
        val editor = conTitulos()
        assertFalse(editor.commandState("referencias.actualizarIndice").enabled)
        editor.execute("referencias.insertarIndice")
        assertTrue(editor.commandState("referencias.actualizarIndice").enabled)
        val ultimo = editor.document.blockCount - 1
        editor.select(ultimo, 0)
        editor.run("estilo.aplicar", "Heading1")
        editor.execute("referencias.actualizarIndice")
        assertTrue(editor.texts.count { it == "más texto" } == 2, "el título nuevo entra al índice")
    }

    @Test
    fun `cada entrada del indice enlaza con un marcador oculto de su titulo`() {
        val editor = conTitulos()
        editor.select(1, 0)
        editor.execute("referencias.insertarIndice")
        val enlaces = (3..4).map { editor.paragraph(it).runs.first().annotations.link }
        assertTrue(enlaces.all { it != null && it.startsWith("#_Toc") })
        assertEquals(2, enlaces.toSet().size)
        // Los marcadores ocultos no se ofrecen en la lista de marcadores de la persona.
        assertTrue(Bookmarks.list(editor.document).isEmpty())
        val primero = Bookmarks.find(editor.document, enlaces[0]!!.drop(1))
        val segundo = Bookmarks.find(editor.document, enlaces[1]!!.drop(1))
        assertEquals(0, primero?.blockIndex)
        assertEquals(5, segundo?.blockIndex)
    }

    @Test
    fun `ir al destino lleva el cursor al titulo y actualizar conserva los marcadores`() {
        val editor = conTitulos()
        editor.select(1, 0)
        editor.execute("referencias.insertarIndice")
        editor.select(4, 0)
        assertTrue(editor.commandState("insertar.irAlDestino").enabled)
        assertTrue(editor.execute("insertar.irAlDestino"))
        assertEquals(5, editor.cursor.blockIndex)
        val antes = (3..4).map { editor.paragraph(it).runs.first().annotations.link }
        editor.execute("referencias.actualizarIndice")
        assertEquals(antes, (3..4).map { editor.paragraph(it).runs.first().annotations.link })
        // Fuera de un enlace interno el comando no está disponible.
        editor.select(0, 0)
        assertFalse(editor.commandState("insertar.irAlDestino").enabled)
    }

    @Test
    fun `los nombres de marcador de la persona no pueden ser ocultos`() {
        assertEquals(null, Bookmarks.clean("_Toc1"))
        assertEquals("Mi marca", Bookmarks.clean("  Mi   marca "))
    }

    @Test
    fun `las entradas del indice no cuentan como titulos`() {
        val editor = conTitulos()
        editor.execute("referencias.insertarIndice")
        editor.execute("referencias.actualizarIndice")
        val titulos = com.amaranto.core.model.Outline.of(editor.document).map { it.text }
        assertEquals(listOf("Intro", "Detalle"), titulos)
    }

    @Test
    fun `las leyendas se numeran por etiqueta y orden`() {
        val editor = editor("uno", "dos", "tres")
        editor.select(2, 0)
        editor.run("referencias.leyenda", "Figura")
        editor.select(0, 0)
        editor.run("referencias.leyenda", "Figura")
        editor.select(0, 0)
        editor.run("referencias.leyenda", "Tabla")
        val leyendas = editor.texts.filter { it.startsWith("Figura") || it.startsWith("Tabla") }
        assertEquals(listOf("Tabla 1: ", "Figura 1: ", "Figura 2: "), leyendas)
    }

    @Test
    fun `tras insertar la leyenda el cursor queda al final para escribir`() {
        val editor = editor("uno")
        editor.select(0, 0)
        editor.run("referencias.leyenda", "Figura")
        val caption = editor.paragraph(1)
        assertEquals("Caption", caption.styleId)
        assertEquals(1, editor.cursor.blockIndex)
        assertEquals(caption.length, editor.cursor.offset)
        editor.typeText("Mi foto")
        assertEquals("Figura 1: Mi foto", editor.paragraph(1).text)
    }

    @Test
    fun `una etiqueta desconocida no hace nada`() {
        val editor = editor("uno")
        val antes = editor.texts
        editor.run("referencias.leyenda", "Gráfica")
        assertEquals(antes, editor.texts)
    }

    @Test
    fun `los estilos se anaden al documento una sola vez`() {
        val editor = editor("uno")
        editor.execute("referencias.insertarIndice")
        assertNotNull(editor.document.styles["TOC1"])
        assertNotNull(editor.document.styles[References.TOC_TITLE])
        assertEquals(editor.document.styles, References.withStyles(editor.document).styles)
    }

    @Test
    fun `una nota al final pone la marca en el texto y la nota numerada al final`() {
        val editor = editor("Hola mundo", "otro")
        editor.select(0, 4)
        assertTrue(editor.run("referencias.notaAlFinal", "Fuente uno"))
        editor.select(1, 4)
        assertTrue(editor.run("referencias.notaAlFinal", "Fuente dos"))
        assertEquals(listOf("Hola1 mundo", "otro2", "Notas", "1. Fuente uno", "2. Fuente dos"), editor.texts)
        assertEquals("Note", editor.paragraph(4).styleId)
        assertEquals(1, editor.cursor.blockIndex)
    }

    @Test
    fun `una nota al pie lleva su texto en la marca y no crea parrafos`() {
        val editor = editor("Hola mundo", "otro")
        editor.select(1, 4)
        assertTrue(editor.run("referencias.notaAlPie", "Fuente uno"))
        editor.select(0, 4)
        assertTrue(editor.run("referencias.notaAlPie", "Fuente dos"))
        assertEquals(listOf("Hola1 mundo", "otro2"), editor.texts)
        assertEquals(listOf("Fuente dos", "Fuente uno"), Footnotes.list(editor.state.document).map { it.text })
        assertEquals(5, editor.cursor.offset)
        assertTrue(editor.execute("edicion.deshacer"))
        assertEquals(listOf("Hola mundo", "otro1"), editor.texts)
    }

    @Test
    fun `un marcador se pone sobre la seleccion, se cita y se quita`() {
        val editor = editor("Hola mundo", "fin")
        assertFalse(editor.run("referencias.marcador", "X"))
        editor.select(0, 5, 10)
        assertTrue(editor.run("referencias.marcador", "Mundo"))
        assertEquals(listOf("Mundo"), Bookmarks.list(editor.state.document).map { it.name })
        editor.select(1, 3)
        assertTrue(editor.run("referencias.citarPagina", "Mundo\t4"))
        assertEquals(listOf("Hola mundo", "finpágina 4"), editor.texts)
        assertFalse(editor.run("referencias.citarPagina", "Otro\t4"))
        assertTrue(editor.run("referencias.quitarMarcador", "Mundo"))
        assertTrue(Bookmarks.list(editor.state.document).isEmpty())
        assertFalse(editor.run("referencias.quitarMarcador", "Mundo"))
    }

    @Test
    fun `una nota al pie vacia se rechaza`() {
        val editor = editor("Hola")
        assertFalse(editor.run("referencias.notaAlPie", " "))
        assertEquals(listOf("Hola"), editor.texts)
    }

    @Test
    fun `una nota vacia se rechaza`() {
        val editor = editor("Hola")
        assertFalse(editor.run("referencias.notaAlFinal", "  "))
        assertEquals(listOf("Hola"), editor.texts)
    }

    @Test
    fun `el cuadro de texto es una tabla de una celda con borde y el cursor dentro`() {
        val editor = editor("Hola")
        editor.select(0, 4)
        assertTrue(editor.execute("insertar.cuadroTexto"))
        val box = editor.state.document.blocks.filterIsInstance<com.amaranto.core.model.block.Table>().single()
        assertEquals(1, box.rows.size)
        assertEquals(1, box.columnCount)
        assertNotNull(box.rows[0].cells[0].shading)
        assertNotNull(editor.cursor.cell)
    }
}
