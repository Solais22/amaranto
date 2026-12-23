package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PageDecorationsTest {
    private val sheet = smallPage.copy(size = PageSize(width = 4000, height = 6000))
    private val frame = Image("forma-libre", 1000, 2000, wrap = TextWrap.BEHIND, offsetX = 500, offsetY = 300, fromPageTop = true)

    private fun decorations(document: Document, page: Int) =
        LayoutEngine(MonoMeasurer).layout(document).pages[page].fragments.filterIsInstance<ImageFragment>().filter { it.decoration }

    @Test
    fun `un adorno de encabezado se coloca desde la esquina de la hoja y va detras de todo`() {
        val section = Section(listOf(Paragraph()), pageSetup = sheet, header = HeaderFooter(emptyList(), listOf(frame)))
        val layout = LayoutEngine(MonoMeasurer).layout(Document(listOf(section)))
        val first = layout.pages[0].fragments.first()
        assertTrue(first is ImageFragment && first.decoration)
        assertEquals(LayoutUnits.fromTwips(500), first.bounds.left, 0.01f)
        assertEquals(LayoutUnits.fromTwips(300), first.bounds.top, 0.01f)
        assertEquals(LayoutUnits.fromTwips(1000), first.bounds.right - first.bounds.left, 0.01f)
    }

    @Test
    fun `el adorno de la primera pagina solo sale en la primera`() {
        val lines = List(40) { Paragraph(listOf(com.amaranto.core.model.block.Run("línea $it"))) }
        val section = Section(
            lines, pageSetup = sheet, differentFirstPage = true,
            firstHeader = HeaderFooter(emptyList(), listOf(frame)),
        )
        val document = Document(listOf(section))
        assertEquals(1, decorations(document, 0).size)
        assertEquals(0, decorations(document, 1).size)
    }

    @Test
    fun `un adorno no se puede salir de la hoja`() {
        val far = frame.copy(offsetX = 9000, offsetY = 9000)
        val section = Section(listOf(Paragraph()), pageSetup = sheet, header = HeaderFooter(emptyList(), listOf(far)))
        val bounds = decorations(Document(listOf(section)), 0).single().bounds
        assertTrue(bounds.right <= LayoutUnits.fromTwips(4000) + 0.01f)
        assertTrue(bounds.bottom <= LayoutUnits.fromTwips(6000) + 0.01f)
    }
}
