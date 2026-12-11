package com.amaranto.feature.editor.proof

import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.SessionChange
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.review.Grammar
import com.amaranto.feature.editor.canvas.GrammarMarks
import com.amaranto.feature.editor.canvas.MarkedParagraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Revisa la gramática mientras se escribe. Al cambiar el texto espera a que el usuario haga una
 * pausa y revisa el documento fuera del hilo principal; si llega otro cambio antes de acabar,
 * descarta ese resultado y vuelve a empezar.
 */
internal class LiveGrammar(
    private val session: EditorSession,
    private val marks: GrammarMarks,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    private val listener: (SessionChange) -> Unit = { change ->
        if (change.textChanged) schedule(PauseMillis)
    }

    fun start() {
        session.addListener(listener)
        schedule(0L)
    }

    fun stop() {
        session.removeListener(listener)
        job?.cancel()
        job = null
    }

    /** Revisa tras [delayMillis]; una petición nueva anula la que esté esperando o calculando. */
    fun schedule(delayMillis: Long) {
        job?.cancel()
        job = scope.launch {
            delay(delayMillis)
            // El documento es inmutable: se lee aquí, en el hilo principal, y se revisa fuera de él.
            val document = session.state.document
            val found = withContext(Dispatchers.Default) { review(document) }
            marks.publish(found)
        }
    }

    private fun review(document: Document): Map<Int, MarkedParagraph> {
        val byBlock = Grammar.check(document).groupBy { it.block }
        val result = HashMap<Int, MarkedParagraph>(byBlock.size)
        for ((block, issues) in byBlock) {
            val paragraph = document.blocks.getOrNull(block) as? Paragraph ?: continue
            result[block] = MarkedParagraph(paragraph.text, issues)
        }
        return result
    }

    private companion object {
        /** Pausa tras la última tecla antes de revisar. */
        const val PauseMillis = 700L
    }
}
