package com.amaranto.core.model

import com.amaranto.core.model.review.Grammar
import com.amaranto.core.model.review.GrammarSpans
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GrammarSpansTest {
    @Test
    fun `el tramo sale del texto y la clave no distingue mayusculas`() {
        val issue = Grammar.checkText("Vamos a la la playa").first()
        assertEquals("la la", GrammarSpans.spanOf("Vamos a la la playa", issue))
        assertEquals(GrammarSpans.ignoreKey("Vamos a la la playa", issue), GrammarSpans.ignoreKey("Vamos a la La playa", issue))
    }

    @Test
    fun `con emojis los tramos siguen en puntos de codigo`() {
        val text = "😀 Vamos a la la playa"
        val issue = Grammar.checkText(text).first()
        assertEquals("la la", GrammarSpans.spanOf(text, issue))
    }

    @Test
    fun `un tramo fuera del texto da vacio`() {
        val issue = Grammar.checkText("Vamos a la la playa").first()
        assertTrue(GrammarSpans.spanOf("hola", issue).isEmpty())
    }
}
