package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val tallPage = smallPage.copy(size = PageSize(width = 4000, height = 6000), margins = Margins(top = 200, bottom = 200, start = 200, end = 200))

class ReservedObjectsTest {
    private fun paragraph(text: String = "") = Paragraph(if (text.isEmpty()) emptyList() else listOf(Run(text)))

    private fun pill(offsetY: Int, offsetX: Int = 0, reserve: TextReserve = TextReserve.BAND, height: Int = 600) =
        Image("forma", 800, height, wrap = TextWrap.BEHIND, offsetX = offsetX, offsetY = offsetY, reserve = reserve)

    private fun layout(vararg blocks: Block) =
        LayoutEngine(MonoMeasurer).layout(Document(listOf(Section(blocks.toList(), pageSetup = tallPage))))

    private fun images(vararg blocks: Block) = layout(*blocks).pages.flatMap { it.fragments }.filterIsInstance<ImageFragment>()

    @Test
    fun `dos filas de formas no se enciman aunque midan hacia arriba`() {
        val (first, second) = images(pill(-700), paragraph(), pill(-700), paragraph())
        assertTrue(second.bounds.top >= first.bounds.bottom - 0.01f, "${second.bounds} encima de ${first.bounds}")
    }

    @Test
    fun `las formas de una misma tanda conservan su sitio entre si`() {
        val (left, right) = images(pill(0), pill(0, offsetX = 1000), paragraph())
        assertEquals(left.bounds.top, right.bounds.top)
    }

    @Test
    fun `el texto que sigue empieza debajo de la banda`() {
        val result = layout(paragraph("antes"), pill(100), paragraph("despues"))
        val band = result.pages[0].fragments.filterIsInstance<ImageFragment>().single()
        val after = result.pages[0].fragments.filterIsInstance<TextFragment>().last()
        assertTrue(after.bounds.top >= band.bounds.bottom - 0.01f)
    }

    @Test
    fun `una banda que no cabe pasa a la hoja siguiente`() {
        val result = layout(pill(0, height = 3000), paragraph(), pill(0, height = 3000), paragraph())
        assertEquals(2, result.pages.size)
    }

    @Test
    fun `sin reserva el objeto suelto sigue sin ocupar sitio`() {
        val result = layout(pill(0, reserve = TextReserve.NONE, height = 3000), paragraph("a"))
        val text = result.pages[0].fragments.filterIsInstance<TextFragment>().single()
        val image = result.pages[0].fragments.filterIsInstance<ImageFragment>().single()
        assertTrue(text.bounds.top < image.bounds.bottom)
    }

    @Test
    fun `en linea el renglon que sostiene el dibujo no suma altura`() {
        val result = layout(pill(0, reserve = TextReserve.LINE), paragraph(), paragraph("fin"))
        val image = result.pages[0].fragments.filterIsInstance<ImageFragment>().single()
        val text = result.pages[0].fragments.filterIsInstance<TextFragment>().last()
        assertEquals(image.bounds.bottom, text.bounds.top, 0.5f)
    }

    @Test
    fun `un texto a media hoja no empuja la banda mas abajo de donde acaba`() {
        val result = layout(paragraph(), paragraph(), paragraph(), paragraph("texto"), pill(0), paragraph())
        val text = result.pages[0].fragments.filterIsInstance<TextFragment>().first { it.text == "texto" }
        val band = result.pages[0].fragments.filterIsInstance<ImageFragment>().single()
        // Solo media el espacio tras el párrafo (160 twips), no otra vez lo que ya había bajado.
        assertEquals(text.bounds.bottom + LayoutUnits.fromTwips(160), band.bounds.top, 0.5f)
    }

    @Test
    fun `los renglones que caben encima del dibujo se quedan encima`() {
        val result = layout(pill(1500), paragraph("cabe"), paragraph("fin"))
        val image = result.pages[0].fragments.filterIsInstance<ImageFragment>().single()
        val text = result.pages[0].fragments.filterIsInstance<TextFragment>().first()
        assertTrue(text.bounds.bottom <= image.bounds.top + 0.01f, "${text.bounds} debajo de ${image.bounds}")
    }
}
