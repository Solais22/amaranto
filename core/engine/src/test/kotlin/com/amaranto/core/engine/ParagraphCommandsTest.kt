package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParagraphCommandsTest {
    private fun Editor.labels() = ListLabels.compute(document).values.toList()

    private fun Editor.selectAll() = execute("select.all")

    @Test
    fun `alineacion con estado mixto`() {
        val editor = editor("a", "b")
        editor.select(0, 0)
        editor.execute("para.alignCenter")
        assertEquals(ToggleState.ON, editor.commandState("para.alignCenter").toggle)
        editor.selectAll()
        assertEquals(ToggleState.MIXED, editor.commandState("para.alignCenter").toggle)
        for ((id, value) in listOf(
            "para.alignRight" to Alignment.END,
            "para.justify" to Alignment.JUSTIFY,
            "para.alignLeft" to Alignment.START,
        )) {
            editor.execute(id)
            assertEquals(listOf(value, value), listOf(0, 1).map { editor.paragraph(it).properties.alignment })
        }
    }

    @Test
    fun `una seleccion que termina al inicio de un parrafo no lo incluye`() {
        val editor = editor("a", "b")
        editor.select(at(0, 0), at(1, 0))
        editor.execute("para.alignCenter")
        assertNull(editor.paragraph(1).properties.alignment)
    }

    @Test
    fun `sangria`() {
        val editor = editor("a")
        assertFalse(editor.execute("para.indentDecrease"))
        editor.execute("para.indentIncrease")
        editor.execute("para.indentIncrease")
        assertEquals(1440, editor.paragraph(0).properties.indentStart)
        editor.execute("para.indentDecrease")
        assertEquals(720, editor.paragraph(0).properties.indentStart)
    }

    @Test
    fun `medidas de parrafo`() {
        val editor = editor("a", "b")
        editor.selectAll()
        val values = mapOf(
            "para.lineSpacing" to 360,
            "para.spaceBefore" to 100,
            "para.spaceAfter" to 200,
            "para.indentStart" to 300,
            "para.indentEnd" to 400,
            "para.firstLineIndent" to -200,
        )
        values.forEach { (id, value) ->
            editor.run(id, value)
            assertEquals(value.toString(), editor.commandState(id).value, id)
        }
        editor.select(0, 0)
        editor.run("para.spaceBefore", 0)
        editor.selectAll()
        assertTrue(editor.commandState("para.spaceBefore").mixed)
        assertFailsWith<IllegalArgumentException> { editor.run("para.lineSpacing", 10) }
    }

    @Test
    fun `vinetas se activan y desactivan`() {
        val editor = editor("a", "b")
        editor.selectAll()
        editor.execute("para.bullets")
        assertEquals(listOf("•", "•"), editor.labels())
        assertEquals(ToggleState.ON, editor.commandState("para.bullets").toggle)
        editor.execute("para.numbering")
        assertEquals(listOf("1.", "2."), editor.labels())
        editor.execute("para.numbering")
        assertEquals(emptyList(), editor.labels())
        editor.execute("para.letters")
        assertEquals(listOf("a)", "b)"), editor.labels())
    }

    @Test
    fun `una lista continua la anterior del mismo tipo`() {
        val editor = editor("a", "b")
        editor.select(0, 0)
        editor.execute("para.numbering")
        editor.select(1, 0)
        editor.execute("para.numbering")
        assertEquals(listOf("1.", "2."), editor.labels())
        assertEquals(1, editor.document.numbering.instances.size)
    }

    @Test
    fun `tabulador cambia el nivel dentro de una lista`() {
        val editor = editor("a")
        editor.execute("para.numbering")
        editor.execute("para.indentIncrease")
        assertEquals(1, editor.paragraph(0).properties.numbering?.level)
        editor.execute("para.indentDecrease")
        assertFalse(editor.execute("para.indentDecrease"))
        assertEquals(0, editor.paragraph(0).properties.numbering?.level)
    }

    @Test
    fun `reiniciar numeracion desde el parrafo actual`() {
        val editor = editor("a", "b", "c")
        assertFalse(editor.commandState("para.restartNumbering").enabled)
        editor.selectAll()
        editor.execute("para.numbering")
        editor.select(1, 0)
        editor.execute("para.restartNumbering")
        assertEquals(listOf("1.", "1.", "2."), editor.labels())
        editor.run("para.restartNumbering", 7)
        assertEquals(listOf("1.", "7.", "8."), editor.labels())
        assertFailsWith<IllegalArgumentException> { editor.run("para.restartNumbering", -1) }
    }

    @Test
    fun `quitar una numeracion que viene del estilo`() {
        val editor = editor("a")
        editor.execute("para.bullets")
        val numId = editor.paragraph(0).properties.numbering!!.numId
        val style = Style("Lista", "Lista", paragraphProperties = ParagraphProperties(numbering = NumberingRef(numId)))
        editor.execute("style.create", CommandArgs.StyleDefinition(style))
        editor.select(0, 0)
        editor.execute("para.bullets")
        editor.run("style.apply", "Lista")
        assertEquals(listOf("•"), editor.labels())
        editor.execute("para.bullets")
        assertEquals(NumberingRef(0), editor.paragraph(0).properties.numbering)
        assertEquals(emptyList(), editor.labels())
        editor.execute("para.bullets")
        assertEquals(listOf("•"), editor.labels())
    }

    @Test
    fun `aplicar estilo de parrafo limpia el formato directo de parrafo`() {
        val editor = editor("a", "b")
        editor.selectAll()
        editor.execute("para.alignCenter")
        editor.run("style.apply", "Heading1")
        assertEquals("Heading1", editor.commandState("style.apply").value)
        assertNull(editor.paragraph(0).properties.alignment)
        assertFalse(editor.run("style.apply", "NoExiste"))
    }

    @Test
    fun `aplicar un estilo no pone ni quita el tachado`() {
        val editor = editor("a")
        editor.selectAll()
        editor.run("style.apply", "Subtitle")
        assertEquals(ToggleState.OFF, editor.commandState("format.strikethrough").toggle)
        editor.execute("format.strikethrough")
        editor.run("style.apply", "Heading1")
        assertEquals(ToggleState.ON, editor.commandState("format.strikethrough").toggle)
        editor.execute("format.clear")
        assertEquals(ToggleState.OFF, editor.commandState("format.strikethrough").toggle)
    }

    @Test
    fun `crear y modificar estilos`() {
        val editor = editorOf(paragraph("a").copy(styleId = "Mio"))
        val style = Style("Mio", "Mío", basedOn = "Normal", charFormat = CharFormat(bold = true))
        assertFalse(editor.execute("style.update", CommandArgs.StyleDefinition(style)))
        assertTrue(editor.execute("style.create", CommandArgs.StyleDefinition(style)))
        assertFalse(editor.execute("style.create", CommandArgs.StyleDefinition(style)))
        assertEquals(ToggleState.ON, editor.commandState("format.bold").toggle)
        editor.execute("style.update", CommandArgs.StyleDefinition(style.copy(charFormat = CharFormat(italic = true))))
        assertEquals(ToggleState.ON, editor.commandState("format.italic").toggle)
        for (invalid in listOf(
            style.copy(basedOn = "Mio"),
            style.copy(basedOn = "NoExiste"),
            style.copy(name = " "),
        )) {
            assertFailsWith<IllegalArgumentException> {
                editor.execute("style.update", CommandArgs.StyleDefinition(invalid))
            }
        }
        editor.execute("edit.undo")
        assertEquals(ToggleState.ON, editor.commandState("format.bold").toggle)
    }

    @Test
    fun `estilo de caracter con y sin seleccion`() {
        val editor = editor("ab")
        val style = Style("C", "C", StyleType.CHARACTER)
        editor.execute("style.create", CommandArgs.StyleDefinition(style))
        editor.select(0, 2)
        editor.run("style.apply", "C")
        editor.typeText("c")
        assertEquals("C", editor.paragraph(0).runs.last().styleId)
        editor.select(0, 0, 1)
        editor.run("style.apply", "C")
        assertEquals("C", editor.paragraph(0).runs.first().styleId)
    }

    @Test
    fun `los interruptores de paginacion se activan y se quitan`() {
        val editor = editor("uno")
        editor.select(0, 0, 0)
        fun properties() = (editor.state.document.block(0) as com.amaranto.core.model.block.Paragraph).properties
        editor.execute("para.keepLines")
        assertEquals(true, properties().keepLinesTogether)
        assertEquals(com.amaranto.core.engine.command.ToggleState.ON, editor.commandState("para.keepLines").toggle)
        editor.execute("para.keepLines")
        assertEquals(false, properties().keepLinesTogether)

        editor.execute("para.pageBreakBefore")
        assertEquals(true, properties().pageBreakBefore)
        // El control de viudas viene activo: el primer toque lo desactiva.
        assertEquals(com.amaranto.core.engine.command.ToggleState.ON, editor.commandState("para.widowControl").toggle)
        editor.execute("para.widowControl")
        assertEquals(false, properties().widowControl)
        editor.execute("para.widowControl")
        assertEquals(true, properties().widowControl)
    }
}
