package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.ParagraphProperties
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rehacer solo lo que cambió debe dar exactamente lo mismo que repartir todo el documento. */
class IncrementalLayoutTest {

    private fun describe(layout: DocumentLayout): List<List<String>> = layout.pages.map { page ->
        page.fragments.map { fragment ->
            when (fragment) {
                is TextFragment -> "T ${fragment.role} ${fragment.position} ${fragment.firstLine}-${fragment.lastLine} ${fragment.bounds} ${fragment.x} ${fragment.text}"
                is CellFragment -> "C ${fragment.position} ${fragment.bounds} ${fragment.shading}"
                is ImageFragment -> "I ${fragment.position} ${fragment.bounds}"
                is BreakFragment -> "B ${fragment.position} ${fragment.bounds}"
            }
        }
    }

    private val words = listOf("casa", "perro", "un", "la", "murciélago", "sol", "de", "cielo", "mar", "y", "tierra", "luz")

    private fun sentence(random: Random, length: Int = 3 + random.nextInt(60)) =
        List(length) { words[random.nextInt(words.size)] }.joinToString(" ")

    private fun block(random: Random): Block = when (random.nextInt(20)) {
        0 -> PageBreak
        1 -> Image("i", 600 + random.nextInt(300), 200 + random.nextInt(200), wrap = if (random.nextBoolean()) TextWrap.INLINE else TextWrap.SQUARE)
        2 -> Table(List(2) { 1000 }, List(1 + random.nextInt(8)) { r -> TableRow(List(2) { TableCell(listOf(p(sentence(random, 4)))) }) })
        else -> withNote(random, p(
            sentence(random),
            ParagraphProperties(
                keepWithNext = if (random.nextInt(8) == 0) true else null,
                keepLinesTogether = if (random.nextInt(10) == 0) true else null,
                pageBreakBefore = if (random.nextInt(30) == 0) true else null,
                spaceBefore = if (random.nextBoolean()) random.nextInt(60) else null,
                spaceAfter = if (random.nextBoolean()) random.nextInt(60) else null,
            ),
        ))
    }

    /** De vez en cuando el párrafo lleva una nota al pie en medio del texto. */
    private fun withNote(random: Random, paragraph: Paragraph): Paragraph {
        if (random.nextInt(6) != 0) return paragraph
        val mark = Run("1", field = FieldType.FOOTNOTE, note = sentence(random, 1 + random.nextInt(12)))
        val at = random.nextInt(paragraph.length + 1)
        return paragraph.replaceRange(at, at, listOf(mark))
    }

    /** Un cambio al azar que conserva la identidad de los bloques que no toca. */
    private fun edit(document: Document, random: Random): Document {
        val sectionIndex = random.nextInt(document.sections.size)
        val section = document.sections[sectionIndex]
        val blocks = section.blocks.toMutableList()
        val at = random.nextInt(blocks.size)
        when (random.nextInt(6)) {
            0, 1, 2 -> blocks[at] = (blocks[at] as? Paragraph)?.let { p(it.text + " " + sentence(random, 1 + random.nextInt(3)), it.properties) } ?: block(random)
            3 -> blocks.add(at, block(random))
            4 -> if (blocks.size > 1) blocks.removeAt(at)
            else -> blocks[at] = block(random)
        }
        return document.copy(sections = document.sections.toMutableList().also { it[sectionIndex] = section.copy(blocks = blocks) })
    }

    private fun run(seed: Long, setup: com.amaranto.core.model.page.PageSetup, sections: Int = 1, footer: Boolean = false): Pair<Int, Int> {
        val random = Random(seed)
        val footerContent = if (footer) HeaderFooter(listOf(p("pie"))) else null
        var document = Document(
            List(sections) { Section(List(60 + random.nextInt(60)) { block(random) }, setup, footer = footerContent) },
            plainStyles,
        )
        val engine = LayoutEngine(MonoMeasurer)
        engine.layout(document)
        repeat(60) { step ->
            document = edit(document, random)
            val incremental = engine.layout(document)
            val fresh = LayoutEngine(MonoMeasurer).layout(document)
            assertEquals(fresh.pages.size, incremental.pages.size, "páginas (semilla $seed, paso $step)")
            assertEquals(describe(fresh), describe(incremental), "fragmentos (semilla $seed, paso $step)")
        }
        return engine.partialCount to engine.reusedPages
    }

    @Test
    fun `editar da lo mismo que repartir todo`() {
        var partial = 0
        var reused = 0
        for (seed in 1L..25L) {
            val (a, b) = run(seed, smallPage)
            partial += a
            reused += b
        }
        assertTrue(partial > 0, "se usó la maquetación parcial")
        assertTrue(reused > 0, "se reutilizaron páginas")
    }

    @Test
    fun `con varias secciones y pie de pagina`() {
        for (seed in 100L..115L) run(seed, smallPage, sections = 3, footer = true)
    }

    @Test
    fun `con dos columnas`() {
        for (seed in 200L..210L) run(seed, smallPage.copy(columns = 2, columnGap = 100))
    }

    @Test
    fun `escribir dentro de una linea reutiliza todas las paginas menos una`() {
        val blocks = List(300) { p("parrafo $it de prueba con texto") }
        var document = documentOf(*blocks.toTypedArray())
        val engine = LayoutEngine(MonoMeasurer)
        val first = engine.layout(document)
        val section = document.sections.single()
        val edited = section.blocks.toMutableList().also { it[150] = p("parrafo 150 de prueba con texto!") }
        document = document.copy(sections = listOf(section.copy(blocks = edited)))
        val second = engine.layout(document)
        assertEquals(first.pages.size, second.pages.size)
        assertEquals(1, engine.partialCount)
        assertTrue(engine.reusedPages >= first.pages.size - 3, "reutilizadas ${engine.reusedPages} de ${first.pages.size}")
        assertEquals(describe(LayoutEngine(MonoMeasurer).layout(document)), describe(second))
    }

    @Test
    fun `sin cambios en los bloques la disposicion es la misma`() {
        val document = documentOf(p("uno"), p("dos"))
        val engine = LayoutEngine(MonoMeasurer)
        val first = engine.layout(document)
        val second = engine.layout(document.copy())
        assertEquals(first.pages.size, second.pages.size)
        assertEquals(describe(first), describe(second))
    }
}
