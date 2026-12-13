package com.amaranto.core.model.references

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet

/**
 * Fuentes y bibliografía. Cada fuente es un párrafo de la lista «Bibliografía» con un marcador
 * oculto: las citas del texto enlazan a ese marcador. La lista se mantiene ordenada por autor.
 * El autor y el año de cada fuente se leen del propio párrafo, así que no hay nada más que guardar.
 */
object Bibliography {
    const val TITLE_STYLE = "BibliographyHeading"
    const val ENTRY_STYLE = "Bibliography"
    const val TITLE = "Bibliografía"
    const val NO_YEAR = "s. f."

    /** Prefijo de los marcadores ocultos de las fuentes. */
    const val PREFIX = "_Fuente_"

    /** Sangría francesa de cada fuente, en twips. */
    private const val HANGING = 720

    private const val MaxField = 300
    private val EntryPattern = Regex("^(.+?)\\.? \\(([^)]*)\\)\\.")

    /** Lo que se escribe de una fuente. El año y la editorial pueden ir vacíos. */
    data class Source(val author: String, val title: String, val year: String = "", val publisher: String = "")

    /** Una fuente de la lista: su marcador, dónde está y lo que se lee de ella. */
    data class Entry(val block: Int, val name: String, val author: String, val year: String, val text: String) {
        /** Apellido para citar: lo que va antes de la primera coma del autor. */
        val surname: String get() = author.substringBefore(',').trim()

        /** El texto de la cita: «(Apellido, año)». */
        val citation: String get() = "($surname, $year)"
    }

    private fun clean(value: String): String = value.trim().replace(Regex("\\s+"), " ")

    /** El texto de la fuente en la lista, o null si falta el autor o el título o algo es demasiado largo. */
    fun format(source: Source): String? {
        val author = clean(source.author)
        val title = clean(source.title)
        val year = clean(source.year).ifEmpty { NO_YEAR }
        val publisher = clean(source.publisher)
        if (author.isEmpty() || title.isEmpty()) return null
        if (author.length > MaxField || title.length > MaxField || publisher.length > MaxField || year.length > 10) return null
        if (')' in year || '(' in year) return null
        fun ended(text: String) = if (text.last() in ".?!") text else "$text."
        return buildString {
            append(ended(author)).append(" (").append(year).append("). ").append(ended(title))
            if (publisher.isNotEmpty()) append(' ').append(ended(publisher))
        }
    }

    /** Añade al documento los estilos de la bibliografía que le falten. */
    fun withStyles(document: Document): Document {
        var sheet = document.styles
        fun ensure(style: Style) {
            if (sheet[style.id] == null) sheet = sheet.put(style)
        }
        ensure(
            Style(
                id = TITLE_STYLE, name = "Título de la bibliografía", basedOn = StyleSheet.NORMAL, nextStyleId = ENTRY_STYLE,
                charFormat = CharFormat(bold = true, fontSizeHalfPoints = 32, color = 0xFF2F4F9E.toInt()),
                paragraphProperties = ParagraphProperties(spaceBefore = 240, spaceAfter = 120, keepWithNext = true),
            ),
        )
        ensure(
            Style(
                id = ENTRY_STYLE, name = "Bibliografía", basedOn = StyleSheet.NORMAL, nextStyleId = ENTRY_STYLE,
                paragraphProperties = ParagraphProperties(indentStart = HANGING, firstLineIndent = -HANGING, spaceAfter = 80),
            ),
        )
        return if (sheet === document.styles) document else document.copy(styles = sheet)
    }

    /** Las fuentes del documento, en el orden de la lista. */
    fun entries(document: Document): List<Entry> {
        val result = ArrayList<Entry>()
        for (index in 0 until document.blockCount) {
            val paragraph = document.block(index) as? Paragraph ?: continue
            if (paragraph.styleId != ENTRY_STYLE) continue
            val name = paragraph.runs.firstNotNullOfOrNull { it.annotations.bookmark }?.takeIf { it.startsWith(PREFIX) } ?: continue
            val match = EntryPattern.find(paragraph.text)
            result.add(Entry(index, name, match?.groupValues?.get(1) ?: paragraph.text, match?.groupValues?.get(2) ?: NO_YEAR, paragraph.text))
        }
        return result
    }

    private fun titleBlock(document: Document): Int =
        document.blocks.indexOfFirst { it is Paragraph && it.styleId == TITLE_STYLE }

    /**
     * Añade [source] a la lista, en su sitio por orden alfabético; si la lista no existe, la crea al
     * final del documento. Devuelve el documento y el bloque de la fuente, o null si no sirve.
     */
    fun add(document: Document, source: Source): Pair<Document, Int>? {
        val text = format(source) ?: return null
        val base = withStyles(document)
        val existing = entries(base)
        if (existing.any { it.text.equals(text, ignoreCase = true) }) return null
        var next = (existing.mapNotNull { it.name.removePrefix(PREFIX).toIntOrNull() }.maxOrNull() ?: 0) + 1
        val used = Bookmarks.list(base, includeHidden = true).mapTo(HashSet()) { it.name }
        while ("$PREFIX$next" in used) next++
        val entry = Paragraph(
            listOf(Run(text, annotations = RunAnnotations(bookmark = "$PREFIX$next"))),
            styleId = ENTRY_STYLE,
        )
        val title = titleBlock(base)
        if (title < 0) {
            val heading = Paragraph(listOf(Run(TITLE)), styleId = TITLE_STYLE)
            val at = base.blockCount
            return base.replaceBlocks(at, at, listOf(heading, entry)) to at + 1
        }
        val after = existing.lastOrNull { it.block > title }
        val before = existing.firstOrNull { it.block > title && it.text.lowercase() > text.lowercase() }
        val at = before?.block ?: ((after?.block ?: title) + 1)
        return base.replaceBlocks(at, at, listOf(entry)) to at
    }

    /** Quita la fuente [name] de la lista (y la lista si queda vacía). Las citas ya puestas quedan como texto. */
    fun remove(document: Document, name: String): Document? {
        val entry = entries(document).firstOrNull { it.name == name } ?: return null
        val remaining = entries(document).count { it.name != name }
        val title = titleBlock(document)
        val result = document.replaceBlocks(entry.block, entry.block + 1, emptyList())
        return if (remaining == 0 && title >= 0) result.replaceBlocks(title, title + 1, emptyList()) else result
    }

    /** La cita de la fuente [name] como texto, con el enlace que lleva a ella. */
    fun citationRun(document: Document, name: String): Run? {
        val entry = entries(document).firstOrNull { it.name == name } ?: return null
        return Run(entry.citation, annotations = RunAnnotations(link = Hyperlinks.internal(name)))
    }
}
