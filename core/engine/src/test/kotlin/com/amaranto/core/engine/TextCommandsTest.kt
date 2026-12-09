package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.text.TextSpan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextCommandsTest {
    private val image = Image("img", 100, 100)

    @Test
    fun `escribir reemplaza la seleccion y admite saltos de linea`() {
        val editor = editor("hola mundo")
        editor.select(0, 5, 10)
        editor.run("edicion.escribirTexto", "uno\r\ndos")
        assertEquals(listOf("hola uno", "dos"), editor.texts)
        assertEquals(at(1, 3), editor.cursor)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("hola mundo"), editor.texts)
        assertFalse(editor.run("edicion.escribirTexto", ""))
    }

    @Test
    fun `enter divide y borrar al inicio combina`() {
        val editor = editor("abcd")
        editor.select(0, 2)
        editor.execute("edicion.nuevoParrafo")
        assertEquals(listOf("ab", "cd"), editor.texts)
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf("abcd"), editor.texts)
        assertEquals(at(0, 2), editor.cursor)
    }

    @Test
    fun `borrar un emoji compuesto de una vez`() {
        val editor = editor("a👨‍👩‍👧b")
        editor.select(0, 6)
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf("ab"), editor.texts)
        editor.execute("edicion.deshacer")
        editor.select(0, 1)
        editor.execute("edicion.borrarAdelante")
        assertEquals(listOf("ab"), editor.texts)
    }

    @Test
    fun `borrar seleccion en ambas direcciones`() {
        val editor = editor("uno", "dos")
        editor.select(at(1, 2), at(0, 1))
        editor.execute("edicion.borrarAdelante")
        assertEquals(listOf("us"), editor.texts)
        editor.select(0, 0, 1)
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf("s"), editor.texts)
    }

    @Test
    fun `suprimir al final combina y al final del documento no hace nada`() {
        val editor = editor("a", "b")
        editor.select(0, 1)
        editor.execute("edicion.borrarAdelante")
        assertEquals(listOf("ab"), editor.texts)
        editor.select(0, 2)
        assertFalse(editor.execute("edicion.borrarAdelante"))
    }

    @Test
    fun `borrar hacia atras junto a una imagen o un salto`() {
        val editor = editorOf(paragraph("a"), image, paragraph("b"))
        editor.select(2, 0)
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf("a", "b"), editor.texts)
        assertEquals(at(1, 0), editor.cursor)

        val inside = editorOf(paragraph("a"), PageBreak, paragraph("b"))
        inside.select(1, 1)
        inside.execute("edicion.borrarAtras")
        assertEquals(listOf("a", "b"), inside.texts)

        val before = editorOf(paragraph("a"), image)
        before.select(1, 0)
        before.execute("edicion.borrarAtras")
        assertEquals(at(0, 1), before.cursor)
        assertEquals(2, before.texts.size)
    }

    @Test
    fun `suprimir junto a una imagen`() {
        val editor = editorOf(paragraph("a"), image, paragraph("b"))
        editor.select(0, 1)
        editor.execute("edicion.borrarAdelante")
        assertEquals(listOf("a", "b"), editor.texts)

        val on = editorOf(image, paragraph("b"))
        on.select(0, 0)
        on.execute("edicion.borrarAdelante")
        assertEquals(listOf("b"), on.texts)

        val after = editorOf(image, paragraph("b"))
        after.select(0, 1)
        after.execute("edicion.borrarAdelante")
        assertEquals(at(1, 0), after.cursor)
        assertEquals(2, after.texts.size)
    }

    @Test
    fun `las tablas no se rompen al borrar junto a ellas`() {
        val table = Table.create(1, 2, 1000)
        val editor = editorOf(paragraph("a"), table, paragraph(""), paragraph("z"))
        editor.select(2, 0)
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf("a", "Table", "z"), editor.texts)
        assertEquals(inCell(1, 0, 1), editor.cursor)

        editor.select(2, 0)
        editor.execute("edicion.borrarAtras")
        assertEquals(3, editor.texts.size)
        assertEquals(inCell(1, 0, 1), editor.cursor)

        editor.select(0, 1)
        editor.execute("edicion.borrarAdelante")
        assertEquals(inCell(1, 0, 0), editor.cursor)

        editor.select(at(1, 1))
        editor.execute("edicion.borrarAtras")
        assertEquals(inCell(1, 0, 1), editor.cursor)
        editor.select(at(1, 0))
        editor.execute("edicion.borrarAdelante")
        assertEquals(inCell(1, 0, 0), editor.cursor)

        editor.select(inCell(1, 0, 0))
        assertFalse(editor.execute("edicion.borrarAtras"))
        assertFalse(editor.execute("edicion.borrarAdelante"))
    }

    @Test
    fun `un parrafo vacio antes de una tabla se puede suprimir`() {
        val editor = editorOf(paragraph(""), Table.create(1, 1, 1000), paragraph(""))
        editor.select(0, 0)
        editor.execute("edicion.borrarAdelante")
        assertEquals(listOf("Table", ""), editor.texts)
        assertEquals(inCell(0, 0, 0), editor.cursor)
    }

    @Test
    fun `borrar al inicio de un elemento de lista quita la numeracion`() {
        val editor = editor("a", "b")
        editor.select(1, 0)
        editor.execute("parrafo.vinetas")
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf("a", "b"), editor.texts)
        assertEquals(null, editor.paragraph(1).properties.numbering)
    }

    @Test
    fun `enter en un elemento vacio baja de nivel y sale de la lista`() {
        val item = paragraph("").copy(properties = ParagraphProperties(numbering = NumberingRef(1, 1)))
        val editor = editorOf(item)
        editor.execute("edicion.nuevoParrafo")
        assertEquals(NumberingRef(1, 0), editor.paragraph(0).properties.numbering)
        editor.execute("edicion.nuevoParrafo")
        assertEquals(null, editor.paragraph(0).properties.numbering)
        assertEquals(1, editor.texts.size)
    }

    @Test
    fun `autoformato de listas se deshace por separado`() {
        for (prefix in listOf("- ", "* ", "1. ", "1) ", "a) ")) {
            val editor = editor("")
            editor.typeText(prefix)
            assertEquals(listOf(""), editor.texts, prefix)
            assertTrue(editor.paragraph(0).properties.numbering != null, prefix)
            editor.execute("edicion.deshacer")
            assertEquals(listOf(prefix), editor.texts)
            assertEquals(null, editor.paragraph(0).properties.numbering)
        }
    }

    @Test
    fun `sin autoformato en medio de una frase`() {
        val editor = editor("")
        editor.typeText("hola - ")
        assertEquals(listOf("hola - "), editor.texts)
        assertEquals(null, editor.paragraph(0).properties.numbering)
    }

    @Test
    fun `comandos de seleccion`() {
        val editor = editor("Hola mundo. Adiós.", "fin")
        editor.select(0, 7)
        editor.execute("seleccion.palabra")
        assertEquals(TextSpan(5, 10), editor.state.selection.let { TextSpan(it.start.offset, it.end.offset) })
        editor.select(0, 13)
        editor.execute("seleccion.frase")
        assertEquals(12 to 18, editor.state.selection.start.offset to editor.state.selection.end.offset)
        editor.execute("seleccion.parrafo")
        assertEquals(0 to 18, editor.state.selection.start.offset to editor.state.selection.end.offset)
        editor.execute("seleccion.todo")
        assertEquals(at(0, 0) to at(1, 3), editor.state.selection.start to editor.state.selection.end)
        editor.execute("edicion.borrarAtras")
        assertEquals(listOf(""), editor.texts)
        assertFalse(editorOf(image).commandState("seleccion.palabra").enabled)
    }

    @Test
    fun `una seleccion fuera de rango se ajusta`() {
        val editor = editor("ab")
        editor.execute("seleccion.fijar", CommandArgs.Select(com.amaranto.core.model.position.Selection(at(9, 9))))
        assertEquals(at(0, 2), editor.cursor)
    }
}
