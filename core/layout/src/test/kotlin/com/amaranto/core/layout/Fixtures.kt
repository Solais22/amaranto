package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.text.codePointLength

/**
 * Medidor de ancho fijo: cada carácter ocupa medio cuerpo y cada línea mide un cuerpo.
 * Corta después de los espacios, como un editor real.
 */
object MonoMeasurer : ParagraphMeasurer {
    override fun measure(request: ParagraphRequest): MeasuredParagraph {
        val size = request.runs.firstOrNull()?.style?.size ?: request.emptyStyle.size
        val advance = size / 2
        val codePoints = request.text.codePoints().toArray()
        val lines = ArrayList<LineMetrics>()
        var start = 0
        do {
            val indent = if (lines.isEmpty()) request.firstLineIndent else request.otherLinesIndent
            val beside = lines.size < request.wrapLines
            val rowTop = lines.size * size * request.lineSpacing
            val contour = request.wrapContour
            val taken = when {
                !beside -> 0f
                contour != null -> contour.insetFor(rowTop, rowTop + size * request.lineSpacing)
                else -> request.wrapStart + request.wrapEnd
            }
            val capacity = maxOf(1, ((request.width - indent - taken) / advance).toInt())
            var end = minOf(codePoints.size, start + capacity)
            if (end < codePoints.size) {
                val space = (end - 1 downTo start).firstOrNull { codePoints[it] == ' '.code }
                if (space != null) end = space + 1
            }
            val top = lines.size * size * request.lineSpacing
            lines.add(LineMetrics(start, end, top, top + size * request.lineSpacing, top + size * 0.8f))
            start = end
        } while (start < codePoints.size)

        return object : MeasuredParagraph {
            override val lines: List<LineMetrics> = lines
            override val height: Float = lines.last().bottom
            override fun caretX(line: Int, offset: Int): Float {
                val indent = if (line == 0) request.firstLineIndent else request.otherLinesIndent
                val rowTop = line * size * request.lineSpacing
                val contour = request.wrapContour
                val shift = when {
                    line >= request.wrapLines -> 0f
                    contour != null -> contour.startFor(rowTop, rowTop + size * request.lineSpacing)
                    else -> request.wrapStart
                }
                return indent + shift + (offset - lines[line].start) * advance
            }
        }
    }
}

/** Estilos sin espacios ni interlineado extra para que las cuentas sean redondas. */
val plainStyles = StyleSheet(
    mapOf(StyleSheet.NORMAL to Style(StyleSheet.NORMAL, "Normal", paragraphProperties = ParagraphProperties())),
    defaultCharFormat = StyleSheet.DEFAULT_CHAR.copy(fontSizeHalfPoints = 20),
)

/**
 * Hoja pequeña: contenido de 400 × 100 unidades. Con letra de 40 unidades (10 pt, avance 20)
 * caben 20 caracteres por línea y 2 líneas por página.
 */
val smallPage = PageSetup(
    size = PageSize(width = 2400, height = 2900),
    margins = Margins(top = 200, bottom = 2200, start = 200, end = 200),
)

fun p(text: String, properties: ParagraphProperties = ParagraphProperties()) =
    Paragraph(if (text.isEmpty()) emptyList() else listOf(Run(text)), properties = properties)

fun documentOf(vararg blocks: Block, setup: PageSetup = smallPage) =
    Document(listOf(Section(blocks.toList(), setup)), plainStyles)

fun layoutOf(document: Document) = LayoutEngine(MonoMeasurer).layout(document)

fun DocumentLayout.bodyText(page: Int): List<String> =
    pages[page].fragments.filterIsInstance<TextFragment>().filter { it.role == TextRole.BODY }.map { fragment ->
        val lines = fragment.measured.lines
        val from = fragment.text.offsetByCodePoints(0, lines[fragment.firstLine].start)
        val to = fragment.text.offsetByCodePoints(0, lines[fragment.lastLine].end.coerceAtMost(fragment.text.codePointLength))
        fragment.text.substring(from, to)
    }
