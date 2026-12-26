package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageColumn
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.ParagraphProperties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SectionColumnsTest {
    private val sheet = smallPage.copy(size = PageSize(width = 2400, height = 6000), margins = Margins(200, 200, 200, 200))

    private fun paragraph(text: String, breaks: Boolean = false) =
        Paragraph(listOf(Run(text)), properties = ParagraphProperties(columnBreakBefore = if (breaks) true else null))

    private val two = sheet.copy(columns = 2, unevenColumns = listOf(PageColumn(600, 100), PageColumn(1300, 0)))

    private fun texts() = LayoutEngine(MonoMeasurer).layout(
        Document(
            listOf(
                Section(listOf(paragraph("arriba")), pageSetup = sheet),
                Section(listOf(paragraph("uno"), paragraph("dos", breaks = true)), pageSetup = two, continuous = true),
                Section(listOf(paragraph("abajo")), pageSetup = sheet, continuous = true),
            ),
        ),
    ).pages.single().fragments.filterIsInstance<TextFragment>().associateBy { it.text }

    @Test
    fun `una seccion continua pone sus columnas en la misma hoja`() {
        val texts = texts()
        val one = texts.getValue("uno")
        val next = texts.getValue("dos")
        assertEquals(one.bounds.top, next.bounds.top, 0.5f)
        assertEquals(one.bounds.left + LayoutUnits.fromTwips(700), next.bounds.left, 0.5f)
    }

    @Test
    fun `lo que sigue a las columnas empieza debajo de la mas larga y a todo el ancho`() {
        val texts = texts()
        val below = texts.getValue("abajo")
        assertTrue(below.bounds.top >= texts.getValue("dos").bounds.bottom - 0.5f)
        assertEquals(texts.getValue("arriba").bounds.left, below.bounds.left, 0.5f)
    }
}
