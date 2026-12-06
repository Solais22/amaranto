package com.amaranto.core.engine.input

/** Cambio que pide la escritura inteligente: borrar [erase] caracteres antes del cursor y escribir [insert]. */
data class SmartReplacement(val erase: Int, val insert: String)

/**
 * Sustituciones al escribir un carácter suelto, como las que hace Word: comillas curvas,
 * raya, puntos suspensivos, © ® y flechas. Solo mira unos pocos caracteres antes del cursor.
 */
object SmartTyping {
    /** Cuántos caracteres anteriores necesita [replacement]. */
    const val Context = 3

    /** Tras estos caracteres una comilla abre en vez de cerrar. */
    private const val Openers = "([{¿¡“‘—–-/"

    /**
     * Qué hacer al escribir [typed] justo después de [before] (el texto previo del mismo párrafo,
     * o con un salto de línea si empieza uno). Devuelve null si [typed] se escribe tal cual.
     */
    fun replacement(before: String, typed: String): SmartReplacement? {
        if (typed.length != 1) return null
        val last = before.lastOrNull()
        return when (typed[0]) {
            '"' -> SmartReplacement(0, if (opens(last)) "“" else "”")
            '\'' -> SmartReplacement(0, if (opens(last)) "‘" else "’")
            '.' -> if (before.endsWith("..") && !before.endsWith("...")) SmartReplacement(2, "…") else null
            '-' -> if (before.endsWith("-") && !before.endsWith("--")) SmartReplacement(1, "—") else null
            '>' -> if (before.endsWith("-") && !before.endsWith("--")) SmartReplacement(1, "→") else null
            ')' -> when {
                before.endsWith("(c") || before.endsWith("(C") -> SmartReplacement(2, "©")
                before.endsWith("(r") || before.endsWith("(R") -> SmartReplacement(2, "®")
                else -> null
            }
            else -> null
        }
    }

    private fun opens(last: Char?): Boolean = last == null || last.isWhitespace() || last in Openers
}
