package com.amaranto.core.engine.input

/** Idioma cuyas reglas de autocorrección se aplican. */
enum class AutoCorrectLanguage { SPANISH, ENGLISH }

/**
 * Autocorrección de palabras al escribir, como la de Word: al terminar una palabra (con un espacio
 * o un signo) se arreglan las erratas más comunes, las dos mayúsculas iniciales y la minúscula al
 * empezar una oración. Es lógica pura: solo mira el texto previo del mismo párrafo.
 *
 * Las reglas son propias y prudentes: solo se corrige lo que no admite otra lectura. Una palabra que
 * parece parte de una dirección, un usuario o un número se deja tal cual.
 */
object AutoCorrect {
    /** Cuántos caracteres anteriores necesita la autocorrección para decidir. */
    const val Context = 80

    /** Caracteres que terminan una palabra y disparan la autocorrección. */
    private const val Boundaries = " .,;:!?"

    /** Signos que pueden preceder a la primera palabra de una oración. */
    private const val Openers = "¿¡([{“‘\"'«"

    /** Si una palabra va pegada a uno de estos es parte de una dirección, un usuario o una etiqueta. */
    private const val Joiners = "@/._-#:+\\"

    /** Abreviaturas tras las cuales un punto no termina la oración. */
    private val Abbreviations = setOf(
        "etc", "ej", "pág", "pags", "pp", "vs", "sr", "sra", "srta", "dr", "dra", "ud", "uds", "núm",
        "av", "tel", "aprox", "fig", "cap", "mr", "mrs", "ms", "st", "no", "vol", "ed", "cía",
    )

    /** Solo erratas sin otra lectura posible: nada que sea también una palabra válida («practica», «numero»…). */
    private val SpanishTypos = mapOf(
        "tambien" to "también", "ademas" to "además", "aqui" to "aquí", "alli" to "allí",
        "ahi" to "ahí", "asi" to "así", "despues" to "después", "estan" to "están",
        "manana" to "mañana", "mañna" to "mañana", "tambn" to "también", "porfavor" to "por favor",
        "xq" to "porque", "mexico" to "México", "españa" to "España", "ingles" to "inglés",
        "musica" to "música", "camara" to "cámara", "util" to "útil", "facil" to "fácil",
        "dificil" to "difícil", "rapido" to "rápido", "unico" to "único", "basico" to "básico",
        "tecnico" to "técnico", "habia" to "había", "podria" to "podría", "tendria" to "tendría",
        "atravez" to "a través", "osea" to "o sea", "enserio" to "en serio", "nisiquiera" to "ni siquiera",
        "apesar" to "a pesar", "derrepente" to "de repente", "deacuerdo" to "de acuerdo",
        "aveces" to "a veces", "sinembargo" to "sin embargo", "pdf" to "PDF",
    )

    private val EnglishTypos = mapOf(
        "teh" to "the", "adn" to "and", "recieve" to "receive", "definately" to "definitely",
        "seperate" to "separate", "occured" to "occurred", "wich" to "which", "becuase" to "because",
        "untill" to "until", "thier" to "their", "dont" to "don't", "cant" to "can't",
        "wont" to "won't", "didnt" to "didn't", "doesnt" to "doesn't", "isnt" to "isn't",
        "im" to "I'm", "ive" to "I've", "i" to "I", "alot" to "a lot", "tommorow" to "tomorrow",
    )

    /**
     * Qué hacer al escribir [typed] justo después de [before] (el texto previo del mismo párrafo).
     * Devuelve null si no hay nada que corregir. Solo actúa al terminar una palabra.
     */
    fun replacement(before: String, typed: String, language: AutoCorrectLanguage): SmartReplacement? {
        if (typed.length != 1 || typed[0] !in Boundaries) return null
        val fix = fixLastWord(before, language) ?: return null
        return SmartReplacement(fix.length, fix.corrected + typed)
    }

    /**
     * Como [replacement] para teclados que entregan la palabra junto con su terminador ("wrd "):
     * devuelve el texto ya corregido, o null si no cambia nada.
     */
    fun correctedText(before: String, typed: String, language: AutoCorrectLanguage): String? {
        if (typed.length < 2 || typed.last() !in Boundaries) return null
        val head = typed.dropLast(1)
        if (head.any { !it.isLetter() }) return null
        val fix = fixLastWord(before + head, language) ?: return null
        // La palabra entera estaba en [typed] o empezaba antes: solo se cambia lo que cae dentro.
        if (fix.length > head.length) return null
        return fix.corrected + typed.last()
    }

    private class Fix(val length: Int, val corrected: String)

    private fun fixLastWord(before: String, language: AutoCorrectLanguage): Fix? {
        var start = before.length
        while (start > 0 && before[start - 1].isLetter()) start--
        if (start == before.length) return null
        val word = before.substring(start)
        if (start > 0) {
            val previous = before[start - 1]
            if (previous.isDigit() || previous in Joiners || previous == '\'' || previous == '’') return null
        }
        val startsSentence = startsSentence(before.substring(0, start), before.length >= Context)
        var corrected = correctWord(word, language)
        if (startsSentence && corrected[0].isLowerCase()) corrected = corrected.replaceFirstChar { it.uppercaseChar() }
        return if (corrected == word) null else Fix(word.length, corrected)
    }

    private fun correctWord(word: String, language: AutoCorrectLanguage): String {
        val allCaps = word.length > 1 && word.all { it.isUpperCase() }
        if (allCaps) return word
        val lower = word.lowercase()
        val table = if (language == AutoCorrectLanguage.SPANISH) SpanishTypos else EnglishTypos
        val known = table[lower]
        if (known != null && (word == lower || word == lower.replaceFirstChar { it.uppercaseChar() })) {
            return if (word[0].isUpperCase()) known.replaceFirstChar { it.uppercaseChar() } else known
        }
        // «TOdo» → «Todo»: dos mayúsculas iniciales y el resto en minúscula.
        if (word.length >= 3 && word[0].isUpperCase() && word[1].isUpperCase() && word.drop(2).all { it.isLowerCase() }) {
            return word[0] + word.substring(1).lowercase()
        }
        if (language == AutoCorrectLanguage.SPANISH && word == lower && word.length >= 6) {
            // Las palabras en -ción y -sión siempre llevan tilde: «informacion» → «información».
            if (lower.endsWith("cion")) return word.dropLast(4) + "ción"
            if (lower.endsWith("sion")) return word.dropLast(4) + "sión"
        }
        return word
    }

    /**
     * Si una palabra que sigue a [prefix] abre una oración. [truncated] indica que [prefix] es solo
     * el final de un texto más largo, así que su principio no es el del párrafo.
     */
    private fun startsSentence(prefix: String, truncated: Boolean): Boolean {
        var end = prefix.length
        while (end > 0 && prefix[end - 1] in Openers) end--
        val body = prefix.substring(0, end)
        val trimmed = body.trimEnd(' ', '\t')
        // Principio del párrafo, si de verdad se ve desde el principio.
        if (trimmed.isEmpty()) return !truncated
        val last = trimmed.last()
        if (last == '\n') return true
        // Tras un punto o un signo debe haber un espacio: «a.b» no empieza oración.
        if (trimmed.length == body.length) return false
        return when (last) {
            '!', '?', '…' -> true
            '.' -> !endsWithAbbreviation(trimmed.dropLast(1))
            else -> false
        }
    }

    /** Si el texto termina en una abreviatura, una inicial suelta o un número. */
    private fun endsWithAbbreviation(text: String): Boolean {
        var start = text.length
        while (start > 0 && text[start - 1].isLetter()) start--
        val token = text.substring(start)
        if (token.isEmpty()) return text.lastOrNull()?.isDigit() == true
        return token.length == 1 || token.lowercase() in Abbreviations
    }
}
