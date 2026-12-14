package com.amaranto.core.docx

/**
 * Pasa una ecuación de Word (OMML) a una línea de texto legible: «(a+b)/c», «x²», «√(x)», «∑_(i=1)^(n) i».
 * No dibuja la ecuación; deja escrito lo que decía, que es mejor que juntar sus letras sin más.
 */
internal object OmmlText {
    private val Superscripts = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾', 'n' to 'ⁿ', 'i' to 'ⁱ',
    )
    private val Subscripts = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄', '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '−' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
    )

    fun of(node: XmlNode): String = node.line().replace(Regex("\\s+"), " ").trim()

    /** Si todo [text] se puede escribir con letras pequeñas, las usa; si no, devuelve null. */
    private fun small(text: String, table: Map<Char, Char>): String? =
        if (text.isNotEmpty() && text.all { it in table }) text.map { table.getValue(it) }.joinToString("") else null

    /** Pone entre paréntesis lo que no es una sola «palabra», para que el orden no se pierda. */
    private fun group(text: String): String =
        if (text.isEmpty() || text.all { it.isLetterOrDigit() || it == '.' || it == ',' }) text else "($text)"

    private fun XmlNode.part(name: String): String = child(name)?.line().orEmpty().trim()

    private fun XmlNode.line(): String = when (name) {
        "m:t" -> text
        "m:f" -> "${group(part("m:num"))}/${group(part("m:den"))}"
        "m:sSup" -> part("m:e") + (small(part("m:sup"), Superscripts) ?: "^${group(part("m:sup"))}")
        "m:sSub" -> part("m:e") + (small(part("m:sub"), Subscripts) ?: "_${group(part("m:sub"))}")
        "m:sSubSup" -> {
            val sub = part("m:sub")
            val sup = part("m:sup")
            part("m:e") + (small(sub, Subscripts) ?: "_${group(sub)}") + (small(sup, Superscripts) ?: "^${group(sup)}")
        }
        "m:sPre" -> {
            val sub = part("m:sub")
            val sup = part("m:sup")
            (small(sup, Superscripts) ?: "^${group(sup)}") + (small(sub, Subscripts) ?: "_${group(sub)}") + part("m:e")
        }
        "m:rad" -> {
            val degree = part("m:deg")
            val root = when (degree) {
                "", "2" -> "√"
                "3" -> "∛"
                "4" -> "∜"
                else -> (small(degree, Superscripts) ?: "^${group(degree)}") + "√"
            }
            "$root(${part("m:e")})"
        }
        "m:nary" -> {
            val symbol = child("m:naryPr")?.child("m:chr")?.get("m:val") ?: "∫"
            val sub = part("m:sub")
            val sup = part("m:sup")
            symbol + (if (sub.isNotEmpty()) "_${group(sub)}" else "") + (if (sup.isNotEmpty()) "^${group(sup)}" else "") + " " + part("m:e")
        }
        "m:d" -> {
            val properties = child("m:dPr")
            val open = properties?.child("m:begChr")?.get("m:val") ?: "("
            val close = properties?.child("m:endChr")?.get("m:val") ?: ")"
            val separator = properties?.child("m:sepChr")?.get("m:val") ?: "|"
            open + all("m:e").joinToString(separator) { it.line().trim() } + close
        }
        "m:func" -> part("m:fName") + " " + part("m:e")
        "m:acc" -> part("m:e") + (child("m:accPr")?.child("m:chr")?.get("m:val") ?: "̂")
        "m:bar" -> part("m:e") + "̅"
        "m:limLow" -> part("m:e") + "_" + group(part("m:lim"))
        "m:limUpp" -> part("m:e") + "^" + group(part("m:lim"))
        "m:m" -> "[" + all("m:mr").joinToString("; ") { row -> row.all("m:e").joinToString(" ") { it.line().trim() } } + "]"
        "m:eqArr" -> all("m:e").joinToString("; ") { it.line().trim() }
        else -> if (name.endsWith("Pr")) "" else children.joinToString("") { it.line() }.ifEmpty { text }
    }
}
