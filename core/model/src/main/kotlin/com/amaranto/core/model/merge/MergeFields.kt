package com.amaranto.core.model.merge

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph

/** Cómo se cambian las letras del dato antes de ponerlo en el documento. */
enum class FieldCase(val keyword: String) {
    UPPER("mayusculas"),
    LOWER("minusculas"),
    TITLE("titulo"),
    CAPITALIZE("primera");

    fun apply(value: String): String = when (this) {
        UPPER -> value.uppercase()
        LOWER -> value.lowercase()
        CAPITALIZE -> value.lowercase().replaceFirstChar { it.uppercase() }
        TITLE -> value.lowercase().split(' ').mapIndexed { index, word ->
            if (index > 0 && word in smallWords) word else word.replaceFirstChar { it.uppercase() }
        }.joinToString(" ")
    }

    companion object {
        private val smallWords = setOf("de", "del", "la", "las", "los", "el", "y", "e", "a", "en")

        fun fromKeyword(text: String): FieldCase? {
            val clean = text.trim().lowercase()
                .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u')
            return entries.firstOrNull { it.keyword == clean }
        }
    }
}

/**
 * Un campo de combinación escrito en el texto: «Nombre», «Nombre:mayusculas» o «Nombre|amigo»
 * (lo que se pone si el dato está vacío). [start] y [end] son índices del texto (UTF-16).
 */
data class MergeField(
    val name: String,
    val case: FieldCase?,
    val fallback: String?,
    val start: Int,
    val end: Int,
)

object MergeFields {
    const val Open = '«'
    const val Close = '»'

    /** Signos que no pueden formar parte del nombre de un campo. */
    val Reserved = charArrayOf(Open, Close, '|', ':')

    /** El texto que se escribe en el documento para el campo [name]. */
    fun token(name: String): String = "$Open${name.filter { it !in Reserved }.trim()}$Close"

    /** Campos que hay en [text], en orden. Lo que no tiene forma de campo se deja como texto. */
    fun parse(text: String): List<MergeField> {
        val result = ArrayList<MergeField>()
        var from = 0
        while (true) {
            val open = text.indexOf(Open, from)
            if (open < 0) break
            val close = text.indexOf(Close, open + 1)
            if (close < 0) break
            // Con dos « seguidos antes del », el campo es el segundo.
            val inner = text.indexOf(Open, open + 1)
            if (inner in (open + 1) until close) {
                from = inner
                continue
            }
            if (close - open <= MaxLength) {
                field(text.substring(open + 1, close), open, close + 1)?.let(result::add)
            }
            from = close + 1
        }
        return result
    }

    private fun field(inner: String, start: Int, end: Int): MergeField? {
        val bar = inner.indexOf('|')
        val head = if (bar >= 0) inner.substring(0, bar) else inner
        val fallback = if (bar >= 0) inner.substring(bar + 1) else null
        val colon = head.lastIndexOf(':')
        val name = (if (colon >= 0) head.substring(0, colon) else head).trim()
        val case = if (colon >= 0) FieldCase.fromKeyword(head.substring(colon + 1)) ?: return null else null
        if (name.isEmpty()) return null
        return MergeField(name, case, fallback, start, end)
    }

    /** Nombres distintos de los campos del documento (cuerpo, tablas, encabezados y pies), en orden. */
    fun names(document: Document): List<String> {
        val found = LinkedHashMap<String, String>()
        document.mapAllParagraphs { paragraph: Paragraph ->
            parse(paragraph.text).forEach { found.putIfAbsent(it.name.lowercase(), it.name) }
            paragraph
        }
        return found.values.toList()
    }

    /** Campos del documento que no son una columna de [table]. */
    fun missing(document: Document, table: DataTable): List<String> {
        val columns = table.headers.map { it.lowercase() }.toSet()
        return names(document).filter { it.lowercase() !in columns }
    }

    private const val MaxLength = 80
}
