package com.amaranto.core.model.list

import com.amaranto.core.model.Document
import com.amaranto.core.model.edit.paragraphSpans
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties

/** Calcula la viñeta o el número visible de cada párrafo de lista. */
object ListLabels {
    /** Un valor que puede ser nulo, para guardarlo en un mapa. */
    private class Optional(val value: NumberingRef?)

    fun compute(document: Document): Map<DocPosition, String> {
        // Sin listas definidas no hay etiquetas que calcular: se evita recorrer todo el documento.
        if (document.numbering.instances.isEmpty()) return emptyMap()
        val last = document.blockCount - 1
        val everything = DocRange(DocPosition(0, 0), DocPosition(last, document.block(last).positionLength))
        val counters = HashMap<Int, Array<Int?>>()
        val overridden = HashSet<Pair<Int, Int>>()
        val result = LinkedHashMap<DocPosition, String>()
        // Resolver las propiedades de un párrafo cuesta; los párrafos de un documento enorme repiten
        // las mismas (comparten el objeto), así que se resuelve una vez por combinación.
        val numberings = HashMap<String, java.util.IdentityHashMap<ParagraphProperties, Optional>>()
        for (span in document.paragraphSpans(everything)) {
            val paragraph = span.paragraph
            val known = numberings.getOrPut(paragraph.styleId) { java.util.IdentityHashMap() }
            val resolved = known.getOrPut(paragraph.properties) {
                Optional(document.styles.resolveParagraphProperties(paragraph.properties, paragraph.styleId).numbering)
            }
            val ref = resolved.value ?: continue
            val instance = document.numbering.instances[ref.numId] ?: continue
            val levels = document.numbering.abstracts[instance.abstractId]?.levels ?: continue
            val values = counters.getOrPut(instance.abstractId) { arrayOfNulls(9) }
            val override = instance.startOverrides[ref.level]
            values[ref.level] = if (override != null && overridden.add(ref.numId to ref.level)) {
                override
            } else {
                values[ref.level]?.plus(1) ?: levels[ref.level].start
            }
            for (deeper in ref.level + 1..8) values[deeper] = null
            var label = levels[ref.level].text
            if (levels[ref.level].format != NumberFormat.BULLET) {
                for (level in 0..ref.level) {
                    val value = values[level] ?: levels[level].start
                    label = label.replace("%${level + 1}", format(value, levels[level].format))
                }
            }
            result[span.position] = label
        }
        return result
    }

    fun format(value: Int, format: NumberFormat): String = when (format) {
        NumberFormat.BULLET, NumberFormat.DECIMAL -> value.toString()
        NumberFormat.LOWER_LETTER -> letters(value)
        NumberFormat.UPPER_LETTER -> letters(value).uppercase()
        NumberFormat.LOWER_ROMAN -> roman(value).lowercase()
        NumberFormat.UPPER_ROMAN -> roman(value)
    }

    /** a…z, aa, bb… como en Word. */
    private fun letters(value: Int): String {
        if (value < 1) return value.toString()
        val letter = 'a' + (value - 1) % 26
        return letter.toString().repeat((value - 1) / 26 + 1)
    }

    private fun roman(value: Int): String {
        if (value !in 1..3999) return value.toString()
        val table = listOf(
            1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
            50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
        )
        var rest = value
        val result = StringBuilder()
        for ((amount, symbol) in table) {
            while (rest >= amount) {
                result.append(symbol)
                rest -= amount
            }
        }
        return result.toString()
    }
}
