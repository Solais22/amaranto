package com.amaranto.core.model.list

import com.amaranto.core.model.style.NumberingRef

enum class NumberFormat { BULLET, DECIMAL, LOWER_LETTER, UPPER_LETTER, LOWER_ROMAN, UPPER_ROMAN }

/** Nivel de lista. En [text], `%1`…`%9` se sustituyen por el contador de cada nivel. */
data class ListLevel(
    val format: NumberFormat,
    val text: String,
    val start: Int = 1,
    val indentStart: Int = 720,
    val hanging: Int = 360,
)

data class AbstractNumbering(val id: Int, val levels: List<ListLevel>) {
    init {
        require(levels.size == 9) { "Una definición de lista tiene 9 niveles" }
    }
}

data class NumberingInstance(val numId: Int, val abstractId: Int, val startOverrides: Map<Int, Int> = emptyMap())

/** Tipos de lista que se pueden crear: con viñetas, numerada, con letras o de esquema (1., 1.1., 1.1.1.). */
enum class ListKind { BULLET, DECIMAL, LOWER_LETTER, OUTLINE }

/** Definiciones abstractas e instancias de numeración, como en OOXML. */
data class Numbering(
    val abstracts: Map<Int, AbstractNumbering> = emptyMap(),
    val instances: Map<Int, NumberingInstance> = emptyMap(),
) {
    fun level(ref: NumberingRef): ListLevel? =
        instances[ref.numId]?.let { abstracts[it.abstractId] }?.levels?.get(ref.level)

    fun kindOf(numId: Int): ListKind? {
        val levels = instances[numId]?.let { abstracts[it.abstractId] }?.levels ?: return null
        val first = levels.first()
        // Una lista de esquema cuenta el segundo nivel junto con el primero: «1.1.».
        if (first.format == NumberFormat.DECIMAL && levels[1].format == NumberFormat.DECIMAL && levels[1].text.startsWith("%1.%2")) {
            return ListKind.OUTLINE
        }
        return when (first.format) {
            NumberFormat.BULLET -> ListKind.BULLET
            NumberFormat.LOWER_LETTER, NumberFormat.UPPER_LETTER -> ListKind.LOWER_LETTER
            else -> ListKind.DECIMAL
        }
    }

    /**
     * Crea una lista nueva y devuelve su `numId`. Con [firstLevel] mayor que 0, ese nivel usa el
     * formato del primero (para una lista que empieza ya dentro de otra, como una numerada en una de viñetas).
     */
    fun addList(kind: ListKind, firstLevel: Int = 0): Pair<Numbering, Int> {
        val abstractId = (abstracts.keys.maxOrNull() ?: 0) + 1
        val numId = nextNumId()
        val levels = preset(kind).toMutableList()
        if (firstLevel in 1..8 && kind != ListKind.OUTLINE) {
            val base = levels[0]
            val own = levels[firstLevel]
            levels[firstLevel] = base.copy(
                text = base.text.replace("%1", "%${firstLevel + 1}"),
                indentStart = own.indentStart,
                hanging = own.hanging,
            )
        }
        val updated = Numbering(
            abstracts + (abstractId to AbstractNumbering(abstractId, levels)),
            instances + (numId to NumberingInstance(numId, abstractId)),
        )
        return updated to numId
    }

    /**
     * Cambia cómo se numera el nivel [level] de la lista [numId]: el formato y su texto (`%n` es el
     * contador de ese nivel; el resto del texto, como «.» o «)», va tal cual). Conserva sangrías.
     */
    fun withLevelFormat(numId: Int, level: Int, format: NumberFormat, text: String): Numbering? {
        val abstractId = instances[numId]?.abstractId ?: return null
        val abstract = abstracts[abstractId] ?: return null
        val current = abstract.levels.getOrNull(level) ?: return null
        val levels = abstract.levels.toMutableList()
        levels[level] = current.copy(format = format, text = text)
        return copy(abstracts = abstracts + (abstractId to abstract.copy(levels = levels)))
    }

    /**
     * Una copia de la lista [numId] con otro formato en [level], pensada para unos pocos párrafos:
     * cuenta aparte de la original. Devuelve la numeración nueva y el `numId` de la copia.
     */
    fun detachedWithLevelFormat(numId: Int, level: Int, format: NumberFormat, text: String): Pair<Numbering, Int>? {
        val abstract = instances[numId]?.abstractId?.let { abstracts[it] } ?: return null
        val current = abstract.levels.getOrNull(level) ?: return null
        val levels = abstract.levels.toMutableList()
        levels[level] = current.copy(format = format, text = text)
        val abstractId = (abstracts.keys.maxOrNull() ?: 0) + 1
        val newId = nextNumId()
        val updated = Numbering(
            abstracts + (abstractId to AbstractNumbering(abstractId, levels)),
            instances + (newId to NumberingInstance(newId, abstractId)),
        )
        return updated to newId
    }

    /** Nueva instancia de la misma lista que reinicia [level] en [start]. */
    fun restart(numId: Int, level: Int, start: Int): Pair<Numbering, Int> {
        val source = requireNotNull(instances[numId]) { "La lista $numId no existe" }
        val newId = nextNumId()
        val instance = NumberingInstance(newId, source.abstractId, mapOf(level to start))
        return copy(instances = instances + (newId to instance)) to newId
    }

    private fun nextNumId() = (instances.keys.maxOrNull() ?: 0) + 1

    private fun preset(kind: ListKind): List<ListLevel> {
        val bullets = listOf("•", "◦", "▪")
        val ordered = when (kind) {
            ListKind.LOWER_LETTER -> listOf(NumberFormat.LOWER_LETTER, NumberFormat.LOWER_ROMAN, NumberFormat.DECIMAL)
            else -> listOf(NumberFormat.DECIMAL, NumberFormat.LOWER_LETTER, NumberFormat.LOWER_ROMAN)
        }
        return List(9) { level ->
            val indent = 720 * (level + 1)
            if (kind == ListKind.OUTLINE) {
                val text = (1..level + 1).joinToString(".") { "%$it" } + "."
                ListLevel(NumberFormat.DECIMAL, text, indentStart = indent, hanging = 360 + 180 * level)
            } else if (kind == ListKind.BULLET) {
                ListLevel(NumberFormat.BULLET, bullets[level % 3], indentStart = indent)
            } else {
                val suffix = if (kind == ListKind.LOWER_LETTER && level == 0) ")" else "."
                ListLevel(ordered[level % 3], "%${level + 1}$suffix", indentStart = indent)
            }
        }
    }
}
