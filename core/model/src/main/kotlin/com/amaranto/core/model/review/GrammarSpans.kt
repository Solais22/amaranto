package com.amaranto.core.model.review

/** Utilidades para trabajar con el tramo de texto al que apunta una [GrammarIssue]. */
object GrammarSpans {
    /** El texto del párrafo [text] que cubre [issue]; vacío si el tramo ya no cabe. */
    fun spanOf(text: String, issue: GrammarIssue): String {
        val count = text.codePointCount(0, text.length)
        if (issue.start !in 0..count || issue.end !in issue.start..count) return ""
        return text.substring(text.offsetByCodePoints(0, issue.start), text.offsetByCodePoints(0, issue.end))
    }

    /** Clave con que se recuerda una duda omitida: la regla y el texto, sin distinguir mayúsculas. */
    fun ignoreKey(text: String, issue: GrammarIssue): String =
        "${issue.rule.name}:${spanOf(text, issue).lowercase()}"
}
