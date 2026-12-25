package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.ParagraphProperties
import kotlin.test.Test
import kotlin.test.assertEquals

/** El espaciado contextual quita el espacio entre dos párrafos contiguos del mismo estilo. */
private val tallPage = smallPage.copy(size = PageSize(width = 2400, height = 9000), margins = Margins(top = 200, bottom = 200, start = 200, end = 200))

class ContextualSpacingTest {
    private fun paragraph(text: String, style: String, contextual: Boolean?) = Paragraph(
        listOf(Run(text)),
        styleId = style,
        properties = ParagraphProperties(spaceBefore = 100, spaceAfter = 240, contextualSpacing = contextual),
    )

    /** La distancia desde arriba del primer párrafo hasta arriba del segundo. */
    private fun gap(first: Paragraph, second: Paragraph): Float {
        val document = Document(listOf(Section(listOf(first, second), pageSetup = tallPage)))
        val tops = LayoutEngine(MonoMeasurer).layout(document).pages[0].fragments
            .filterIsInstance<TextFragment>().map { it.bounds.top }
        return tops[1] - tops[0]
    }

    @Test
    fun `dos parrafos del mismo estilo quedan pegados`() {
        val apart = gap(paragraph("a", "Lista", null), paragraph("b", "Lista", null))
        val tight = gap(paragraph("a", "Lista", true), paragraph("b", "Lista", true))
        // Se pierden el espacio de después del primero y el de antes del segundo.
        assertEquals(LayoutUnits.fromTwips(240 + 100), apart - tight, 0.01f)
    }

    @Test
    fun `con estilos distintos el espacio se conserva`() {
        val apart = gap(paragraph("a", "Lista", null), paragraph("b", "Otro", null))
        val different = gap(paragraph("a", "Lista", true), paragraph("b", "Otro", true))
        assertEquals(apart, different, 0.01f)
    }

    @Test
    fun `una seccion continua sigue en la misma hoja y una normal abre otra`() {
        fun pagesOf(continuous: Boolean): Int {
            val a = Section(listOf(paragraph("a", "p", null)), pageSetup = tallPage)
            val b = Section(listOf(paragraph("b", "p", null)), pageSetup = tallPage, continuous = continuous)
            return LayoutEngine(MonoMeasurer).layout(Document(listOf(a, b))).pages.size
        }
        assertEquals(1, pagesOf(true))
        assertEquals(2, pagesOf(false))
    }

    @Test
    fun `el interlineado exacto fija la altura de la linea`() {
        fun height(exact: Int?): Float {
            val p = Paragraph(listOf(Run("a")), properties = ParagraphProperties(lineExact = exact))
            val document = Document(listOf(Section(listOf(p), pageSetup = tallPage)))
            val line = LayoutEngine(MonoMeasurer).layout(document).pages[0].fragments.filterIsInstance<TextFragment>().single().bounds
            return line.bottom - line.top
        }
        // Una línea exacta de 100 twips es más baja que la sencilla.
        assert(height(100) < height(null))
    }

    @Test
    fun `una linea exacta mucho mayor que la letra no se recorta a tres veces`() {
        val p = Paragraph(listOf(Run("a", com.amaranto.core.model.style.CharFormat(fontSizeHalfPoints = 10))), properties = ParagraphProperties(lineExact = 600))
        val document = Document(listOf(Section(listOf(p), pageSetup = tallPage)))
        val line = LayoutEngine(MonoMeasurer).layout(document).pages[0].fragments.filterIsInstance<TextFragment>().single().bounds
        // 600 twips son 30 puntos: la línea no puede quedar en tres veces una letra de 5 puntos.
        assert(line.bottom - line.top > 20f)
    }
}
