package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandArgs.SheetPlace
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SheetCommandsTest {
    private fun twoSheets(): Editor {
        val editor = editor("Uno", "Dos")
        editor.select(1, 0)
        editor.execute("pagina.saltoSeccion")
        check(editor.document.sections.size == 2)
        return editor
    }

    @Test
    fun `una hoja nueva despues de la actual lleva su orientacion y su papel`() {
        val editor = editor("Uno")
        assertTrue(editor.execute("hoja.insertar", CommandArgs.NewSheet(SheetPlace.AFTER, Orientation.LANDSCAPE, PageSize.A4)))
        assertEquals(2, editor.document.sections.size)
        assertEquals(Orientation.LANDSCAPE, editor.state.pageSetup.orientation)
        assertEquals(PageSize.A4, editor.state.pageSetup.size)
        assertEquals(at(1, 0), editor.cursor)
    }

    @Test
    fun `una hoja nueva puede ir antes o al final`() {
        val editor = twoSheets()
        editor.select(0, 0)
        editor.execute("hoja.insertar", CommandArgs.NewSheet(SheetPlace.BEFORE, Orientation.PORTRAIT, PageSize.LETTER))
        assertEquals(3, editor.document.sections.size)
        assertEquals(at(0, 0), editor.cursor)
        editor.execute("hoja.insertar", CommandArgs.NewSheet(SheetPlace.END, Orientation.PORTRAIT, PageSize.LEGAL))
        assertEquals(4, editor.document.sections.size)
        assertEquals(PageSize.LEGAL, editor.document.sections.last().pageSetup.size)
    }

    @Test
    fun `subir una hoja cambia el orden y deshacer lo devuelve`() {
        val editor = twoSheets()
        assertTrue(editor.execute("hoja.mover", CommandArgs.Number(-1)))
        assertEquals(listOf("Dos", "Uno"), editor.texts.filter { it.isNotEmpty() })
        assertEquals(at(0, 0), editor.cursor)
        editor.execute("edicion.deshacer")
        assertEquals(listOf("Uno", "Dos"), editor.texts.filter { it.isNotEmpty() })
    }

    @Test
    fun `no se sube la primera hoja ni se baja la ultima`() {
        val editor = twoSheets()
        editor.select(0, 0)
        assertFalse(editor.execute("hoja.mover", CommandArgs.Number(-1)))
        editor.select(editor.document.blockCount - 1, 0)
        assertFalse(editor.execute("hoja.mover", CommandArgs.Number(1)))
    }

    @Test
    fun `configurar solo esta hoja no toca las otras`() {
        val editor = twoSheets()
        val margins = Margins(720, 720, 720, 720)
        editor.execute("pagina.configurarHoja", CommandArgs.SheetSettings(margins, Orientation.LANDSCAPE, PageSize.A4, false))
        assertEquals(Orientation.LANDSCAPE, editor.document.sections[1].pageSetup.orientation)
        assertEquals(Orientation.PORTRAIT, editor.document.sections[0].pageSetup.orientation)
    }

    @Test
    fun `configurar todo el documento cambia todas las hojas`() {
        val editor = twoSheets()
        editor.execute("pagina.configurarHoja", CommandArgs.SheetSettings(Margins(720, 720, 720, 720), Orientation.LANDSCAPE, PageSize.A4, true))
        assertTrue(editor.document.sections.all { it.pageSetup.size == PageSize.A4 && it.pageSetup.orientation == Orientation.LANDSCAPE })
    }

    @Test
    fun `restablecer deja papel carta vertical`() {
        val editor = twoSheets()
        editor.execute("pagina.configurarHoja", CommandArgs.SheetSettings(Margins(720, 720, 720, 720), Orientation.LANDSCAPE, PageSize.A4, true))
        editor.execute("pagina.restablecer", CommandArgs.SheetReset(true))
        assertTrue(editor.document.sections.all { it.pageSetup.size == PageSize.LETTER && it.pageSetup.orientation == Orientation.PORTRAIT })
    }

    @Test
    fun `unos margenes que no caben se rechazan`() {
        val editor = editor("Uno")
        val huge = Margins(9000, 9000, 9000, 9000)
        assertFalse(editor.execute("pagina.configurarHoja", CommandArgs.SheetSettings(huge, Orientation.PORTRAIT, PageSize.LETTER, false)))
    }
}
