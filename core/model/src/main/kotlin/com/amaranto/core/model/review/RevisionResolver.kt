package com.amaranto.core.model.review

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.normalizeRuns
import com.amaranto.core.model.page.HeaderFooter

enum class RevisionType { INSERTION, DELETION, FORMAT }

data class RevisionEntry(val type: RevisionType, val revision: Revision, val text: String)

/** Lista de cambios controlados, en orden de documento, para mostrarlos. */
fun Document.revisions(): List<RevisionEntry> {
    val result = ArrayList<RevisionEntry>()
    fun visit(block: Block) {
        when (block) {
            is Paragraph -> {
                for (run in block.runs) {
                    val a = run.annotations
                    a.insertion?.let { result.add(RevisionEntry(RevisionType.INSERTION, it, run.text)) }
                    a.deletion?.let { result.add(RevisionEntry(RevisionType.DELETION, it, run.text)) }
                    a.formatChange?.let { result.add(RevisionEntry(RevisionType.FORMAT, it.revision, run.text)) }
                }
                block.markInsertion?.let { result.add(RevisionEntry(RevisionType.INSERTION, it, "\n")) }
                block.markDeletion?.let { result.add(RevisionEntry(RevisionType.DELETION, it, "\n")) }
            }
            is Table -> block.rows.forEach { row -> row.cells.forEach { it.blocks.forEach(::visit) } }
            else -> Unit
        }
    }
    sections.forEach { section ->
        section.header?.paragraphs?.forEach(::visit)
        section.blocks.forEach(::visit)
        section.footer?.paragraphs?.forEach(::visit)
    }
    return result
}

/** Comprueba si hay algún cambio pendiente sin construir la lista completa. */
fun Document.hasRevisions(): Boolean {
    fun pending(block: Block): Boolean = when (block) {
        is Paragraph -> block.markInsertion != null || block.markDeletion != null || block.runs.any {
            val a = it.annotations
            a.insertion != null || a.deletion != null || a.formatChange != null
        }
        is Table -> block.rows.any { row -> row.cells.any { it.blocks.any(::pending) } }
        else -> false
    }
    return sections.any { section ->
        section.blocks.any(::pending) ||
            section.header?.paragraphs?.any(::pending) == true ||
            section.footer?.paragraphs?.any(::pending) == true
    }
}

/**
 * Acepta o rechaza cambios. Con [ids] en null actúa sobre todos.
 * Resolver una marca de párrafo puede unir el párrafo con el siguiente.
 */
fun Document.resolveRevisions(accept: Boolean, ids: Set<Int>? = null): Document {
    val resolver = Resolver(accept, ids)
    var changed = false
    val newSections = sections.map { section ->
        val blocks = resolver.container(section.blocks)
        val header = resolver.headerFooter(section.header)
        val footer = resolver.headerFooter(section.footer)
        if (blocks == section.blocks && header == section.header && footer == section.footer) {
            section
        } else {
            changed = true
            section.copy(blocks = blocks, header = header, footer = footer)
        }
    }
    return if (changed) copy(sections = newSections) else this
}

private class Resolver(private val accept: Boolean, private val ids: Set<Int>?) {
    private fun matches(revision: Revision?) = revision != null && (ids == null || revision.id in ids)

    fun headerFooter(value: HeaderFooter?): HeaderFooter? =
        value?.copy(paragraphs = container(value.paragraphs).filterIsInstance<Paragraph>())

    /** Recorre de atrás hacia delante para poder unir con el bloque siguiente ya resuelto. */
    fun container(blocks: List<Block>): List<Block> {
        val result = ArrayDeque<Block>()
        for (block in blocks.asReversed()) {
            when (block) {
                is Paragraph -> {
                    val removeBreak = (matches(block.markInsertion) && !accept) ||
                        (matches(block.markDeletion) && accept)
                    val paragraph = block.copy(
                        runs = normalizeRuns(block.runs.mapNotNull(::run)),
                        markInsertion = block.markInsertion.takeUnless(::matches),
                        markDeletion = block.markDeletion.takeUnless(::matches),
                    )
                    val next = result.firstOrNull()
                    when {
                        removeBreak && next is Paragraph -> result[0] = paragraph.merge(next)
                        // Un párrafo que desaparece y se queda vacío se va, también si es el último.
                        removeBreak && paragraph.length == 0 -> Unit
                        else -> result.addFirst(paragraph)
                    }
                }
                is Table -> result.addFirst(block.copy(rows = block.rows.map { row ->
                    row.copy(cells = row.cells.map { it.copy(blocks = container(it.blocks)) })
                }))
                else -> result.addFirst(block)
            }
        }
        // Un documento nunca se queda sin párrafos.
        if (result.isEmpty() && blocks.isNotEmpty()) result.add(Paragraph())
        return result.toList()
    }

    private fun run(run: Run): Run? {
        var a = run.annotations
        var format = run.format
        if (matches(a.insertion)) {
            if (!accept) return null
            a = a.copy(insertion = null)
        }
        if (matches(a.deletion)) {
            if (accept) return null
            a = a.copy(deletion = null)
        }
        val change = a.formatChange
        if (change != null && matches(change.revision)) {
            if (!accept) format = change.previousFormat
            a = a.copy(formatChange = null)
        }
        return run.copy(format = format, annotations = a)
    }
}
