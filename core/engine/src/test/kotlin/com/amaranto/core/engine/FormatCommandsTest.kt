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
import kotlin.test.assertTrue

class FormatCommandsTest {
    private fun Editor.toggle(id: String) = commandState(id).toggle

    @Test
    fun `negrita con estado activo, mixto e inactivo`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        assertEquals(ToggleState.OFF, editor.toggle("formato.negrita"))
        editor.execute("formato.negrita")
        assertEquals(ToggleState.ON, editor.toggle("formato.negrita"))
        editor.select(0, 0, 10)
        assertEquals(ToggleState.MIXED, editor.toggle("formato.negrita"))
        editor.execute("formato.negrita")
        assertEquals(ToggleState.ON, editor.toggle("formato.negrita"))
        assertEquals(1, editor.paragraph(0).runs.size)
        editor.execute("formato.negrita")
        assertEquals(ToggleState.OFF, editor.toggle("formato.negrita"))
    }

    @Test
    fun `quitar la negrita que viene del estilo`() {
        val editor = editorOf(paragraph("título").copy(styleId = "Heading1"))
        editor.select(0, 0, 6)
        assertEquals(ToggleState.ON, editor.toggle("formato.negrita"))
        editor.execute("formato.negrita")
        assertEquals(false, editor.paragraph(0).runs[0].format.bold)
    }

    @Test
    fun `sin seleccion el formato se aplica a lo siguiente que se escriba`() {
        val editor = editor("ab")
        editor.select(0, 2)
        editor.execute("formato.cursiva")
        assertEquals(ToggleState.ON, editor.toggle("formato.cursiva"))
        assertFalse(editor.canUndo)
        editor.typeText("cd")
        assertEquals(listOf("ab", "cd"), editor.paragraph(0).runs.map { it.text })
        assertEquals(true, editor.paragraph(0).runs[1].format.italic)
        editor.select(0, 1)
        assertNull(editor.state.typingFormat)
        assertEquals(ToggleState.OFF, editor.toggle("formato.cursiva"))
    }

    @Test
    fun `el formato elegido sobrevive a enter`() {
        val editor = editor("")
        editor.execute("formato.negrita")
        editor.execute("edicion.nuevoParrafo")
        editor.typeText("x")
        assertEquals(true, editor.paragraph(1).runs[0].format.bold)
        editor.execute("edicion.nuevoParrafo")
        editor.typeText("y")
        assertEquals(true, editor.paragraph(2).runs[0].format.bold)
    }

    @Test
    fun `superindice y subindice se excluyen`() {
        val editor = editor("x2")
        editor.select(0, 1, 2)
        editor.execute("formato.superindice")
        editor.execute("formato.subindice")
        assertEquals(VerticalPosition.SUBSCRIPT, editor.paragraph(0).runs[1].format.verticalPosition)
        assertEquals(ToggleState.OFF, editor.toggle("formato.superindice"))
        editor.execute("formato.subindice")
        assertEquals(VerticalPosition.BASELINE, editor.paragraph(0).runs[1].format.verticalPosition)
    }

    @Test
    fun `subrayado y tachado`() {
        val editor = editor("ab")
        editor.select(0, 0, 2)
        editor.execute("formato.subrayado")
        editor.execute("formato.tachado")
        val format = editor.paragraph(0).runs[0].format
        assertEquals(true to true, format.underline to format.strikethrough)
    }

    @Test
    fun `fuente, tamano y colores con valor mixto`() {
        val editor = editor("abcd")
        editor.select(0, 0, 2)
        editor.run("formato.tamanoLetra", 40)
        editor.run("formato.tipoLetra", "Caladea")
        editor.execute("formato.colorLetra", CommandArgs.Color(5))
        editor.execute("formato.resaltado", CommandArgs.Color(6))
        assertEquals("40", editor.commandState("formato.tamanoLetra").value)
        assertEquals("Caladea", editor.commandState("formato.tipoLetra").value)
        assertEquals("5", editor.commandState("formato.colorLetra").value)
        assertEquals("6", editor.commandState("formato.resaltado").value)
        editor.select(0, 0, 4)
        val state = editor.commandState("formato.tamanoLetra")
        assertEquals(null to true, state.value to state.mixed)
        editor.select(0, 3)
        assertEquals("auto", editor.commandState("formato.colorLetra").value)
        assertEquals("none", editor.commandState("formato.resaltado").value)
        assertFailsWith<IllegalArgumentException> { editor.run("formato.tamanoLetra", 1) }
        assertFailsWith<IllegalArgumentException> { editor.run("formato.tipoLetra", 3) }
    }

    @Test
    fun `mayusculas como formato y marco y fondo del parrafo`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        editor.execute("formato.todoMayusculas")
        assertEquals(ToggleState.ON, editor.toggle("formato.todoMayusculas"))
        assertEquals("hola mundo", (editor.state.document.block(0) as Paragraph).text)
        assertEquals(true, (editor.state.document.block(0) as Paragraph).runs.first().format.allCaps)

        editor.execute("parrafo.sombreado", CommandArgs.Color(0xFFFFF2CC.toInt()))
        val border = com.amaranto.core.model.block.Border(com.amaranto.core.model.block.BorderStyle.DOUBLE, 6, null)
        editor.execute("parrafo.borde", CommandArgs.ParagraphBorder(border))
        val properties = (editor.state.document.block(0) as Paragraph).properties
        assertEquals(0xFFFFF2CC.toInt(), properties.shading)
        assertEquals(border, properties.border)

        editor.execute("parrafo.borde", CommandArgs.ParagraphBorder(null))
        editor.execute("parrafo.sombreado", CommandArgs.Color(null))
        val cleared = (editor.state.document.block(0) as Paragraph).properties
        assertNull(cleared.border)
        assertNull(cleared.shading)
    }

    @Test
    fun `borrar formato`() {
        val editor = editorOf(Paragraph(listOf(Run("ab", CharFormat(bold = true), styleId = "x"))))
        editor.select(0, 0, 2)
        editor.execute("formato.borrarFormato")
        assertEquals(CharFormat() to null, editor.paragraph(0).runs[0].let { it.format to it.styleId })
        editor.select(0, 2)
        editor.execute("formato.negrita")
        editor.execute("formato.borrarFormato")
        assertEquals(TypingFormat(), editor.state.typingFormat)
    }

    @Test
    fun `una linea vacia seleccionada guarda el formato en su marca`() {
        val editor = editor("a", "", "b")
        editor.select(at(0, 0), at(2, 1))
        editor.execute("formato.negrita")
        assertEquals(true, editor.paragraph(1).markFormat.bold)
        editor.select(1, 0)
        assertEquals(ToggleState.ON, editor.toggle("formato.negrita"))
    }

    @Test
    fun `copiar y pegar formato`() {
        val editor = editor("uno", "dos")
        assertFalse(editor.commandState("formato.pegarFormato").enabled)
        editor.select(0, 0, 3)
        editor.execute("formato.negrita")
        editor.execute("parrafo.centrar")
        editor.execute("formato.copiarFormato")
        editor.select(1, 0, 3)
        editor.execute("formato.pegarFormato")
        assertEquals(true, editor.paragraph(1).runs[0].format.bold)
        assertEquals(Alignment.CENTER, editor.paragraph(1).properties.alignment)
        editor.select(1, 3)
        editor.execute("formato.cursiva")
        editor.execute("formato.pegarFormato")
        assertNull(editor.state.typingFormat?.format?.italic)
        editor.select(0, 1)
        editor.execute("formato.copiarFormato")
        assertEquals(true, editor.state.formatClipboard?.charFormat?.bold)
    }

    @Test
    fun `pegar formato parcial no cambia el parrafo`() {
        val editor = editor("uno", "dos")
        editor.select(0, 0, 3)
        editor.execute("parrafo.centrar")
        editor.execute("formato.copiarFormato")
        editor.select(1, 0, 1)
        editor.execute("formato.pegarFormato")
        assertNull(editor.paragraph(1).properties.alignment)
    }

    @Test
    fun `un estilo de caracter se mantiene al cambiar formato mientras se escribe`() {
        val editor = editor("ab")
        val style = Style("Marca", "Marca", StyleType.CHARACTER, charFormat = CharFormat(color = 9))
        editor.execute("estilo.crear", CommandArgs.StyleDefinition(style))
        editor.select(0, 0, 2)
        editor.run("estilo.aplicar", "Marca")
        editor.select(0, 2)
        editor.execute("formato.negrita")
        editor.typeText("c")
        assertEquals("Marca", editor.paragraph(0).runs.last().styleId)
        assertEquals("9", editor.commandState("formato.colorLetra").value)
    }

    @Test
    fun `mayusculas minusculas y capitalizar`() {
        val editor = editor("straße uno", "d'ARC 'dos'")
        editor.select(0, 0, 6)
        editor.execute("formato.mayusculas")
        assertEquals("STRASSE uno", editor.paragraph(0).text)
        assertEquals(7, editor.state.selection.end.offset)
        editor.execute("formato.minusculas")
        assertEquals("strasse uno", editor.paragraph(0).text)
        editor.select(at(1, 11), at(0, 0))
        editor.execute("formato.capitalizar")
        assertEquals(listOf("Strasse Uno", "D'arc 'Dos'"), editor.texts)
        assertEquals(at(0, 0), editor.cursor)
        editor.select(0, 2, 5)
        editor.execute("formato.capitalizar")
        assertEquals("Strasse Uno", editor.paragraph(0).text)
        editor.select(0, 1)
        assertFalse(editor.execute("formato.mayusculas"))
    }

    @Test
    fun `cambiar mayusculas no toca los campos`() {
        val editor = editorOf(Paragraph(listOf(Run("a"), Run("n", field = FieldType.PAGE_NUMBER))))
        editor.select(0, 0, 2)
        editor.execute("formato.mayusculas")
        assertEquals("An", editor.paragraph(0).text)
    }

    @Test
    fun `escribir sobre una seleccion hereda su formato`() {
        val editor = editorOf(Paragraph(listOf(Run("ab"), Run("cd", CharFormat(bold = true)))))
        editor.select(0, 2, 4)
        editor.typeText("z")
        assertEquals(true, editor.paragraph(0).runs.last().format.bold)
    }

    @Test
    fun `versalitas y espaciado entre letras se aplican a la seleccion`() {
        val editor = editor("hola mundo")
        editor.select(0, 0, 4)
        assertTrue(editor.execute("formato.versalitas"))
        assertTrue(editor.execute("formato.espaciadoCaracteres", CommandArgs.Number(20)))
        val format = editor.paragraph(0).runs.first().format
        assertEquals(true, format.smallCaps)
        assertEquals(20, format.letterSpacing)
        assertEquals("hola mundo", editor.texts[0])
        // Cero vuelve al espaciado normal.
        assertTrue(editor.execute("formato.espaciadoCaracteres", CommandArgs.Number(0)))
        assertEquals(null, editor.paragraph(0).runs.first().format.letterSpacing)
    }
}
