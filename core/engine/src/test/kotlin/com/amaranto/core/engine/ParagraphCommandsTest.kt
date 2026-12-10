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

    private fun Editor.selectAll() = execute("seleccion.todo")

    @Test
    fun `alineacion con estado mixto`() {
        val editor = editor("a", "b")
        editor.select(0, 0)
        editor.execute("parrafo.centrar")
        assertEquals(ToggleState.ON, editor.commandState("parrafo.centrar").toggle)
        editor.selectAll()
        assertEquals(ToggleState.MIXED, editor.commandState("parrafo.centrar").toggle)
        for ((id, value) in listOf(
            "parrafo.alinearDerecha" to Alignment.END,
            "parrafo.justificar" to Alignment.JUSTIFY,
            "parrafo.alinearIzquierda" to Alignment.START,
        )) {
            editor.execute(id)
            assertEquals(listOf(value, value), listOf(0, 1).map { editor.paragraph(it).properties.alignment })
        }
    }

    @Test
    fun `una seleccion que termina al inicio de un parrafo no lo incluye`() {
        val editor = editor("a", "b")
        editor.select(at(0, 0), at(1, 0))
        editor.execute("parrafo.centrar")
        assertNull(editor.paragraph(1).properties.alignment)
    }

    @Test
    fun `sangria`() {
        val editor = editor("a")
        assertFalse(editor.execute("parrafo.reducirSangria"))
        editor.execute("parrafo.aumentarSangria")
        editor.execute("parrafo.aumentarSangria")
        assertEquals(1440, editor.paragraph(0).properties.indentStart)
        editor.execute("parrafo.reducirSangria")
        assertEquals(720, editor.paragraph(0).properties.indentStart)
    }

    @Test
    fun `medidas de parrafo`() {
        val editor = editor("a", "b")
        editor.selectAll()
        val values = mapOf(
            "parrafo.interlineado" to 360,
            "parrafo.espacioAntes" to 100,
            "parrafo.espacioDespues" to 200,
            "parrafo.sangriaIzquierda" to 300,
            "parrafo.sangriaDerecha" to 400,
            "parrafo.sangriaPrimeraLinea" to -200,
        )
        values.forEach { (id, value) ->
            editor.run(id, value)
            assertEquals(value.toString(), editor.commandState(id).value, id)
        }
        editor.select(0, 0)
        editor.run("parrafo.espacioAntes", 0)
        editor.selectAll()
        assertTrue(editor.commandState("parrafo.espacioAntes").mixed)
        assertFailsWith<IllegalArgumentException> { editor.run("parrafo.interlineado", 10) }
    }

    @Test
    fun `vinetas se activan y desactivan`() {
        val editor = editor("a", "b")
        editor.selectAll()
        editor.execute("parrafo.vinetas")
        assertEquals(listOf("•", "•"), editor.labels())
        assertEquals(ToggleState.ON, editor.commandState("parrafo.vinetas").toggle)
        editor.execute("parrafo.numeracion")
        assertEquals(listOf("1.", "2."), editor.labels())
        editor.execute("parrafo.numeracion")
        assertEquals(emptyList(), editor.labels())
        editor.execute("parrafo.letras")
        assertEquals(listOf("a)", "b)"), editor.labels())
    }

    @Test
    fun `una lista continua la anterior del mismo tipo`() {
        val editor = editor("a", "b")
        editor.select(0, 0)
        editor.execute("parrafo.numeracion")
        editor.select(1, 0)
        editor.execute("parrafo.numeracion")
        assertEquals(listOf("1.", "2."), editor.labels())
        assertEquals(1, editor.document.numbering.instances.size)
    }

    @Test
    fun `tabulador cambia el nivel dentro de una lista`() {
        val editor = editor("a")
        editor.execute("parrafo.numeracion")
        editor.execute("parrafo.aumentarSangria")
        assertEquals(1, editor.paragraph(0).properties.numbering?.level)
        editor.execute("parrafo.reducirSangria")
        assertFalse(editor.execute("parrafo.reducirSangria"))
        assertEquals(0, editor.paragraph(0).properties.numbering?.level)
    }

    @Test
    fun `reiniciar numeracion desde el parrafo actual`() {
        val editor = editor("a", "b", "c")
        assertFalse(editor.commandState("parrafo.reiniciarNumeracion").enabled)
        editor.selectAll()
        editor.execute("parrafo.numeracion")
        editor.select(1, 0)
        editor.execute("parrafo.reiniciarNumeracion")
        assertEquals(listOf("1.", "1.", "2."), editor.labels())
        editor.run("parrafo.reiniciarNumeracion", 7)
        assertEquals(listOf("1.", "7.", "8."), editor.labels())
        assertFailsWith<IllegalArgumentException> { editor.run("parrafo.reiniciarNumeracion", -1) }
    }

    @Test
    fun `lista de esquema con niveles y formato propio por nivel`() {
        val editor = editor("a", "b", "c")
        editor.selectAll()
        editor.execute("parrafo.listaMultinivel")
        editor.select(1, 0)
        editor.execute("parrafo.aumentarSangria")
        assertEquals(listOf("1.", "1.1.", "2."), editor.labels())
        editor.execute("parrafo.formatoLista", CommandArgs.Text("a)"))
        assertEquals(listOf("1.", "a)", "2."), editor.labels())
        editor.select(0, 0)
        editor.execute("parrafo.formatoLista", CommandArgs.Text("I."))
        assertEquals(listOf("I.", "a)", "II."), editor.labels())
        assertFalse(editor.execute("parrafo.formatoLista", CommandArgs.Text("???")))
        editor.select(2, 0)
        editor.execute("parrafo.formatoLista", CommandArgs.Text("➤"))
        assertEquals(listOf("➤", "a)", "➤"), editor.labels())
    }

    @Test
    fun `formato propio con tipo y texto`() {
        val editor = editor("a", "b")
        editor.selectAll()
        editor.execute("parrafo.numeracion")
        editor.execute("parrafo.formatoLista", CommandArgs.Text("1\tArtículo %n:"))
        assertEquals(listOf("Artículo 1:", "Artículo 2:"), editor.labels())
        editor.execute("parrafo.formatoLista", CommandArgs.Text("a\t(%n)"))
        assertEquals(listOf("(a)", "(b)"), editor.labels())
        editor.execute("parrafo.formatoLista", CommandArgs.Text("I\tParte"))
        assertEquals(listOf("Parte I", "Parte II"), editor.labels())
        // Formatos que no valen: tipo desconocido, sin texto, con «%» suelto, muy largo.
        for (bad in listOf("x\t%n", "1\t", "1\t100%2", "1\t" + "x".repeat(30), "sin tabulador")) {
            assertFalse(editor.execute("parrafo.formatoLista", CommandArgs.Text(bad)), bad)
        }
        assertEquals(listOf("Parte I", "Parte II"), editor.labels())
    }

    @Test
    fun `formato solo en los parrafos elegidos no toca el resto`() {
        val editor = editor("a", "b", "c", "d")
        editor.selectAll()
        editor.execute("parrafo.numeracion")
        editor.select(1, 0)
        editor.execute("parrafo.formatoListaSoloAqui", CommandArgs.Text("a)"))
        assertEquals(listOf("1.", "a)", "2.", "3."), editor.labels())
        assertEquals(2, editor.document.numbering.abstracts.size)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("1.", "2.", "3.", "4."), editor.labels())
    }

    @Test
    fun `formato solo aqui con varios parrafos seguidos comparte la copia`() {
        val editor = editor("a", "b", "c", "d")
        editor.selectAll()
        editor.execute("parrafo.numeracion")
        editor.select(at(1, 0), at(2, 1))
        editor.execute("parrafo.formatoListaSoloAqui", CommandArgs.Text("I."))
        assertEquals(listOf("1.", "I.", "II.", "2."), editor.labels())
        assertEquals(2, editor.document.numbering.abstracts.size)
        editor.select(0, 0)
        assertFalse(editor.execute("parrafo.formatoListaSoloAqui", CommandArgs.Text("???")))
    }

    @Test
    fun `formato de lista no se ofrece fuera de una lista`() {
        val editor = editor("a")
        assertFalse(editor.commandState("parrafo.formatoLista").enabled)
    }

    @Test
    fun `quitar una numeracion que viene del estilo`() {
        val editor = editor("a")
        editor.execute("parrafo.vinetas")
        val numId = editor.paragraph(0).properties.numbering!!.numId
        val style = Style("Lista", "Lista", paragraphProperties = ParagraphProperties(numbering = NumberingRef(numId)))
        editor.execute("estilo.crear", CommandArgs.StyleDefinition(style))
        editor.select(0, 0)
        editor.execute("parrafo.vinetas")
        editor.run("estilo.aplicar", "Lista")
        assertEquals(listOf("•"), editor.labels())
        editor.execute("parrafo.vinetas")
        assertEquals(NumberingRef(0), editor.paragraph(0).properties.numbering)
        assertEquals(emptyList(), editor.labels())
        editor.execute("parrafo.vinetas")
        assertEquals(listOf("•"), editor.labels())
    }

    @Test
    fun `aplicar estilo de parrafo limpia el formato directo de parrafo`() {
        val editor = editor("a", "b")
        editor.selectAll()
        editor.execute("parrafo.centrar")
        editor.run("estilo.aplicar", "Heading1")
        assertEquals("Heading1", editor.commandState("estilo.aplicar").value)
        assertNull(editor.paragraph(0).properties.alignment)
        assertFalse(editor.run("estilo.aplicar", "NoExiste"))
    }

    @Test
    fun `aplicar un estilo no pone ni quita el tachado`() {
        val editor = editor("a")
        editor.selectAll()
        editor.run("estilo.aplicar", "Subtitle")
        assertEquals(ToggleState.OFF, editor.commandState("formato.tachado").toggle)
        editor.execute("formato.tachado")
        editor.run("estilo.aplicar", "Heading1")
        assertEquals(ToggleState.ON, editor.commandState("formato.tachado").toggle)
        editor.execute("formato.borrarFormato")
        assertEquals(ToggleState.OFF, editor.commandState("formato.tachado").toggle)
    }

    @Test
    fun `crear y modificar estilos`() {
        val editor = editorOf(paragraph("a").copy(styleId = "Mio"))
        val style = Style("Mio", "Mío", basedOn = "Normal", charFormat = CharFormat(bold = true))
        assertFalse(editor.execute("estilo.actualizar", CommandArgs.StyleDefinition(style)))
        assertTrue(editor.execute("estilo.crear", CommandArgs.StyleDefinition(style)))
        assertFalse(editor.execute("estilo.crear", CommandArgs.StyleDefinition(style)))
        assertEquals(ToggleState.ON, editor.commandState("formato.negrita").toggle)
        editor.execute("estilo.actualizar", CommandArgs.StyleDefinition(style.copy(charFormat = CharFormat(italic = true))))
        assertEquals(ToggleState.ON, editor.commandState("formato.cursiva").toggle)
        for (invalid in listOf(
            style.copy(basedOn = "Mio"),
            style.copy(basedOn = "NoExiste"),
            style.copy(name = " "),
        )) {
            assertFailsWith<IllegalArgumentException> {
                editor.execute("estilo.actualizar", CommandArgs.StyleDefinition(invalid))
            }
        }
        editor.execute("edicion.deshacer")
        assertEquals(ToggleState.ON, editor.commandState("formato.negrita").toggle)
    }

    @Test
    fun `estilo de caracter con y sin seleccion`() {
        val editor = editor("ab")
        val style = Style("C", "C", StyleType.CHARACTER)
        editor.execute("estilo.crear", CommandArgs.StyleDefinition(style))
        editor.select(0, 2)
        editor.run("estilo.aplicar", "C")
        editor.typeText("c")
        assertEquals("C", editor.paragraph(0).runs.last().styleId)
        editor.select(0, 0, 1)
        editor.run("estilo.aplicar", "C")
        assertEquals("C", editor.paragraph(0).runs.first().styleId)
    }

    @Test
    fun `los interruptores de paginacion se activan y se quitan`() {
        val editor = editor("uno")
        editor.select(0, 0, 0)
        fun properties() = (editor.state.document.block(0) as com.amaranto.core.model.block.Paragraph).properties
        editor.execute("parrafo.lineasJuntas")
        assertEquals(true, properties().keepLinesTogether)
        assertEquals(com.amaranto.core.engine.command.ToggleState.ON, editor.commandState("parrafo.lineasJuntas").toggle)
        editor.execute("parrafo.lineasJuntas")
        assertEquals(false, properties().keepLinesTogether)

        editor.execute("parrafo.saltoAntes")
        assertEquals(true, properties().pageBreakBefore)
        // El control de viudas viene activo: el primer toque lo desactiva.
        assertEquals(com.amaranto.core.engine.command.ToggleState.ON, editor.commandState("parrafo.controlViudas").toggle)
        editor.execute("parrafo.controlViudas")
        assertEquals(false, properties().widowControl)
        editor.execute("parrafo.controlViudas")
        assertEquals(true, properties().widowControl)
    }
}
