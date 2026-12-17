package com.amaranto.core.model.text

/**
 * Pasa una ecuación escrita con el teclado normal (x^2, sqrt(9), alfa, <=) a sus signos.
 */
object Equations {
    private val Superscripts = "0123456789+-()n".zip("⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁽⁾ⁿ").toMap()
    private val Subscripts = "0123456789+-()".zip("₀₁₂₃₄₅₆₇₈₉₊₋₍₎").toMap()

    private val Words = mapOf(
        "alfa" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "theta" to "θ",
        "lambda" to "λ", "mu" to "μ", "pi" to "π", "sigma" to "σ", "phi" to "φ", "omega" to "ω",
        "Delta" to "Δ", "Sigma" to "Σ", "Omega" to "Ω",
        "sqrt" to "√", "raiz" to "√", "raíz" to "√", "infinito" to "∞",
        "suma" to "∑", "integral" to "∫",
    )

    private val Symbols = listOf(
        "<=" to "≤", ">=" to "≥", "!=" to "≠", "+-" to "±", "->" to "→", "~=" to "≈", "*" to "×",
    )

    private val Word = Regex("\\p{L}+")
    private val Script = Regex("([\\^_])(\\(([^()]*)\\)|[+-]?\\d+|n)")

    fun format(source: String): String {
        var text = Script.replace(source) { match ->
            val table = if (match.groupValues[1] == "^") Superscripts else Subscripts
            val body = match.groups[3]?.value ?: match.groupValues[2]
            // Si algún signo no existe en pequeño, se deja tal como se escribió.
            if (body.isNotEmpty() && body.all { it in table }) body.map { table.getValue(it) }.joinToString("") else match.value
        }
        text = Word.replace(text) { Words[it.value] ?: it.value }
        for ((plain, symbol) in Symbols) text = text.replace(plain, symbol)
        return text
    }
}
