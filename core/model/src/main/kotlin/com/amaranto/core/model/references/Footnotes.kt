package com.amaranto.core.model.references

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.VerticalPosition

/**
 * Notas al pie de página: cada una es una marca (un run con campo) dentro del párrafo, que lleva
 * su texto. La maquetación las dibuja al pie de la página donde cae la línea de la marca.
 * Solo cuentan las marcas de párrafos del cuerpo; las de celdas, encabezados y pies no se reservan.
 */
object Footnotes {

    /** Una nota con el sitio donde está su marca. */
    data class Entry(val block: Int, val offset: Int, val number: Int, val text: String)

    /** Pone la marca de una nota con [text] en [position] (un párrafo del cuerpo) y renumera. */
    fun insert(document: Document, position: DocPosition, text: String, format: CharFormat): Pair<Document, DocPosition>? {
        val clean = text.trim()
        if (clean.isEmpty() || position.cell != null) return null
        val paragraph = (if (position.blockIndex in 0 until document.blockCount) document.block(position.blockIndex) else null) as? Paragraph ?: return null
        val offset = position.offset.coerceIn(0, paragraph.length)
        val marker = Run(
            text = "0",
            format = format.copy(verticalPosition = VerticalPosition.SUPERSCRIPT),
            field = FieldType.FOOTNOTE,
            note = clean,
        )
        val edited = document.replaceBlock(position.blockIndex, paragraph.replaceRange(offset, offset, listOf(marker)))
        return renumber(edited) to DocPosition(position.blockIndex, offset + 1)
    }

    /** Todas las notas del cuerpo, en orden de lectura. */
    fun list(document: Document): List<Entry> {
        val result = ArrayList<Entry>()
        for (index in 0 until document.blockCount) {
            val block = document.block(index) as? Paragraph ?: continue
            var offset = 0
            for (run in block.runs) {
                val note = run.note
                if (run.field == FieldType.FOOTNOTE && note != null) {
                    result.add(Entry(index, offset, result.size + 1, note))
                }
                offset += run.length
            }
        }
        return result
    }

    /** Vuelve a numerar las marcas 1, 2, 3… según su orden en el texto. */
    fun renumber(document: Document): Document {
        var next = 1
        var result = document
        for (index in 0 until document.blockCount) {
            val block = document.block(index) as? Paragraph ?: continue
            if (block.runs.none { it.field == FieldType.FOOTNOTE }) continue
            val runs = block.runs.map { run ->
                if (run.field != FieldType.FOOTNOTE) run else run.copy(text = (next++).toString())
            }
            if (runs != block.runs) result = result.replaceBlock(index, block.copy(runs = runs))
        }
        return result
    }

    /** Quita la nota número [number] (marca incluida) y renumera las demás. */
    fun remove(document: Document, number: Int): Document? {
        val entry = list(document).firstOrNull { it.number == number } ?: return null
        val paragraph = document.block(entry.block) as Paragraph
        return renumber(document.replaceBlock(entry.block, paragraph.deleteRange(entry.offset, entry.offset + 1)))
    }
}
