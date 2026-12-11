package com.amaranto.feature.editor.canvas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.review.GrammarIssue
import com.amaranto.core.model.review.GrammarSpans

/** Las dudas de un párrafo junto con el texto que se revisó: si el párrafo cambia, dejan de valer. */
class MarkedParagraph(val text: String, val issues: List<GrammarIssue>)

/** Una duda vigente, con su párrafo y el tramo de texto al que apunta. */
class GrammarFound(val block: Int, val issue: GrammarIssue, val span: String)

/**
 * Lo que la revisión de gramática en vivo ha encontrado. El lienzo lo lee para subrayar y la
 * pestaña Revisar para listar y aplicar correcciones.
 */
class GrammarMarks {
    /** Dudas por índice de párrafo, tal como estaban en la última revisión terminada. */
    var byBlock by mutableStateOf<Map<Int, MarkedParagraph>>(emptyMap())
        private set

    /** Claves de las dudas que el usuario omitió en esta sesión. */
    var ignored by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Pide una revisión inmediata; la conecta [com.amaranto.feature.editor.proof.LiveGrammar]. */
    var onRefresh: () -> Unit = {}

    fun publish(found: Map<Int, MarkedParagraph>) {
        byBlock = found
    }

    fun ignore(key: String) {
        ignored = ignored + key
    }

    /** Las dudas del párrafo [block] que siguen valiendo para el texto actual [paragraph]. */
    fun current(block: Int, paragraph: Paragraph): List<GrammarIssue> {
        val marked = byBlock[block] ?: return emptyList()
        if (marked.text != paragraph.text) return emptyList()
        return marked.issues.filter { GrammarSpans.ignoreKey(marked.text, it) !in ignored }
    }

    /** Todas las dudas vigentes de [document], en orden de aparición. */
    fun all(document: Document): List<GrammarFound> {
        val result = ArrayList<GrammarFound>()
        for (block in byBlock.keys.sorted()) {
            val paragraph = document.blocks.getOrNull(block) as? Paragraph ?: continue
            for (issue in current(block, paragraph)) {
                result.add(GrammarFound(block, issue, GrammarSpans.spanOf(paragraph.text, issue)))
            }
        }
        return result
    }
}
