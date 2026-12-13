package com.amaranto.core.model

import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.review.Comment
import com.amaranto.core.model.style.StyleSheet

/**
 * Documento inmutable. Cada cambio produce otro [Document] que comparte los elementos no
 * modificados. `blockIndex` numera los bloques de todas las secciones de forma continua.
 */
data class Document(
    val sections: List<Section> = listOf(Section()),
    val styles: StyleSheet = StyleSheet.builtIn(),
    val numbering: Numbering = Numbering(),
    val comments: Map<Int, Comment> = emptyMap(),
    /** Si no es null, el documento está protegido contra cambios. */
    val protection: com.amaranto.core.model.review.EditProtection? = null,
) {
    init {
        require(sections.isNotEmpty()) { "El documento necesita al menos una sección" }
    }

    val blockCount: Int get() = sections.sumOf { it.blocks.size }

    /** Todos los bloques del cuerpo, en orden. */
    val blocks: List<Block> get() = sections.flatMap { it.blocks }

    fun block(index: Int): Block {
        var remaining = index
        for (section in sections) {
            if (remaining < section.blocks.size) return section.blocks[remaining]
            remaining -= section.blocks.size
        }
        throw IndexOutOfBoundsException("No existe el bloque $index")
    }

    fun sectionIndexOf(blockIndex: Int): Int {
        var remaining = blockIndex
        sections.forEachIndexed { index, section ->
            if (remaining < section.blocks.size) return index
            remaining -= section.blocks.size
        }
        throw IndexOutOfBoundsException("No existe el bloque $blockIndex")
    }

    /** Sustituye los bloques [from, to). Elimina las secciones que queden vacías. */
    fun replaceBlocks(from: Int, to: Int, replacement: List<Block>): Document {
        require(from in 0..to && to <= blockCount) { "Rango de bloques no válido: $from..$to" }
        val insertInto = if (from < blockCount) sectionIndexOf(from) else sections.lastIndex
        val result = ArrayList<Section>(sections.size)
        var offset = 0
        sections.forEachIndexed { index, section ->
            val size = section.blocks.size
            val localFrom = (from - offset).coerceIn(0, size)
            val localTo = (to - offset).coerceIn(0, size)
            val touched = index == insertInto || localFrom < localTo
            if (!touched) {
                result.add(section)
            } else {
                val blocks = ArrayList<Block>(size + replacement.size)
                blocks.addAll(section.blocks.subList(0, localFrom))
                if (index == insertInto) blocks.addAll(replacement)
                blocks.addAll(section.blocks.subList(localTo, size))
                if (blocks.isNotEmpty()) result.add(section.copy(blocks = blocks))
            }
            offset += size
        }
        if (result.isEmpty()) result.add(sections[insertInto].copy(blocks = listOf(Paragraph())))
        return copy(sections = result)
    }

    fun replaceBlock(index: Int, block: Block): Document = replaceBlocks(index, index + 1, listOf(block))

    // --- Contenedores: el cuerpo del documento o una celda de tabla ---

    fun containerSize(position: DocPosition): Int {
        val cell = position.cell ?: return blockCount
        return cellOf(position.blockIndex, cell).blocks.size
    }

    /** Bloque [index] del mismo contenedor que [position]. */
    fun containerBlock(position: DocPosition, index: Int = position.localIndex): Block {
        val cell = position.cell ?: return block(index)
        return cellOf(position.blockIndex, cell).blocks[index]
    }

    fun replaceInContainer(position: DocPosition, from: Int, to: Int, replacement: List<Block>): Document {
        val address = position.cell ?: return replaceBlocks(from, to, replacement)
        val table = block(position.blockIndex) as Table
        val cell = table.cell(address.row, address.cell)
        val blocks = cell.blocks.subList(0, from) + replacement + cell.blocks.subList(to, cell.blocks.size)
        val newCell = cell.copy(blocks = blocks.ifEmpty { listOf(Paragraph()) })
        val rows = table.rows.toMutableList()
        val cells = rows[address.row].cells.toMutableList()
        cells[address.cell] = newCell
        rows[address.row] = rows[address.row].copy(cells = cells)
        return replaceBlock(position.blockIndex, table.copy(rows = rows))
    }

    private fun cellOf(blockIndex: Int, address: CellAddress) =
        (block(blockIndex) as Table).cell(address.row, address.cell)

    fun blockAt(position: DocPosition): Block = containerBlock(position)

    fun paragraphAt(position: DocPosition): Paragraph? = blockAt(position) as? Paragraph

    val startPosition: DocPosition get() = positionAtStart(0)

    val endPosition: DocPosition get() = positionAtEnd(blockCount - 1)

    /** Primera posición editable del bloque (dentro de la primera celda si es una tabla). */
    fun positionAtStart(blockIndex: Int): DocPosition =
        if (block(blockIndex) is Table) DocPosition(blockIndex, 0, CellAddress(0, 0, 0))
        else DocPosition(blockIndex, 0)

    fun positionAtEnd(blockIndex: Int): DocPosition {
        val block = block(blockIndex)
        if (block !is Table) return DocPosition(blockIndex, block.positionLength)
        val row = block.rows.lastIndex
        val cell = block.rows[row].cells.lastIndex
        val inner = block.cell(row, cell).blocks
        return DocPosition(blockIndex, inner.last().positionLength, CellAddress(row, cell, inner.lastIndex))
    }

    /** Ajusta una posición para que sea válida en este documento. */
    fun clamp(position: DocPosition): DocPosition {
        val index = position.blockIndex.coerceIn(0, blockCount - 1)
        val block = block(index)
        val address = position.cell
        if (address != null && block is Table) {
            val row = address.row.coerceIn(0, block.rows.lastIndex)
            val cell = address.cell.coerceIn(0, block.rows[row].cells.lastIndex)
            val inner = block.cell(row, cell).blocks
            val innerIndex = address.block.coerceIn(0, inner.lastIndex)
            return DocPosition(
                index,
                position.offset.coerceIn(0, inner[innerIndex].positionLength),
                CellAddress(row, cell, innerIndex),
            )
        }
        return DocPosition(index, position.offset.coerceIn(0, block.positionLength))
    }

    /** Aplica [transform] a todos los párrafos: cuerpo, celdas, encabezados y pies. */
    fun mapAllParagraphs(transform: (Paragraph) -> Paragraph): Document {
        fun mapBlock(block: Block): Block = when (block) {
            is Paragraph -> transform(block)
            is Table -> block.copy(rows = block.rows.map { row ->
                row.copy(cells = row.cells.map { cell -> cell.copy(blocks = cell.blocks.map(::mapBlock)) })
            })
            else -> block
        }
        fun mapHeader(value: HeaderFooter?) = value?.copy(paragraphs = value.paragraphs.map(transform))
        return copy(sections = sections.map {
            it.copy(blocks = it.blocks.map(::mapBlock), header = mapHeader(it.header), footer = mapHeader(it.footer))
        })
    }

    /** Texto plano del cuerpo; las celdas se separan con tabuladores. */
    fun plainText(): String = blocks.joinToString("\n") { block ->
        when (block) {
            is Paragraph -> block.text
            is Table -> block.rows.joinToString("\n") { row ->
                row.cells.joinToString("\t") { cell ->
                    cell.blocks.filterIsInstance<Paragraph>().joinToString(" ") { it.text }
                }
            }
            else -> ""
        }
    }
}
