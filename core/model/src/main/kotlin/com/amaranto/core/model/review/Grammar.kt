package com.amaranto.core.model.review

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph

/** Las reglas que sabe revisar [Grammar]. */
enum class GrammarRule {
    PALABRA_REPETIDA,
    ESPACIO_DOBLE,
    ESPACIO_ANTES_DE_SIGNO,
    FALTA_ESPACIO,
    SIGNO_SIN_APERTURA,
    SIGNO_SIN_CIERRE,
    PARENTESIS_SIN_PAREJA,
    MINUSCULA_TRAS_PUNTO,
    CONTRACCION,
    EXPRESION_INCORRECTA,
}

/**
 * Una duda de gramática o de escritura en el párrafo [block]: el tramo [start]–[end] (en puntos
 * de código) conviene cambiarlo por [suggestion]; si es null, solo se avisa.
 */
data class GrammarIssue(
    val block: Int,
    val start: Int,
    val end: Int,
    val rule: GrammarRule,
    val message: String,
    val suggestion: String? = null,
)

/**
 * Revisión de gramática y escritura en español con reglas propias, sin diccionarios externos.
 * Solo avisa de lo que casi siempre es un error; ante la duda, calla.
 */
object Grammar {
    /** Párrafos revisados como máximo por pasada, para no frenar documentos enormes. */
    const val MaxParagraphs = 2000

    /** Cuántas dudas se devuelven como máximo. */
    const val MaxIssues = 500

    /** Revisa los párrafos del cuerpo de [document]. */
    fun check(document: Document): List<GrammarIssue> {
        val result = ArrayList<GrammarIssue>()
        var seen = 0
        for ((index, block) in document.blocks.withIndex()) {
            if (block !is Paragraph || block.text.isBlank()) continue
            if (++seen > MaxParagraphs || result.size >= MaxIssues) break
            result.addAll(checkText(block.text, index))
        }
        return result.take(MaxIssues)
    }

    /** Revisa un solo texto; [block] solo se copia a cada duda. */
    fun checkText(text: String, block: Int = 0): List<GrammarIssue> {
        val found = ArrayList<Raw>()
        repeated(text, found)
        doubleSpace(text, found)
        spaceBeforeSign(text, found)
        missingSpace(text, found)
        questionSigns(text, found)
        parentheses(text, found)
        lowercaseAfterPeriod(text, found)
        contractions(text, found)
        phrases(text, found)
        found.sortBy { it.start }
        // Si dos avisos se pisan, se queda el primero.
        val result = ArrayList<GrammarIssue>()
        var lastEnd = -1
        for (raw in found) {
            if (raw.start < lastEnd) continue
            lastEnd = raw.end
            result.add(
                GrammarIssue(
                    block,
                    text.codePointCount(0, raw.start),
                    text.codePointCount(0, raw.end),
                    raw.rule,
                    raw.message,
                    raw.suggestion,
                ),
            )
        }
        return result
    }

    private class Raw(val start: Int, val end: Int, val rule: GrammarRule, val message: String, val suggestion: String?)

    private fun MutableList<Raw>.add(start: Int, end: Int, rule: GrammarRule, message: String, suggestion: String? = null) {
        add(Raw(start, end, rule, message, suggestion))
    }

    // --- Palabras repetidas ---

    /** Palabras que se repiten a propósito. */
    private val AllowedRepeats = setOf("ja", "je", "ji", "jo", "ju", "no", "sí", "muy", "bla", "ha", "ay", "uy", "tic", "tac", "ñam", "chin")
    private val Repeated = Regex("""(?<![\p{L}\p{N}])(\p{L}+)([ \t]+)\1(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

    private fun repeated(text: String, out: MutableList<Raw>) {
        for (match in Repeated.findAll(text)) {
            val word = match.groupValues[1]
            if (word.lowercase() in AllowedRepeats || word.length == 1 && word.lowercase() !in setOf("a", "y", "o", "e", "u")) continue
            out.add(match.range.first, match.range.last + 1, GrammarRule.PALABRA_REPETIDA, "Palabra repetida: «$word».", word)
        }
    }

    // --- Espacios y puntuación ---

    private val DoubleSpace = Regex("""(?<=\S) {2,}(?=\S)""")

    private fun doubleSpace(text: String, out: MutableList<Raw>) {
        for (match in DoubleSpace.findAll(text)) {
            out.add(match.range.first, match.range.last + 1, GrammarRule.ESPACIO_DOBLE, "Hay más de un espacio seguido.", " ")
        }
    }

    private val SpaceBeforeSign = Regex("""(?<=[\p{L}\p{N}])[ \t]+([,.;:!?)»])""")

    private fun spaceBeforeSign(text: String, out: MutableList<Raw>) {
        for (match in SpaceBeforeSign.findAll(text)) {
            val sign = match.groupValues[1]
            // Las caritas («:)», ";D") no son puntuación.
            val after = text.getOrNull(match.range.last + 1)
            if ((sign == ":" || sign == ";") && after != null && after in ")(DPp/\\|") continue
            // Un signo de cierre que abre una frase nueva («hola ?») sí se avisa; una lista «a )» no.
            out.add(match.range.first, match.range.last + 1, GrammarRule.ESPACIO_ANTES_DE_SIGNO, "Sobra el espacio antes de «$sign».", sign)
        }
    }

    private val MissingSpace = Regex("""(?<=\p{L})([,;])(?=\p{L})""")
    private val MissingSpaceAfterPeriod = Regex("""(?<=\p{Ll}{2})\.(?=\p{Lu}\p{Ll})""")

    private fun tokenAround(text: String, index: Int): String {
        var from = index
        while (from > 0 && !text[from - 1].isWhitespace()) from--
        var to = index
        while (to < text.length && !text[to].isWhitespace()) to++
        return text.substring(from, to)
    }

    private fun missingSpace(text: String, out: MutableList<Raw>) {
        for (match in MissingSpace.findAll(text) + MissingSpaceAfterPeriod.findAll(text)) {
            val token = tokenAround(text, match.range.first)
            if ('@' in token || '/' in token || "www" in token.lowercase()) continue
            val sign = match.value
            out.add(match.range.first, match.range.last + 1, GrammarRule.FALTA_ESPACIO, "Falta un espacio después de «$sign».", "$sign ")
        }
    }

    // --- Signos de interrogación y exclamación ---

    private fun questionSigns(text: String, out: MutableList<Raw>) {
        for ((open, close) in listOf('¿' to '?', '¡' to '!')) {
            val stack = ArrayList<Int>()
            for ((i, c) in text.withIndex()) {
                when (c) {
                    open -> stack.add(i)
                    close -> {
                        // Un «?» seguido de letras o «=» es de una dirección web, no una pregunta.
                        val next = text.getOrNull(i + 1)
                        if (c == '?' && next != null && (next.isLetterOrDigit() || next == '=' || next == '&')) continue
                        if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                        else out.add(i, i + 1, GrammarRule.SIGNO_SIN_APERTURA, "Falta el signo de apertura «$open».")
                    }
                }
            }
            for (i in stack) out.add(i, i + 1, GrammarRule.SIGNO_SIN_CIERRE, "Falta el signo de cierre «$close».")
        }
    }

    // --- Paréntesis y comillas angulares ---

    private fun parentheses(text: String, out: MutableList<Raw>) {
        for ((open, close) in listOf('(' to ')', '«' to '»')) {
            val stack = ArrayList<Int>()
            for ((i, c) in text.withIndex()) {
                when {
                    c == open -> {
                        // Las caritas «:(» no cuentan.
                        val before = text.getOrNull(i - 1)
                        if (open == '(' && (before == ':' || before == ';')) continue
                        stack.add(i)
                    }
                    c == close -> {
                        val before = text.getOrNull(i - 1)
                        if (close == ')' && (before == ':' || before == ';' || isEnumerator(text, i))) continue
                        if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                        else out.add(i, i + 1, GrammarRule.PARENTESIS_SIN_PAREJA, "Falta abrir con «$open».")
                    }
                }
            }
            for (i in stack) out.add(i, i + 1, GrammarRule.PARENTESIS_SIN_PAREJA, "Falta cerrar con «$close».")
        }
    }

    /** «1)» o «a)» al empezar el párrafo: son una enumeración, no un paréntesis. */
    private fun isEnumerator(text: String, closeIndex: Int): Boolean {
        val head = text.substring(0, closeIndex).trimStart()
        return head.length in 1..3 && head.all { it.isLetterOrDigit() }
    }

    // --- Mayúscula tras punto ---

    private val Abbreviations = setOf(
        "etc", "pág", "págs", "ej", "aprox", "núm", "dpto", "vs", "ud", "uds", "sra", "srta", "sres", "art", "cap", "fig",
        "tel", "www", "pp", "vol", "ed", "cía", "avda", "admón", "atte", "cf", "dto", "máx", "mín", "ref", "sig", "tít",
    )
    private val AfterPeriod = Regex("""(?<=\p{L}{3})\.[ \t]+(\p{Ll})""")

    private fun lowercaseAfterPeriod(text: String, out: MutableList<Raw>) {
        for (match in AfterPeriod.findAll(text)) {
            val period = match.range.first
            var from = period
            while (from > 0 && text[from - 1].isLetter()) from--
            val word = text.substring(from, period).lowercase()
            // «U.S.A.», «p.ej.» y las abreviaturas conocidas no cierran una frase.
            if (word in Abbreviations || from > 0 && text[from - 1] == '.') continue
            val group = match.groups[1] ?: continue
            val letter = group.value
            out.add(group.range.first, group.range.last + 1, GrammarRule.MINUSCULA_TRAS_PUNTO, "Después de un punto se escribe mayúscula.", letter.uppercase())
        }
    }

    // --- Contracciones y expresiones ---

    private val Contraction = Regex("""(?<![\p{L}\p{N}])(de|a|De|A)[ \t]+el(?![\p{L}\p{N}])""")

    private fun contractions(text: String, out: MutableList<Raw>) {
        for (match in Contraction.findAll(text)) {
            val first = match.groupValues[1]
            val fixed = if (first.equals("de", ignoreCase = true)) "del" else "al"
            val suggestion = if (first[0].isUpperCase()) fixed.replaceFirstChar { it.uppercase() } else fixed
            out.add(match.range.first, match.range.last + 1, GrammarRule.CONTRACCION, "«$first el» se contrae en «$suggestion».", suggestion)
        }
    }

    /** Expresiones que casi siempre son un error, con su forma correcta. */
    private val Phrases = listOf(
        "haiga" to "haya",
        "porfavor" to "por favor",
        "osea" to "o sea",
        "vinistes" to "viniste",
        "fuistes" to "fuiste",
        "hicistes" to "hiciste",
        "dijistes" to "dijiste",
        "dijistes" to "dijiste",
        "más mejor" to "mejor",
        "más peor" to "peor",
        "más mayor" to "mayor",
        "más menor" to "menor",
        "a pesar que" to "a pesar de que",
        "resúmen" to "resumen",
    ).distinct().map { (wrong, right) ->
        Triple(Regex("""(?<![\p{L}\p{N}])${Regex.escape(wrong)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE), wrong, right)
    }

    private fun phrases(text: String, out: MutableList<Raw>) {
        for ((pattern, wrong, right) in Phrases) {
            for (match in pattern.findAll(text)) {
                val suggestion = if (match.value[0].isUpperCase()) right.replaceFirstChar { it.uppercase() } else right
                out.add(match.range.first, match.range.last + 1, GrammarRule.EXPRESION_INCORRECTA, "Mejor «$suggestion» que «$wrong».", suggestion)
            }
        }
    }
}
