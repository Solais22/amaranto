package com.amaranto.core.model

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.position.DocPosition

/** Un título del documento: su nivel (0 es el más alto), su texto y dónde empieza. */
data class Heading(val level: Int, val text: String, val position: DocPosition)

/** El esquema del documento, para moverse por él. */
object Outline {
    /** Los párrafos del cuerpo con nivel de esquema y texto. Los de las tablas no cuentan. */
    fun of(document: Document): List<Heading> {
        val result = ArrayList<Heading>()
        var index = 0
        for (section in document.sections) {
            for (block in section.blocks) {
                if (block is Paragraph && block.text.isNotBlank()) {
                    val level = document.styles
                        .resolveParagraphProperties(block.properties, block.styleId)
                        .outlineLevel
                    if (level != null) result.add(Heading(level, block.text.trim(), DocPosition(index, 0)))
                }
                index++
            }
        }
        return result
    }

    /**
     * Posición en [headings] del título al que pertenece el bloque [block]: el último que empieza
     * en él o antes. Es -1 si el bloque va antes del primer título.
     */
    fun indexAt(headings: List<Heading>, block: Int): Int =
        headings.indexOfLast { it.position.blockIndex <= block }

    /** El primer título que empieza después del bloque [block], o null si no hay más. */
    fun next(headings: List<Heading>, block: Int): Heading? =
        headings.firstOrNull { it.position.blockIndex > block }

    /** El último título que empieza antes del bloque [block], o null si no hay ninguno. */
    fun previous(headings: List<Heading>, block: Int): Heading? =
        headings.lastOrNull { it.position.blockIndex < block }
}

/** Cuánto tarda en leerse un texto, a un ritmo medio de lectura en pantalla. */
object ReadingTime {
    /** Palabras por minuto que se leen en pantalla. */
    const val WordsPerMinute = 200

    /** Minutos de lectura de [words] palabras, redondeados hacia arriba; 0 si no hay texto. */
    fun minutes(words: Int): Int = if (words <= 0) 0 else (words + WordsPerMinute - 1) / WordsPerMinute
}
