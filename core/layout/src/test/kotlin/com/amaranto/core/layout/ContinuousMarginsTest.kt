package com.amaranto.core.layout

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.Document
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals

private val roomyPage = smallPage.copy(size = PageSize(width = 2400, height = 9000), margins = Margins(top = 200, bottom = 200, start = 200, end = 200))

class ContinuousMarginsTest {
    private fun paragraph(text: String) = Paragraph(listOf(Run(text)))

    private fun pagesOf(top: Int, columns: Int = 1, startMargin: Int? = null): Int {
        val margins = roomyPage.margins
        val first = Section(listOf(paragraph("a")), pageSetup = roomyPage)
        val setup = roomyPage.copy(
            margins = margins.copy(top = top, start = startMargin ?: margins.start),
            columns = columns,
            columnGap = 100,
        )
        val second = Section(listOf(paragraph("b")), pageSetup = setup, continuous = true)
        return LayoutEngine(MonoMeasurer).layout(Document(listOf(first, second))).pages.size
    }

    @Test
    fun `el margen de arriba distinto no saca a una seccion continua de la hoja`() {
        assertEquals(1, pagesOf(top = roomyPage.margins.top + 600))
    }

    @Test
    fun `otro numero de columnas tampoco la saca de la hoja`() {
        assertEquals(1, pagesOf(top = roomyPage.margins.top, columns = 2))
    }

    @Test
    fun `un ancho de texto distinto si abre otra hoja`() {
        assertEquals(2, pagesOf(top = roomyPage.margins.top, startMargin = roomyPage.margins.start + 400))
    }
}
