package com.amaranto.core.model.merge

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.page.PageSize

/** Qué se crea con los datos: cartas, hojas de etiquetas o sobres. */
sealed interface MergeJob {
    /** Los registros elegidos (posiciones desde 0); null es todos. */
    val records: List<Int>?

    /** Una copia del documento por registro, cada una en su página. */
    data class Letters(override val records: List<Int>? = null) : MergeJob

    /** Hojas de etiquetas; [skip] deja huecos al principio para aprovechar una hoja ya usada. */
    data class LabelSheets(
        val layout: LabelLayout,
        val paper: PageSize,
        val skip: Int = 0,
        override val records: List<Int>? = null,
    ) : MergeJob

    /** Un sobre por registro; [sender] es el remitente, que puede llevar campos. */
    data class Envelopes(
        val size: EnvelopeSize,
        val sender: String = "",
        override val records: List<Int>? = null,
    ) : MergeJob
}

/** Combinación de correspondencia: pone los datos de cada registro donde el documento tiene campos. */
object MailMerge {
    /** El documento con los campos sustituidos por los datos de [record] (cuerpo, tablas, encabezados y pies). */
    fun fill(document: Document, record: Map<String, String>): Document {
        val lookup = record.mapKeys { it.key.trim().lowercase() }
        return document.mapAllParagraphs { fillParagraph(it, lookup) }
    }

    /** El texto del registro [index] ya combinado, para verlo antes de crear nada. */
    fun preview(template: Document, table: DataTable, index: Int): String =
        fill(template, table.record(index)).plainText()

    fun create(template: Document, table: DataTable, job: MergeJob): Document {
        val chosen = job.records ?: table.rows.indices.toList()
        require(chosen.isNotEmpty() && chosen.all { it in table.rows.indices }) { "No hay registros que combinar" }
        return when (job) {
            is MergeJob.Letters -> letters(template, table, chosen)
            is MergeJob.LabelSheets -> Labels.build(template, table, chosen, job.layout, job.paper, job.skip)
            is MergeJob.Envelopes -> Envelopes.build(template, table, chosen, job.size, job.sender)
        }
    }

    /** Las posiciones de los registros que describe [text] («1-5, 8», desde 1); vacío es todos; null si no es válido. */
    fun parseRecords(text: String, count: Int): List<Int>? {
        if (text.isBlank()) return (0 until count).toList()
        val result = LinkedHashSet<Int>()
        for (part in text.split(',', ';')) {
            val bounds = part.trim().split('-')
            val first = bounds[0].trim().toIntOrNull() ?: return null
            val last = when (bounds.size) {
                1 -> first
                2 -> bounds[1].trim().toIntOrNull() ?: return null
                else -> return null
            }
            if (first < 1 || last < first || last > count) return null
            for (n in first..last) result.add(n - 1)
        }
        return result.toList()
    }

    /** Identificadores de las imágenes que usa el documento, para llevarlas a otro documento. */
    fun mediaIds(document: Document): Set<String> {
        val ids = LinkedHashSet<String>()
        fun scan(blocks: List<Block>) {
            for (block in blocks) when (block) {
                is Image -> ids.add(block.mediaId)
                is Table -> block.rows.forEach { row -> row.cells.forEach { scan(it.blocks) } }
                else -> Unit
            }
        }
        document.sections.forEach { scan(it.blocks) }
        return ids
    }

    private fun letters(template: Document, table: DataTable, chosen: List<Int>): Document {
        val sections = ArrayList<com.amaranto.core.model.page.Section>()
        chosen.forEachIndexed { turn, index ->
            val filled = fill(template, table.record(index)).withoutAnchors()
            val copy = filled.sections.mapIndexed { n, section ->
                // Cada carta termina en salto de página, salvo la última del documento.
                val last = turn == chosen.lastIndex && n == filled.sections.lastIndex
                if (last || section.blocks.last() is PageBreak) section
                else section.copy(blocks = section.blocks + PageBreak)
            }
            sections.addAll(copy)
        }
        return template.copy(sections = sections, comments = emptyMap())
    }

    /**
     * Los comentarios y marcadores no se repiten en cada copia: cada nombre de marcador se usa en un
     * solo sitio y cada comentario tiene su identificador.
     */
    internal fun Document.withoutAnchors(): Document = mapAllParagraphs { paragraph ->
        paragraph.copy(runs = paragraph.runs.map { run ->
            if (run.annotations.commentIds.isEmpty() && run.annotations.bookmark == null) run
            else run.copy(annotations = run.annotations.copy(commentIds = emptySet(), bookmark = null))
        })
    }

    private fun fillParagraph(paragraph: Paragraph, lookup: Map<String, String>): Paragraph {
        val text = paragraph.text
        val fields = MergeFields.parse(text)
        if (fields.isEmpty()) return paragraph
        var result = paragraph
        // De atrás hacia delante: los cambios no mueven los campos que quedan por sustituir.
        for (field in fields.asReversed()) {
            val raw = lookup[field.name.lowercase()] ?: continue
            val from = text.codePointCount(0, field.start)
            val to = text.codePointCount(0, field.end)
            val source = result.runAt(from + 1) ?: continue
            if (source.field != null) continue
            val value = oneLine(if (raw.isBlank()) field.fallback.orEmpty() else field.case?.apply(raw) ?: raw)
            val keep = source.annotations.copy(commentIds = emptySet(), bookmark = null)
            result = result.replaceRange(from, to, listOf(Run(value, source.format, source.styleId, keep)))
        }
        return result
    }

    private fun oneLine(value: String): String = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
}
