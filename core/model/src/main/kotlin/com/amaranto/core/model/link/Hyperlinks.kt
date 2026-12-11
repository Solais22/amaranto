package com.amaranto.core.model.link

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange

/** Enlaces con destino: validación de la dirección y edición sobre el texto. */
object Hyperlinks {
    private val Schemes = setOf("http", "https", "mailto", "tel")
    private val Email = Regex("^[^\\s@/:]+@[^\\s@/:]+\\.[^\\s@/:]+$")
    private val Domain = Regex("^[\\p{L}\\p{N}-]+(\\.[\\p{L}\\p{N}-]+)+(/\\S*)?$")

    /**
     * La dirección lista para guardar, o null si no es segura o no se entiende. Solo se admiten
     * http, https, mailto y tel; una dirección sin esquema (ejemplo.com) se completa con https.
     */
    fun normalize(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        val scheme = text.substringBefore(':', "").lowercase()
        return when {
            ':' in text -> text.takeIf { scheme in Schemes && text.length > scheme.length + 1 }
            Email.matches(text) -> "mailto:$text"
            Domain.matches(text) -> "https://$text"
            else -> null
        }
    }

    /** Un enlace interno se guarda como «#nombre» y lleva al marcador de ese nombre. */
    fun internal(bookmark: String): String = "#$bookmark"

    /** El nombre del marcador al que lleva [url], o null si no es un enlace interno. */
    fun internalTarget(url: String?): String? = url?.takeIf { it.length > 1 && it[0] == '#' }?.substring(1)

    /** Pone ([url] no nulo) o quita ([url] nulo) el enlace del texto de [range]. */
    fun Document.setLink(range: DocRange, url: String?): Document {
        var result = this
        for (span in paragraphSpans(range)) {
            if (span.start >= span.end) continue
            val updated = span.paragraph.mapRuns(span.start, span.end) { run ->
                run.copy(annotations = run.annotations.copy(link = url))
            }
            result = result.replaceParagraph(span.position, updated)
        }
        return result
    }

    /** El destino del enlace bajo el cursor, o null. */
    fun Document.linkAt(position: DocPosition): String? =
        paragraphAt(position)?.runAt(position.offset)?.annotations?.link

    /** El tramo continuo de texto con el mismo enlace que hay bajo el cursor, o null. */
    fun Document.linkRangeAt(position: DocPosition): DocRange? {
        val paragraph = paragraphAt(position) ?: return null
        val url = paragraph.runAt(position.offset)?.annotations?.link ?: return null
        val bounds = runBounds(paragraph)
        val here = bounds.indexOfFirst { position.offset <= it.last + 1 && position.offset >= it.first && it.link == url }
        if (here < 0) return null
        var from = here
        var to = here
        while (from > 0 && bounds[from - 1].link == url) from--
        while (to < bounds.lastIndex && bounds[to + 1].link == url) to++
        return DocRange(position.copy(offset = bounds[from].first), position.copy(offset = bounds[to].last + 1))
    }

    private class Bounds(val first: Int, val last: Int, val link: String?)

    private fun runBounds(paragraph: Paragraph): List<Bounds> {
        var start = 0
        return paragraph.runs.map { run ->
            val bounds = Bounds(start, start + run.length - 1, run.annotations.link)
            start += run.length
            bounds
        }
    }
}
