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
        "suma" to "∑", "integral" to "∫", "grados" to "°", "flecha" to "→", "producto" to "∏",
        "aprox" to "≈", "mucho" to "≫", "pocomenos" to "≪", "paratodo" to "∀", "existe" to "∃",
        "vacio" to "∅", "vacío" to "∅", "pertenece" to "∈", "union" to "∪", "unión" to "∪",
        "interseccion" to "∩", "intersección" to "∩", "angulo" to "∠", "ángulo" to "∠",
    )

    /** Las fracciones comunes tienen su propio signo. */
    private val Fractions = mapOf(
        "1/2" to "½", "1/3" to "⅓", "2/3" to "⅔", "1/4" to "¼", "3/4" to "¾",
        "1/5" to "⅕", "2/5" to "⅖", "3/5" to "⅗", "4/5" to "⅘", "1/6" to "⅙", "5/6" to "⅚",
        "1/8" to "⅛", "3/8" to "⅜", "5/8" to "⅝", "7/8" to "⅞",
    )
    private val Fraction = Regex("(?<![\\d/])(\\d+/\\d+)(?![\\d/])")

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
        text = Fraction.replace(text) { Fractions[it.value] ?: it.value }
        text = Word.replace(text) { Words[it.value] ?: it.value }
        for ((plain, symbol) in Symbols) text = text.replace(plain, symbol)
        return text
    }
}
