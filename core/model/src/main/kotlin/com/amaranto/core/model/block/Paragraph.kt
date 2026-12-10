package com.amaranto.core.model.block

import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.text.codePointLength
import com.amaranto.core.model.text.substringByCodePoints

enum class FieldType {
    PAGE_NUMBER,
    FOOTNOTE,

    /** Cuántas páginas tiene el documento; solo en encabezados y pies. */
    TOTAL_PAGES,

    /** La fecha de hoy; solo en encabezados y pies. */
    TODAY,
}

/** Texto con un mismo formato. Un campo (p. ej. número de página) ocupa un run propio. */
data class Run(
    val text: String,
    val format: CharFormat = CharFormat(),
    val styleId: String? = null,
    val annotations: RunAnnotations = RunAnnotations.NONE,
    val field: FieldType? = null,
    /** Texto de la nota al pie cuando [field] es [FieldType.FOOTNOTE]; [text] es su número. */
    val note: String? = null,
) {
    val length: Int get() = text.codePointLength

    fun slice(start: Int, end: Int): Run =
        if (start == 0 && end == length) this else copy(text = text.substringByCodePoints(start, end))

    fun canMergeWith(other: Run): Boolean =
        field == null && other.field == null && format == other.format &&
            styleId == other.styleId && annotations == other.annotations
}

/** Quita runs vacíos y une los contiguos con idéntico formato. */
fun normalizeRuns(runs: List<Run>): List<Run> {
    val result = ArrayList<Run>(runs.size)
    for (run in runs) {
        if (run.text.isEmpty()) continue
        val last = result.lastOrNull()
        if (last != null && last.canMergeWith(run)) {
            result[result.lastIndex] = last.copy(text = last.text + run.text)
        } else {
            result.add(run)
        }
    }
    return result
}

/**
 * Párrafo inmutable. Las propiedades de la marca de párrafo ([markFormat] y revisiones)
 * pertenecen al final del párrafo, igual que en OOXML.
 */
data class Paragraph(
    val runs: List<Run> = emptyList(),
    val styleId: String = StyleSheet.NORMAL,
    val properties: ParagraphProperties = ParagraphProperties(),
    val markFormat: CharFormat = CharFormat(),
    val markInsertion: Revision? = null,
    val markDeletion: Revision? = null,
) : Block {
    // Se calculan la primera vez que se piden. Sin `lazy`, que reserva dos objetos por párrafo; el
    // texto es inmutable y el entero se escribe de una vez, así que un cálculo repetido es inocuo.
    private var cachedText: String? = null
    private var cachedLength = -1

    val text: String
        get() = cachedText ?: runs.joinToString("") { it.text }.also { cachedText = it }
    val length: Int
        get() {
            if (cachedLength < 0) cachedLength = runs.sumOf { it.length }
            return cachedLength
        }

    /** Runs recortados al tramo [start, end). */
    fun runsBetween(start: Int, end: Int): List<Run> {
        require(start in 0..end && end <= length) { "Tramo fuera del párrafo: $start..$end de $length" }
        val result = ArrayList<Run>()
        var position = 0
        for (run in runs) {
            val runEnd = position + run.length
            val from = maxOf(start, position)
            val to = minOf(end, runEnd)
            if (from < to) result.add(run.slice(from - position, to - position))
            position = runEnd
            if (position >= end) break
        }
        return result
    }

    fun replaceRange(start: Int, end: Int, replacement: List<Run>): Paragraph =
        copy(runs = normalizeRuns(runsBetween(0, start) + replacement + runsBetween(end, length)))

    fun insertText(offset: Int, text: String, format: CharFormat, styleId: String? = null): Paragraph =
        replaceRange(offset, offset, listOf(Run(text, format, styleId)))

    fun deleteRange(start: Int, end: Int): Paragraph = replaceRange(start, end, emptyList())

    fun mapRuns(start: Int, end: Int, transform: (Run) -> Run): Paragraph =
        replaceRange(start, end, runsBetween(start, end).map(transform))

    /** Divide en [offset]. La marca original queda en la segunda mitad. */
    fun split(offset: Int): Pair<Paragraph, Paragraph> {
        val carried = runAt(offset)?.format ?: markFormat
        val head = copy(
            runs = runsBetween(0, offset),
            markFormat = carried,
            markInsertion = null,
            markDeletion = null,
        )
        // Si la segunda mitad queda vacía, hereda el formato con el que se estaba escribiendo.
        val tailMark = if (offset == length) carried else markFormat
        return head to copy(runs = runsBetween(offset, length), markFormat = tailMark)
    }

    /** Une con [next]. Sobrevive la marca de [next]; si este está vacío, adopta su estilo. */
    fun merge(next: Paragraph): Paragraph {
        val base = if (runs.isEmpty()) next else this
        return base.copy(
            runs = normalizeRuns(runs + next.runs),
            markFormat = next.markFormat,
            markInsertion = next.markInsertion,
            markDeletion = next.markDeletion,
        )
    }

    /** Run que cubre el carácter anterior a [offset] (o el primero si está al inicio). */
    fun runAt(offset: Int): Run? {
        var position = 0
        for (run in runs) {
            position += run.length
            if (offset <= position) return run
        }
        return null
    }

    /** Formato directo que heredará el texto escrito en [offset]. */
    fun typingFormatAt(offset: Int): CharFormat = runAt(offset)?.format ?: markFormat
}
