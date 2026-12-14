package com.amaranto.core.model.references

import com.amaranto.core.model.Document
import com.amaranto.core.model.Outline
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.link.Hyperlinks
import com.amaranto.core.model.review.RunAnnotations

/**
 * Referencias cruzadas: texto que apunta a un título o a una leyenda del mismo documento. La
 * referencia es un enlace interno al marcador oculto del destino; las de leyendas se renumeran
 * solas cuando cambia la numeración.
 */
object CrossReference {
    enum class Kind { HEADING, CAPTION }

    /** Un destino posible: su bloque, de qué tipo es y el texto con que se cita («Figura 2» o el título). */
    data class Target(val kind: Kind, val block: Int, val label: String, val description: String)

    private val CaptionPattern = Regex("^\\p{L}+ \\d+$")

    /** Los títulos y las leyendas del documento, en orden de lectura. */
    fun targets(document: Document): List<Target> {
        val result = ArrayList<Target>()
        for (heading in Outline.of(document)) {
            if (heading.text.isNotBlank()) result.add(Target(Kind.HEADING, heading.position.blockIndex, heading.text.trim(), heading.text.trim()))
        }
        for (index in document.blocks.indices) {
            val paragraph = document.block(index) as? Paragraph ?: continue
            if (References.captionLabel(paragraph) == null) continue
            val label = paragraph.runs.firstOrNull()?.text?.trim().orEmpty()
            result.add(Target(Kind.CAPTION, index, label, paragraph.text.trim()))
        }
        return result.sortedBy { it.block }
    }

    /**
     * La referencia a [block]: con [page] dice «página N»; sin ella, el texto del destino. Devuelve
     * el documento (con el marcador puesto en el destino) y el tramo a insertar, o null si no sirve.
     */
    fun reference(document: Document, block: Int, page: Int?): Pair<Document, Run>? {
        val target = targets(document).firstOrNull { it.block == block } ?: return null
        val (anchored, name) = References.anchorFor(document, block) ?: return null
        val text = if (page != null) "página $page" else target.label
        if (page != null && page < 1) return null
        return anchored to Run(text, annotations = RunAnnotations(link = Hyperlinks.internal(name)))
    }

    /** Pone al día el texto de las referencias a leyendas que quedó viejo tras renumerar. */
    fun refresh(document: Document): Document {
        val labels = HashMap<String, String>()
        for (block in document.blocks) {
            val paragraph = block as? Paragraph ?: continue
            if (References.captionLabel(paragraph) == null) continue
            val label = paragraph.runs.firstOrNull()?.text?.trim() ?: continue
            paragraph.runs.mapNotNull { it.annotations.bookmark }.distinct().forEach { labels[it] = label }
        }
        if (labels.isEmpty()) return document
        var result = document
        document.blocks.forEachIndexed { index, block ->
            val paragraph = block as? Paragraph ?: return@forEachIndexed
            if (paragraph.styleId == References.CAPTION) return@forEachIndexed
            var changed = false
            val runs = paragraph.runs.map { run ->
                val name = Hyperlinks.internalTarget(run.annotations.link)
                val label = name?.let(labels::get)
                if (label != null && run.text != label && CaptionPattern.matches(run.text)) {
                    changed = true
                    run.copy(text = label)
                } else {
                    run
                }
            }
            if (changed) result = result.replaceBlock(index, paragraph.copy(runs = runs))
        }
        return result
    }
}
