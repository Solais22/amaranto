package com.amaranto.core.model.references

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.edit.normalized
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import java.text.Normalizer

/**
 * Índice analítico: una lista alfabética de los términos que la persona marcó en el texto, con
 * las páginas donde aparecen. Cada marca es un marcador oculto sobre el texto elegido; el término
 * es ese mismo texto, así que no hay nada más que guardar.
 */
object SubjectIndex {
    const val TITLE_STYLE = "IndexHeading"
    const val ENTRY_STYLE = "Index1"
    const val TITLE = "Índice analítico"

    /** Prefijo de los marcadores ocultos de las marcas. */
    const val PREFIX = "_Idx_"

    /** Largo máximo de un término, en caracteres. */
    const val MaxTerm = 60

    /** Una marca: dónde empieza, su marcador y el término (el texto marcado). */
    data class Mark(val block: Int, val offset: Int, val name: String, val term: String)

    /** Las marcas del cuerpo, en orden de lectura. */
    fun marks(document: Document): List<Mark> {
        val result = ArrayList<Mark>()
        for (index in 0 until document.blockCount) {
            val paragraph = document.block(index) as? Paragraph ?: continue
            var offset = 0
            var current: String? = null
            var start = 0
            val text = StringBuilder()
            fun close() {
                val name = current
                if (name != null && name.startsWith(PREFIX)) {
                    val term = text.toString().trim().replace(Regex("\\s+"), " ")
                    if (term.isNotEmpty()) result.add(Mark(index, start, name, term))
                }
                current = null
                text.setLength(0)
            }
            for (run in paragraph.runs) {
                val name = run.annotations.bookmark
                if (name != current) {
                    close()
                    current = name
                    start = offset
                }
                if (name != null) text.append(run.text)
                offset += run.length
            }
            close()
        }
        return result
    }

    /**
     * Marca el texto de [range] (un solo párrafo del cuerpo) como entrada del índice. Devuelve null
     * si el rango no sirve: vacío, de varios párrafos, muy largo o con texto que ya es un marcador.
     */
    fun mark(document: Document, range: DocRange): Document? {
        val r = range.normalized()
        if (r.start.cell != null || r.end.cell != null || r.start.blockIndex != r.end.blockIndex) return null
        if (r.start.offset >= r.end.offset) return null
        val paragraph = document.block(r.start.blockIndex) as? Paragraph ?: return null
        val selected = paragraph.runsBetween(r.start.offset, r.end.offset)
        val term = selected.joinToString("") { it.text }.trim()
        if (term.isEmpty() || term.length > MaxTerm || '\n' in term) return null
        if (selected.any { it.annotations.bookmark != null }) return null
        val used = Bookmarks.list(document, includeHidden = true).mapTo(HashSet()) { it.name }
        var next = 1
        while ("$PREFIX$next" in used) next++
        val name = "$PREFIX$next"
        val marked = paragraph.mapRuns(r.start.offset, r.end.offset) { run ->
            run.copy(annotations = run.annotations.copy(bookmark = name))
        }
        return document.replaceBlock(r.start.blockIndex, marked)
    }

    /** La marca que cubre [position], o null si no hay. */
    fun markAt(document: Document, position: DocPosition): Mark? {
        if (position.cell != null) return null
        val paragraph = document.block(position.blockIndex) as? Paragraph ?: return null
        return marks(document).firstOrNull { mark ->
            mark.block == position.blockIndex &&
                position.offset >= mark.offset && position.offset <= mark.offset + termLength(paragraph, mark)
        }
    }

    private fun termLength(paragraph: Paragraph, mark: Mark): Int {
        var offset = 0
        var length = 0
        for (run in paragraph.runs) {
            if (run.annotations.bookmark == mark.name && offset >= mark.offset) length += run.length
            offset += run.length
        }
        return length
    }

    /** Quita la marca [name]; el texto se queda. */
    fun unmark(document: Document, name: String): Document? =
        if (marks(document).none { it.name == name }) null else Bookmarks.remove(document, name)

    /** Añade al documento los estilos del índice analítico que le falten. */
    fun withStyles(document: Document): Document {
        var sheet = document.styles
        fun ensure(style: Style) {
            if (sheet[style.id] == null) sheet = sheet.put(style)
        }
        ensure(
            Style(
                id = TITLE_STYLE, name = "Título del índice analítico", basedOn = StyleSheet.NORMAL, nextStyleId = ENTRY_STYLE,
                charFormat = CharFormat(bold = true, fontSizeHalfPoints = 32, color = 0xFF2F4F9E.toInt()),
                paragraphProperties = ParagraphProperties(spaceBefore = 240, spaceAfter = 120, keepWithNext = true),
            ),
        )
        ensure(
            Style(
                id = ENTRY_STYLE, name = "Índice analítico", basedOn = StyleSheet.NORMAL, nextStyleId = ENTRY_STYLE,
                paragraphProperties = ParagraphProperties(spaceAfter = 40),
            ),
        )
        return if (sheet === document.styles) document else document.copy(styles = sheet)
    }

    private fun sortKey(term: String): String =
        Normalizer.normalize(term, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    private fun isTitle(block: Block): Boolean =
        block is Paragraph && block.styleId == TITLE_STYLE && block.text == TITLE

    /** Rango de bloques del índice analítico, o null si no hay. */
    fun range(document: Document): IntRange? {
        val first = document.blocks.indexOfFirst(::isTitle)
        if (first < 0) return null
        var end = first + 1
        while (end < document.blocks.size && (document.blocks[end] as? Paragraph)?.styleId == ENTRY_STYLE) end++
        return first until end
    }

    /**
     * Los párrafos del índice: título y una entrada por término (sin distinguir mayúsculas ni acentos),
     * en orden alfabético. [pages] trae la página de cada marca, en el orden de [marks]; con él cada
     * entrada termina en un tabulador con puntos y sus páginas.
     */
    fun paragraphs(document: Document, pages: List<Int>? = null, width: Int = 0): List<Paragraph> {
        val all = marks(document)
        val result = ArrayList<Paragraph>(all.size + 1)
        result.add(Paragraph(listOf(Run(TITLE)), styleId = TITLE_STYLE))
        if (all.isEmpty()) {
            result.add(Paragraph(listOf(Run("Aún no hay entradas. Selecciona un término y márcalo como entrada.")), styleId = ENTRY_STYLE))
        }
        val numbered = pages != null && width > 0
        val stops = if (numbered) listOf(TabStop(width.coerceIn(1, TabStop.MaxPosition), TabAlign.RIGHT, TabLeader.DOTS)) else emptyList()
        val groups = all.withIndex().groupBy { sortKey(it.value.term) }.toSortedMap()
        for ((_, members) in groups) {
            val first = members.first().value
            val label = first.term
            val numbers = members.mapNotNull { pages?.getOrNull(it.index) }.distinct().sorted()
            val text = if (numbered && numbers.isNotEmpty()) "$label\t${numbers.joinToString(", ")}" else label
            result.add(
                Paragraph(
                    listOf(Run(text, annotations = RunAnnotations(link = Hyperlinks.internal(first.name)))),
                    styleId = ENTRY_STYLE,
                    properties = ParagraphProperties(tabStops = stops),
                ),
            )
        }
        return result
    }

    private fun textWidth(document: Document, block: Int): Int =
        document.sections[document.sectionIndexOf(block.coerceIn(0, maxOf(0, document.blockCount - 1)))].pageSetup.contentWidth

    /** Inserta el índice tras [afterBlock] o, si ya existe, lo regenera en su sitio. Devuelve el documento y el bloque del título. */
    fun insert(document: Document, afterBlock: Int, pages: List<Int>? = null): Pair<Document, Int> {
        val base = withStyles(document)
        val existing = range(base)
        val at = existing?.first ?: (afterBlock + 1).coerceIn(0, base.blockCount)
        val list = paragraphs(base, pages, textWidth(base, at))
        return if (existing != null) {
            base.replaceBlocks(existing.first, existing.last + 1, list) to existing.first
        } else {
            base.replaceBlocks(at, at, list) to at
        }
    }

    /** Regenera el índice existente; null si el documento no tiene. */
    fun update(document: Document, pages: List<Int>? = null): Document? {
        if (range(document) == null) return null
        return insert(document, 0, pages).first
    }
}
