package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextWrap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ObjectGroupsTest {
    private fun suelta() = Image("m", 500, 500, wrap = TextWrap.IN_FRONT)

    private fun conTres() = editorOf(suelta(), suelta(), suelta(), paragraph("fin"))

    private fun Editor.group(at: Int) = (document.block(at) as Image).group

    @Test
    fun `agrupar y desagrupar`() {
        val editor = conTres()
        assertTrue(editor.run("objeto.agrupar", "0,1"))
        assertEquals(listOf(1, 1, 0), listOf(editor.group(0), editor.group(1), editor.group(2)))
        assertTrue(editor.run("objeto.desagrupar", "1"))
        assertEquals(listOf(0, 0, 0), listOf(editor.group(0), editor.group(1), editor.group(2)))
    }

    @Test
    fun `agrupar con uno ya agrupado une todo el grupo`() {
        val editor = conTres()
        editor.run("objeto.agrupar", "0,1")
        assertTrue(editor.run("objeto.agrupar", "1,2"))
        assertEquals(editor.group(0), editor.group(2))
        assertTrue(editor.group(0) != 0)
    }

    @Test
    fun `hacen falta dos objetos sueltos`() {
        assertFalse(conTres().run("objeto.agrupar", "0"))
        assertFalse(editorOf(suelta(), Image("m", 500, 500), paragraph("a")).run("objeto.agrupar", "0,1"))
    }

    @Test
    fun `mover uno mueve a su grupo y se deshace de una vez`() {
        val editor = conTres()
        editor.run("objeto.agrupar", "0,1")
        editor.select(at(0, 0), at(0, 1))
        assertTrue(editor.execute("imagen.mover", CommandArgs.Nudge(300, 200)))
        assertEquals(300, (editor.document.block(1) as Image).offsetX)
        assertEquals(200, (editor.document.block(1) as Image).offsetY)
        assertEquals(0, (editor.document.block(2) as Image).offsetX)
        editor.execute("edicion.deshacer")
        assertEquals(0, (editor.document.block(0) as Image).offsetX)
        assertEquals(0, (editor.document.block(1) as Image).offsetX)
    }

    private val tabla = Table(
        listOf(2000), listOf(TableRow(listOf(TableCell()))), wrapAround = true,
    )

    @Test
    fun `la tabla conserva texto alrededor al insertar una fila`() {
        val editor = editorOf(tabla, paragraph("a"))
        editor.select(inCell(0, 0, 0))
        assertTrue(editor.execute("tabla.filaAbajo"))
        assertTrue((editor.document.block(0) as Table).wrapAround)
    }

    @Test
    fun `margen interno y texto alternativo`() {
        val editor = editorOf(tabla, paragraph("a"))
        editor.select(inCell(0, 0, 0))
        assertTrue(editor.run("tabla.margenInterno", 216))
        assertTrue(editor.run("tabla.textoAlternativo", " Ventas "))
        val table = editor.document.block(0) as Table
        assertEquals(216, table.cellMargin)
        assertEquals("Ventas", table.altText)
    }

    @Test
    fun `esquinas redondeadas de la tabla`() {
        val editor = editorOf(tabla, paragraph("a"))
        editor.select(inCell(0, 0, 0))
        assertTrue(editor.run("tabla.esquinas", 360))
        assertEquals(360, (editor.document.block(0) as Table).cornerRadius)
        // Lo que pasa del máximo se queda en el máximo.
        assertTrue(editor.run("tabla.esquinas", 99999))
        assertEquals(Table.MaxCornerRadius, (editor.document.block(0) as Table).cornerRadius)
    }
}
