package com.amaranto.core.layout

import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Las notas al pie ocupan el fondo de la página donde cae su marca. */
class FootnoteLayoutTest {

    /** Contenido de 200 unidades de alto: cinco líneas de 40. */
    private val page = PageSetup(
        size = PageSize(width = 2400, height = 2900),
        margins = Margins(top = 200, bottom = 1700, start = 200, end = 200),
    )

    private fun withNote(text: String, note: String) =
        Paragraph(listOf(Run(text), Run("1", field = FieldType.FOOTNOTE, note = note)))

    private fun TextFragment.isNote() = role == TextRole.FOOTER

    @Test
    fun sinNotasCabenCincoLineas() {
        val layout = layoutOf(documentOf(p("uno"), p("dos"), p("tres"), p("cuatro"), p("cinco"), setup = page))
        assertEquals(1, layout.pages.size)
    }

    @Test
    fun laNotaSeReservaEnLaPaginaDeSuMarca() {
        val layout = layoutOf(
            documentOf(withNote("uno", "nota"), p("dos"), p("tres"), p("cuatro"), p("cinco"), setup = page),
        )
        // Separador (36) y nota (36) dejan 128 de 200: tres líneas de texto en la primera página.
        assertEquals(2, layout.pages.size)
        assertEquals(3, layout.bodyText(0).size)
        val notes = layout.pages[0].fragments.filterIsInstance<TextFragment>().filter { it.isNote() }
        assertEquals(2, notes.size)
        assertTrue(notes.last().text.endsWith("nota"))
        assertTrue(layout.pages[1].fragments.filterIsInstance<TextFragment>().none { it.isNote() })
    }

    @Test
    fun laNotaVaAlFondoSinTocarElTexto() {
        val layout = layoutOf(documentOf(withNote("uno", "nota"), setup = page))
        val notes = layout.pages[0].fragments.filterIsInstance<TextFragment>().filter { it.isNote() }
        val bodyBottom = layout.pages[0].fragments.filterIsInstance<TextFragment>().filter { !it.isNote() }.maxOf { it.bounds.bottom }
        assertTrue(notes.first().bounds.top >= bodyBottom)
        // La última nota termina justo en el borde inferior del contenido.
        assertEquals(40f + 200f, notes.last().bounds.bottom, 0.01f)
    }

    @Test
    fun unaMarcaEnLaSegundaPaginaLlevaSuNotaAllí() {
        val layout = layoutOf(
            documentOf(p("a"), p("b"), p("c"), p("d"), p("e"), withNote("f", "otra"), setup = page),
        )
        assertEquals(2, layout.pages.size)
        assertTrue(layout.pages[0].fragments.filterIsInstance<TextFragment>().none { it.isNote() })
        assertTrue(layout.pages[1].fragments.filterIsInstance<TextFragment>().any { it.isNote() && it.text.endsWith("otra") })
    }

    @Test
    fun dosNotasDeLaMismaPaginaComparteUnSoloSeparador() {
        val layout = layoutOf(documentOf(withNote("uno", "a"), withNote("dos", "b"), setup = page))
        val notes = layout.pages[0].fragments.filterIsInstance<TextFragment>().filter { it.isNote() }
        assertEquals(3, notes.size)
    }
}
