package com.amaranto.core.layout

import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.HeaderFooter
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Los campos de total de páginas y de fecha de encabezados y pies. */
class PageFieldsTest {

    private fun footerOf(vararg runs: Run) = HeaderFooter(listOf(Paragraph(runs.toList())))

    private fun footerTexts(layout: DocumentLayout): List<String> = layout.pages.map { page ->
        page.fragments.filterIsInstance<TextFragment>().single { it.role == TextRole.FOOTER }.text
    }

    private fun document(footer: HeaderFooter) = documentOf(p("a"), p("b"), p("c"), p("d"), p("e"), p("f")).let {
        it.copy(sections = it.sections.map { section -> section.copy(footer = footer) })
    }

    private fun engineOn(date: LocalDate) = LayoutEngine(MonoMeasurer).also { it.today = { date } }

    @Test
    fun `el pie muestra la pagina y el total en cada pagina`() {
        val footer = footerOf(
            Run("Página "), Run("1", field = FieldType.PAGE_NUMBER), Run(" de "), Run("1", field = FieldType.TOTAL_PAGES),
        )
        val layout = LayoutEngine(MonoMeasurer).layout(document(footer))
        val total = layout.pages.size
        assertEquals((1..total).map { "Página $it de $total" }, footerTexts(layout))
    }

    @Test
    fun `la fecha de hoy sale en espanol y cambia con el dia`() {
        val footer = footerOf(Run("", field = FieldType.TODAY))
        val doc = document(footer)
        assertEquals("9 de diciembre de 2026", footerTexts(engineOn(LocalDate.of(2026, 12, 9)).layout(doc)).first())
        assertEquals("1 de enero de 2027", footerTexts(engineOn(LocalDate.of(2027, 1, 1)).layout(doc)).first())
    }

    @Test
    fun `al escribir con total de paginas se rehace todo y el total no queda viejo`() {
        val footer = footerOf(Run("de "), Run("1", field = FieldType.TOTAL_PAGES))
        val engine = LayoutEngine(MonoMeasurer)
        val first = engine.layout(document(footer))
        val longer = document(footer).let { d ->
            val section = d.sections.first()
            d.copy(sections = listOf(section.copy(blocks = section.blocks + List(12) { p("x$it") })))
        }
        val second = engine.layout(longer)
        assertEquals(List(second.pages.size) { "de ${second.pages.size}" }, footerTexts(second))
        assertEquals(List(first.pages.size) { "de ${first.pages.size}" }, footerTexts(first))
    }
}
