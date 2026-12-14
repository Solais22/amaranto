package com.amaranto.core.model.review

import com.amaranto.core.model.style.CharFormat

/** Datos de un cambio controlado. El tipo lo da el lugar donde se guarda. */
data class Revision(val id: Int, val author: String, val dateMillis: Long)

/** Cambio de formato pendiente de revisión; conserva el formato anterior para poder rechazarlo. */
data class FormatChange(val revision: Revision, val previousFormat: CharFormat)

/**
 * Anotaciones sobre un tramo de texto. El rango de una revisión o comentario es el conjunto
 * de runs que lo llevan, así se desplaza solo al editar.
 */
data class RunAnnotations(
    val insertion: Revision? = null,
    val deletion: Revision? = null,
    val formatChange: FormatChange? = null,
    val commentIds: Set<Int> = emptySet(),
    /** Destino del enlace (http, https, mailto o tel); null si el texto no es un enlace. */
    val link: String? = null,
    /** Nombre del marcador que cubre este texto; null si no hay. Cada nombre se usa en un solo sitio. */
    val bookmark: String? = null,
    /** Término del índice analítico que marca este texto; null si no es una entrada. */
    val indexTerm: String? = null,
) {
    companion object {
        val NONE = RunAnnotations()
    }
}

data class CommentReply(val author: String, val dateMillis: Long, val text: String)

data class Comment(
    val id: Int,
    val author: String,
    val dateMillis: Long,
    val text: String,
    val replies: List<CommentReply> = emptyList(),
    val resolved: Boolean = false,
)
