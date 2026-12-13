package com.amaranto.core.model.review

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.normalizeRuns
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.StyleSheet

/**
 * Compara dos documentos y deja las diferencias como cambios controlados sobre el primero: si se
 * aceptan todos, el texto queda igual al del segundo; si se rechazan, queda como estaba.
 *
 * Los párrafos se emparejan por texto y los que cambian se comparan palabra por palabra. Solo se
 * comparan los textos: un cambio de formato no se marca, y las tablas, imágenes y demás bloques
 * que no son párrafos se dejan como están (se cuentan en [Result.skippedBlocks]).
 */
object DocumentComparison {

    data class Result(
        val document: Document,
        /** Tramos de texto añadidos, incluidos los párrafos nuevos. */
        val insertions: Int,
        /** Tramos de texto quitados, incluidos los párrafos que desaparecen. */
        val deletions: Int,
        /** Bloques que no son párrafos y difieren: no se marcan. */
        val skippedBlocks: Int,
    ) {
        val hasChanges: Boolean get() = insertions + deletions > 0
    }

    /** Por encima de este producto de tamaños no se busca la mejor coincidencia: se reemplaza todo el tramo. */
    private const val MaxCells = 4_000_000

    fun compare(base: Document, other: Document, author: String, nowMillis: Long): Result {
        val flat = ArrayList<Pair<Int, Block>>()
        base.sections.forEachIndexed { index, section -> section.blocks.forEach { flat.add(index to it) } }
        val target = other.sections.flatMap { it.blocks }
        val baseKeys = flat.map { key(it.second) }
        val otherKeys = target.map { key(it) }

        val builder = Builder(base, author, nowMillis)
        val perSection = List(base.sections.size) { ArrayList<Block>() }
        var current = 0
        fun emit(section: Int, block: Block) {
            current = section
            perSection[section].add(block)
        }

        val ops = diff(baseKeys, otherKeys)
        var i = 0
        while (i < ops.size) {
            val op = ops[i]
            if (op is Op.Same) {
                emit(flat[op.base].first, flat[op.base].second)
                i++
                continue
            }
            // Un tramo de cambios: lo que sale del primero y lo que entra del segundo.
            val removed = ArrayList<Int>()
            val added = ArrayList<Int>()
            while (i < ops.size && ops[i] !is Op.Same) {
                when (val change = ops[i]) {
                    is Op.Remove -> removed.add(change.base)
                    is Op.Add -> added.add(change.other)
                    is Op.Same -> Unit
                }
                i++
            }
            val paired = minOf(removed.size, added.size)
            for (k in 0 until paired) {
                val (section, old) = flat[removed[k]]
                val new = target[added[k]]
                if (old is Paragraph && new is Paragraph) {
                    emit(section, builder.modify(old, new))
                } else {
                    builder.skipped++
                    emit(section, old)
                }
            }
            for (k in paired until removed.size) {
                val (section, old) = flat[removed[k]]
                if (old is Paragraph) emit(section, builder.drop(old)) else {
                    builder.skipped++
                    emit(section, old)
                }
            }
            for (k in paired until added.size) {
                val new = target[added[k]]
                if (new is Paragraph) emit(current, builder.add(new)) else builder.skipped++
            }
        }
        val sections = base.sections.mapIndexed { index, section -> section.copy(blocks = perSection[index]) }
        return Result(base.copy(sections = sections), builder.insertions, builder.deletions, builder.skipped)
    }

    /** Un párrafo se compara por su texto; el resto de bloques, por igualdad. */
    private fun key(block: Block): Any = if (block is Paragraph) "P:" + block.text else block

    private sealed interface Op {
        data class Same(val base: Int) : Op
        data class Remove(val base: Int) : Op
        data class Add(val other: Int) : Op
    }

    /** Subsecuencia común más larga entre dos listas; devuelve las operaciones en orden. */
    private fun diff(a: List<Any>, b: List<Any>): List<Op> {
        var start = 0
        while (start < a.size && start < b.size && a[start] == b[start]) start++
        var endA = a.size
        var endB = b.size
        while (endA > start && endB > start && a[endA - 1] == b[endB - 1]) {
            endA--
            endB--
        }
        val ops = ArrayList<Op>()
        for (k in 0 until start) ops.add(Op.Same(k))
        val n = endA - start
        val m = endB - start
        if (n.toLong() * m > MaxCells) {
            for (k in start until endA) ops.add(Op.Remove(k))
            for (k in start until endB) ops.add(Op.Add(k))
        } else {
            // table[x][y] = largo de la subsecuencia común de a[start+x..] y b[start+y..].
            val width = m + 1
            val table = IntArray((n + 1) * width)
            for (x in n - 1 downTo 0) {
                for (y in m - 1 downTo 0) {
                    table[x * width + y] = if (a[start + x] == b[start + y]) {
                        table[(x + 1) * width + y + 1] + 1
                    } else {
                        maxOf(table[(x + 1) * width + y], table[x * width + y + 1])
                    }
                }
            }
            var x = 0
            var y = 0
            while (x < n && y < m) {
                when {
                    a[start + x] == b[start + y] -> {
                        ops.add(Op.Same(start + x))
                        x++
                        y++
                    }
                    table[(x + 1) * width + y] >= table[x * width + y + 1] -> ops.add(Op.Remove(start + x++))
                    else -> ops.add(Op.Add(start + y++))
                }
            }
            while (x < n) ops.add(Op.Remove(start + x++))
            while (y < m) ops.add(Op.Add(start + y++))
        }
        for (k in 0 until a.size - endA) ops.add(Op.Same(endA + k))
        return ops
    }

    private class Builder(
        private val base: Document,
        private val author: String,
        private val nowMillis: Long,
    ) {
        var insertions = 0
        var deletions = 0
        var skipped = 0
        private var nextId = base.nextRevisionId()

        private fun revision() = Revision(nextId++, author, nowMillis)

        private fun mark(runs: List<Run>, revision: Revision, insertion: Boolean) = runs.map { run ->
            val a = run.annotations
            run.copy(annotations = if (insertion) a.copy(insertion = revision) else a.copy(deletion = revision))
        }

        /** El párrafo desaparece: su texto y su marca de párrafo quedan como borrados. */
        fun drop(paragraph: Paragraph): Paragraph {
            val rev = revision()
            deletions++
            return paragraph.copy(runs = mark(paragraph.runs, rev, insertion = false), markDeletion = rev)
        }

        /** El párrafo es nuevo: se añade con el formato del texto del segundo documento. */
        fun add(paragraph: Paragraph): Paragraph {
            val rev = revision()
            insertions++
            val style = paragraph.styleId.takeIf { base.styles[it] != null } ?: StyleSheet.NORMAL
            return Paragraph(
                runs = mark(paragraph.runs, rev, insertion = true),
                styleId = style,
                properties = ParagraphProperties(),
                markInsertion = rev,
            )
        }

        /** Mismo párrafo con otro texto: se marcan solo las palabras que cambian. */
        fun modify(old: Paragraph, new: Paragraph): Paragraph {
            val a = tokens(old.text)
            val b = tokens(new.text)
            val ops = diffTokens(a.map { it.text }, b.map { it.text })
            val runs = ArrayList<Run>()
            var i = 0
            while (i < ops.size) {
                val kind = ops[i].kind
                var j = i
                while (j < ops.size && ops[j].kind == kind) j++
                val group = ops.subList(i, j)
                when (kind) {
                    Kind.SAME -> runs.addAll(old.runsBetween(a[group.first().index].start, a[group.last().index].end))
                    Kind.REMOVE -> {
                        deletions++
                        runs.addAll(mark(old.runsBetween(a[group.first().index].start, a[group.last().index].end), revision(), insertion = false))
                    }
                    Kind.ADD -> {
                        insertions++
                        runs.addAll(mark(new.runsBetween(b[group.first().index].start, b[group.last().index].end), revision(), insertion = true))
                    }
                }
                i = j
            }
            return old.copy(runs = normalizeRuns(runs))
        }
    }

    private enum class Kind { SAME, REMOVE, ADD }
    private class TokenOp(val kind: Kind, val index: Int)
    private class Token(val text: String, val start: Int, val end: Int)

    private val TokenPattern = Regex("""\s+|[\p{L}\p{N}_]+|[^\s\p{L}\p{N}_]""")

    private fun tokens(text: String): List<Token> =
        TokenPattern.findAll(text).map { Token(it.value, it.range.first, it.range.last + 1) }.toList()

    /** Como [diff] pero con las palabras de un párrafo; el índice es el de la lista de cada lado. */
    private fun diffTokens(a: List<String>, b: List<String>): List<TokenOp> =
        diff(a, b).map { op ->
            when (op) {
                is Op.Same -> TokenOp(Kind.SAME, op.base)
                is Op.Remove -> TokenOp(Kind.REMOVE, op.base)
                is Op.Add -> TokenOp(Kind.ADD, op.other)
            }
        }
}
