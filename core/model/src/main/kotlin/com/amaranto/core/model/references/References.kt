package com.amaranto.core.model.references

import com.amaranto.core.model.Document
import com.amaranto.core.model.Outline
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop

/** Índice y leyendas: estilos propios, creación de entradas y renumeración. */
object References {
    const val TOC_TITLE = "TOCHeading"
    const val CAPTION = "Caption"
    const val TOC_LEVELS = 3
    const val NOTES_TITLE = "NoteHeading"
    const val NOTE = "Note"

    /** Sangría por nivel del índice, en twips. */
    private const val TOC_INDENT = 360

    fun tocStyleId(level: Int): String = "TOC${level + 1}"

    /** Etiquetas admitidas en las leyendas. */
    val CaptionLabels: List<String> = listOf("Figura", "Tabla", "Ilustración")

    private val CaptionPattern = Regex("^(\\p{L}+) (\\d+)$")

    /** Añade al documento los estilos del índice y de las leyendas que le falten. */
    fun withStyles(document: Document): Document {
        var sheet = document.styles
        fun ensure(style: Style) {
            if (sheet[style.id] == null) sheet = sheet.put(style)
        }
        ensure(
            Style(
                id = TOC_TITLE, name = "Título del índice", basedOn = StyleSheet.NORMAL, nextStyleId = StyleSheet.NORMAL,
                charFormat = CharFormat(bold = true, fontSizeHalfPoints = 32, color = 0xFF2F4F9E.toInt()),
                paragraphProperties = ParagraphProperties(spaceAfter = 120),
            ),
        )
        for (level in 0 until TOC_LEVELS) {
            ensure(
                Style(
                    id = tocStyleId(level), name = "Índice ${level + 1}", basedOn = StyleSheet.NORMAL,
                    nextStyleId = StyleSheet.NORMAL,
                    charFormat = if (level == 0) CharFormat(bold = true) else CharFormat(),
                    paragraphProperties = ParagraphProperties(indentStart = level * TOC_INDENT, spaceAfter = 60),
                ),
            )
        }
        ensure(
            Style(
                id = CAPTION, name = "Leyenda", basedOn = StyleSheet.NORMAL, nextStyleId = StyleSheet.NORMAL,
                charFormat = CharFormat(italic = true, fontSizeHalfPoints = 18, color = 0xFF5A5A6E.toInt()),
                paragraphProperties = ParagraphProperties(spaceBefore = 40, spaceAfter = 200),
            ),
        )
        ensure(
            Style(
                id = NOTES_TITLE, name = "Título de notas", basedOn = StyleSheet.NORMAL, nextStyleId = NOTE,
                charFormat = CharFormat(bold = true, fontSizeHalfPoints = 24),
                paragraphProperties = ParagraphProperties(spaceBefore = 360, spaceAfter = 80),
            ),
        )
        ensure(
            Style(
                id = NOTE, name = "Nota", basedOn = StyleSheet.NORMAL, nextStyleId = NOTE,
                charFormat = CharFormat(fontSizeHalfPoints = 18),
                paragraphProperties = ParagraphProperties(spaceAfter = 40),
            ),
        )
        return if (sheet === document.styles) document else document.copy(styles = sheet)
    }

    private fun isTocBlock(block: Block): Boolean =
        block is Paragraph && (block.styleId == TOC_TITLE || block.styleId.startsWith("TOC") && block.styleId.drop(3).toIntOrNull() != null)

    /** Rango de bloques [desde, hasta) que ocupa el índice, o null si no hay. */
    fun tocRange(document: Document): IntRange? {
        val blocks = document.blocks
        val first = blocks.indexOfFirst(::isTocBlock)
        if (first < 0) return null
        var end = first
        while (end < blocks.size && isTocBlock(blocks[end])) end++
        return first until end
    }

    /**
     * Párrafos del índice actual: título y una entrada por cada título del documento. Con [pages]
     * (la página de cada título, en orden) cada entrada termina en un tabulador con puntos y su
     * número, alineado al margen derecho de [width] twips.
     */
    fun tocParagraphs(document: Document, pages: List<Int>? = null, width: Int = 0): List<Paragraph> {
        val headings = Outline.of(document).filter { it.level < TOC_LEVELS }
        val result = ArrayList<Paragraph>(headings.size + 1)
        result.add(Paragraph(listOf(Run("Índice")), styleId = TOC_TITLE))
        if (headings.isEmpty()) {
            result.add(Paragraph(listOf(Run("Aún no hay títulos. Aplica un estilo de título y actualiza el índice.")), styleId = tocStyleId(0)))
        }
        val numbered = pages != null && width > 0
        val stops = if (numbered) listOf(TabStop(width.coerceIn(1, TabStop.MaxPosition), TabAlign.RIGHT, TabLeader.DOTS)) else emptyList()
        headings.forEachIndexed { index, heading ->
            val number = pages?.getOrNull(index)
            val text = if (numbered && number != null) "${heading.text}\t$number" else heading.text
            result.add(
                Paragraph(
                    listOf(Run(text, annotations = anchor(document, heading.position.blockIndex))),
                    styleId = tocStyleId(heading.level),
                    properties = ParagraphProperties(tabStops = stops),
                ),
            )
        }
        return result
    }

    /** El enlace al marcador del título del bloque [block], o sin enlace si no tiene marcador. */
    private fun anchor(document: Document, block: Int): RunAnnotations {
        val name = (document.block(block) as? Paragraph)?.runs?.firstNotNullOfOrNull { it.annotations.bookmark }
        return if (name == null) RunAnnotations.NONE else RunAnnotations(link = Hyperlinks.internal(name))
    }

    /**
     * Pone un marcador oculto sobre cada título del índice que aún no tenga uno, para que las
     * entradas del índice puedan llevar a él.
     */
    private fun withHeadingAnchors(document: Document): Document {
        var result = document
        val used = Bookmarks.list(document, includeHidden = true).mapTo(HashSet()) { it.name }
        var next = 1
        for (heading in Outline.of(document).filter { it.level < TOC_LEVELS }) {
            val index = heading.position.blockIndex
            val paragraph = result.block(index) as? Paragraph ?: continue
            if (paragraph.runs.any { it.annotations.bookmark != null }) continue
            var name: String
            do {
                name = "${Bookmarks.AutoPrefix}${next++}"
            } while (name in used)
            used.add(name)
            val marked = paragraph.mapRuns(0, paragraph.length) { run ->
                run.copy(annotations = run.annotations.copy(bookmark = name))
            }
            result = result.replaceBlock(index, marked)
        }
        return result
    }

    /** Cuántos títulos hay para el índice: cuántos números de página hacen falta. */
    fun tocHeadingCount(document: Document): Int = Outline.of(document).count { it.level < TOC_LEVELS }

    /** Ancho de texto, en twips, de la sección donde caería el bloque [block]. */
    private fun textWidth(document: Document, block: Int): Int =
        document.sections[document.sectionIndexOf(block.coerceIn(0, maxOf(0, document.blockCount - 1)))].pageSetup.contentWidth

    /**
     * Inserta el índice tras el bloque [afterBlock] o, si ya existe uno, lo regenera en su sitio.
     * Devuelve el documento y el índice del bloque del título del índice. [pages] pone el número
     * de página de cada título.
     */
    fun insertToc(document: Document, afterBlock: Int, pages: List<Int>? = null): Pair<Document, Int> {
        val base = withHeadingAnchors(withStyles(document))
        val existing = tocRange(base)
        val at = existing?.first ?: (afterBlock + 1).coerceIn(0, base.blockCount)
        val paragraphs = tocParagraphs(base, pages, textWidth(base, at))
        return if (existing != null) {
            base.replaceBlocks(existing.first, existing.last + 1, paragraphs) to existing.first
        } else {
            base.replaceBlocks(at, at, paragraphs) to at
        }
    }

    /** Regenera el índice existente. Devuelve null si el documento no tiene. */
    fun updateToc(document: Document, pages: List<Int>? = null): Document? {
        val range = tocRange(document) ?: return null
        val base = withHeadingAnchors(withStyles(document))
        return base.replaceBlocks(range.first, range.last + 1, tocParagraphs(base, pages, textWidth(base, range.first)))
    }

    /** Etiqueta y número de una leyenda, o null si el párrafo no lo es. */
    fun captionLabel(paragraph: Paragraph): String? {
        if (paragraph.styleId != CAPTION) return null
        val first = paragraph.runs.firstOrNull() ?: return null
        return CaptionPattern.find(first.text)?.groupValues?.get(1)
    }

    /** Renumera las leyendas de cada etiqueta según su orden en el documento. */
    fun renumberCaptions(document: Document): Document {
        val counters = HashMap<String, Int>()
        var result = document
        document.blocks.forEachIndexed { index, block ->
            if (block !is Paragraph) return@forEachIndexed
            val label = captionLabel(block) ?: return@forEachIndexed
            val number = (counters[label] ?: 0) + 1
            counters[label] = number
            val runs = block.runs.toMutableList()
            runs[0] = runs[0].copy(text = "$label $number")
            if (runs[0] != block.runs[0]) result = result.replaceBlock(index, block.copy(runs = runs))
        }
        return result
    }

    /**
     * Inserta una leyenda con [label] tras el bloque [afterBlock] (o antes, si [before]) y
     * renumera. Devuelve el documento y el índice del párrafo de la leyenda.
     */
    fun insertCaption(document: Document, afterBlock: Int, label: String, before: Boolean = false): Pair<Document, Int> {
        val base = withStyles(document)
        val at = (if (before) afterBlock else afterBlock + 1).coerceIn(0, base.blockCount)
        val caption = Paragraph(
            runs = listOf(Run("$label 0", CharFormat(bold = true)), Run(": ")),
            styleId = CAPTION,
        )
        val inserted = base.replaceBlocks(at, at, listOf(caption))
        return renumberCaptions(inserted) to at
    }

    /** Cuántas notas al final tiene el documento. */
    fun noteCount(document: Document): Int =
        document.blocks.count { it is Paragraph && it.styleId == NOTE }

    /**
     * Añade al final del documento la nota [text] con el número que le toca y devuelve el
     * documento y ese número. La marca en el texto la pone quien llama.
     */
    fun appendNote(document: Document, text: String): Pair<Document, Int> {
        val base = withStyles(document)
        val number = noteCount(base) + 1
        val hasTitle = base.blocks.any { it is Paragraph && it.styleId == NOTES_TITLE }
        val added = ArrayList<Paragraph>(2)
        if (!hasTitle) added.add(Paragraph(listOf(Run("Notas")), styleId = NOTES_TITLE))
        added.add(Paragraph(listOf(Run("$number. ${text.trim()}")), styleId = NOTE))
        return base.replaceBlocks(base.blockCount, base.blockCount, added) to number
    }
}
