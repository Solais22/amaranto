package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleType
import com.amaranto.core.model.style.VerticalPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class FormatCommandsTest {
    private fun Editor.toggle(id: String) = commandState(id).toggle

    @Test
    fun `negrita con estado activo, mixto e inactivo`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        assertEquals(ToggleState.OFF, editor.toggle("format.bold"))
        editor.execute("format.bold")
        assertEquals(ToggleState.ON, editor.toggle("format.bold"))
        editor.select(0, 0, 10)
        assertEquals(ToggleState.MIXED, editor.toggle("format.bold"))
        editor.execute("format.bold")
        assertEquals(ToggleState.ON, editor.toggle("format.bold"))
        assertEquals(1, editor.paragraph(0).runs.size)
        editor.execute("format.bold")
        assertEquals(ToggleState.OFF, editor.toggle("format.bold"))
    }

    @Test
    fun `quitar la negrita que viene del estilo`() {
        val editor = editorOf(paragraph("título").copy(styleId = "Heading1"))
        editor.select(0, 0, 6)
        assertEquals(ToggleState.ON, editor.toggle("format.bold"))
        editor.execute("format.bold")
        assertEquals(false, editor.paragraph(0).runs[0].format.bold)
    }

    @Test
    fun `sin seleccion el formato se aplica a lo siguiente que se escriba`() {
        val editor = editor("ab")
        editor.select(0, 2)
        editor.execute("format.italic")
        assertEquals(ToggleState.ON, editor.toggle("format.italic"))
        assertFalse(editor.canUndo)
        editor.typeText("cd")
        assertEquals(listOf("ab", "cd"), editor.paragraph(0).runs.map { it.text })
        assertEquals(true, editor.paragraph(0).runs[1].format.italic)
        editor.select(0, 1)
        assertNull(editor.state.typingFormat)
        assertEquals(ToggleState.OFF, editor.toggle("format.italic"))
    }

    @Test
    fun `el formato elegido sobrevive a enter`() {
        val editor = editor("")
        editor.execute("format.bold")
        editor.execute("edit.newParagraph")
        editor.typeText("x")
        assertEquals(true, editor.paragraph(1).runs[0].format.bold)
        editor.execute("edit.newParagraph")
        editor.typeText("y")
        assertEquals(true, editor.paragraph(2).runs[0].format.bold)
    }

    @Test
    fun `superindice y subindice se excluyen`() {
        val editor = editor("x2")
        editor.select(0, 1, 2)
        editor.execute("format.superscript")
        editor.execute("format.subscript")
        assertEquals(VerticalPosition.SUBSCRIPT, editor.paragraph(0).runs[1].format.verticalPosition)
        assertEquals(ToggleState.OFF, editor.toggle("format.superscript"))
        editor.execute("format.subscript")
        assertEquals(VerticalPosition.BASELINE, editor.paragraph(0).runs[1].format.verticalPosition)
    }

    @Test
    fun `subrayado y tachado`() {
        val editor = editor("ab")
        editor.select(0, 0, 2)
        editor.execute("format.underline")
        editor.execute("format.strikethrough")
        val format = editor.paragraph(0).runs[0].format
        assertEquals(true to true, format.underline to format.strikethrough)
    }

    @Test
    fun `fuente, tamano y colores con valor mixto`() {
        val editor = editor("abcd")
        editor.select(0, 0, 2)
        editor.run("format.fontSize", 40)
        editor.run("format.fontFamily", "Caladea")
        editor.execute("format.color", CommandArgs.Color(5))
        editor.execute("format.highlight", CommandArgs.Color(6))
        assertEquals("40", editor.commandState("format.fontSize").value)
        assertEquals("Caladea", editor.commandState("format.fontFamily").value)
        assertEquals("5", editor.commandState("format.color").value)
        assertEquals("6", editor.commandState("format.highlight").value)
        editor.select(0, 0, 4)
        val state = editor.commandState("format.fontSize")
        assertEquals(null to true, state.value to state.mixed)
        editor.select(0, 3)
        assertEquals("auto", editor.commandState("format.color").value)
        assertEquals("none", editor.commandState("format.highlight").value)
        assertFailsWith<IllegalArgumentException> { editor.run("format.fontSize", 1) }
        assertFailsWith<IllegalArgumentException> { editor.run("format.fontFamily", 3) }
    }

    @Test
    fun `mayusculas como formato y marco y fondo del parrafo`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        editor.execute("format.allCaps")
        assertEquals(ToggleState.ON, editor.toggle("format.allCaps"))
        assertEquals("hola mundo", (editor.state.document.block(0) as Paragraph).text)
        assertEquals(true, (editor.state.document.block(0) as Paragraph).runs.first().format.allCaps)

        editor.execute("para.shading", CommandArgs.Color(0xFFFFF2CC.toInt()))
        val border = com.amaranto.core.model.block.Border(com.amaranto.core.model.block.BorderStyle.DOUBLE, 6, null)
        editor.execute("para.border", CommandArgs.ParagraphBorder(border))
        val properties = (editor.state.document.block(0) as Paragraph).properties
        assertEquals(0xFFFFF2CC.toInt(), properties.shading)
        assertEquals(border, properties.border)

        editor.execute("para.border", CommandArgs.ParagraphBorder(null))
        editor.execute("para.shading", CommandArgs.Color(null))
        val cleared = (editor.state.document.block(0) as Paragraph).properties
        assertNull(cleared.border)
        assertNull(cleared.shading)
    }

    @Test
    fun `borrar formato`() {
        val editor = editorOf(Paragraph(listOf(Run("ab", CharFormat(bold = true), styleId = "x"))))
        editor.select(0, 0, 2)
        editor.execute("format.clear")
        assertEquals(CharFormat() to null, editor.paragraph(0).runs[0].let { it.format to it.styleId })
        editor.select(0, 2)
        editor.execute("format.bold")
        editor.execute("format.clear")
        assertEquals(TypingFormat(), editor.state.typingFormat)
    }

    @Test
    fun `una linea vacia seleccionada guarda el formato en su marca`() {
        val editor = editor("a", "", "b")
        editor.select(at(0, 0), at(2, 1))
        editor.execute("format.bold")
        assertEquals(true, editor.paragraph(1).markFormat.bold)
        editor.select(1, 0)
        assertEquals(ToggleState.ON, editor.toggle("format.bold"))
    }

    @Test
    fun `copiar y pegar formato`() {
        val editor = editor("uno", "dos")
        assertFalse(editor.commandState("format.paste").enabled)
        editor.select(0, 0, 3)
        editor.execute("format.bold")
        editor.execute("para.alignCenter")
        editor.execute("format.copy")
        editor.select(1, 0, 3)
        editor.execute("format.paste")
        assertEquals(true, editor.paragraph(1).runs[0].format.bold)
        assertEquals(Alignment.CENTER, editor.paragraph(1).properties.alignment)
        editor.select(1, 3)
        editor.execute("format.italic")
        editor.execute("format.paste")
        assertNull(editor.state.typingFormat?.format?.italic)
        editor.select(0, 1)
        editor.execute("format.copy")
        assertEquals(true, editor.state.formatClipboard?.charFormat?.bold)
    }

    @Test
    fun `pegar formato parcial no cambia el parrafo`() {
        val editor = editor("uno", "dos")
        editor.select(0, 0, 3)
        editor.execute("para.alignCenter")
        editor.execute("format.copy")
        editor.select(1, 0, 1)
        editor.execute("format.paste")
        assertNull(editor.paragraph(1).properties.alignment)
    }

    @Test
    fun `un estilo de caracter se mantiene al cambiar formato mientras se escribe`() {
        val editor = editor("ab")
        val style = Style("Marca", "Marca", StyleType.CHARACTER, charFormat = CharFormat(color = 9))
        editor.execute("style.create", CommandArgs.StyleDefinition(style))
        editor.select(0, 0, 2)
        editor.run("style.apply", "Marca")
        editor.select(0, 2)
        editor.execute("format.bold")
        editor.typeText("c")
        assertEquals("Marca", editor.paragraph(0).runs.last().styleId)
        assertEquals("9", editor.commandState("format.color").value)
    }

    @Test
    fun `mayusculas minusculas y capitalizar`() {
        val editor = editor("straße uno", "d'ARC 'dos'")
        editor.select(0, 0, 6)
        editor.execute("format.uppercase")
        assertEquals("STRASSE uno", editor.paragraph(0).text)
        assertEquals(7, editor.state.selection.end.offset)
        editor.execute("format.lowercase")
        assertEquals("strasse uno", editor.paragraph(0).text)
        editor.select(at(1, 11), at(0, 0))
        editor.execute("format.capitalize")
        assertEquals(listOf("Strasse Uno", "D'arc 'Dos'"), editor.texts)
        assertEquals(at(0, 0), editor.cursor)
        editor.select(0, 2, 5)
        editor.execute("format.capitalize")
        assertEquals("Strasse Uno", editor.paragraph(0).text)
        editor.select(0, 1)
        assertFalse(editor.execute("format.uppercase"))
    }

    @Test
    fun `cambiar mayusculas no toca los campos`() {
        val editor = editorOf(Paragraph(listOf(Run("a"), Run("n", field = FieldType.PAGE_NUMBER))))
        editor.select(0, 0, 2)
        editor.execute("format.uppercase")
        assertEquals("An", editor.paragraph(0).text)
    }

    @Test
    fun `escribir sobre una seleccion hereda su formato`() {
        val editor = editorOf(Paragraph(listOf(Run("ab"), Run("cd", CharFormat(bold = true)))))
        editor.select(0, 2, 4)
        editor.typeText("z")
        assertEquals(true, editor.paragraph(0).runs.last().format.bold)
    }
}
