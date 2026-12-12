package com.amaranto.core.model.edit

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.VerticalMerge

/**
 * Fórmulas de una celda de tabla, a la manera de las de Word: `=SUMA(ARRIBA)`, `=PROMEDIO(B2:B5)`,
 * `=A1*3+B2`. Los nombres de las funciones y de las direcciones van en español; también se aceptan
 * los de inglés. El resultado es un texto que se escribe en la celda (no se recalcula solo).
 *
 * Las celdas se nombran con la letra de su columna y el número de su fila (A1 es la de arriba a la
 * izquierda). Los argumentos se separan con `;` o con `,`; los decimales llevan punto.
 */
object TableFormula {

    /** Decimales máximos del resultado. */
    private const val MaxDecimals = 4

    /** Letras máximas del nombre de una columna (hasta 63 columnas: A a BK). */
    private const val MaxColumnLetters = 2

    /** Resultado de la fórmula [formula] escrita en la celda ([row], [column]) como texto, o null si no es válida. */
    fun evaluate(table: Table, row: Int, column: Int, formula: String): String? {
        val source = formula.trim().removePrefix("=").trim()
        if (source.isEmpty()) return null
        val parser = Parser(source, table, row, column)
        val value = parser.parse() ?: return null
        return format(value)
    }

    /** Número que dice el texto de una celda, o null si no es un número. Acepta `$`, `€` y espacios. */
    fun parseNumber(text: String): Double? {
        var clean = text.filterNot { it.isWhitespace() || it == ' ' || it == '$' || it == '€' }
        if (clean.isEmpty()) return null
        val comma = clean.indexOf(',')
        val dot = clean.indexOf('.')
        clean = when {
            comma >= 0 && dot >= 0 ->
                // Con las dos marcas, la última es la decimal y la otra separa miles.
                if (comma > dot) clean.replace(".", "").replace(',', '.') else clean.replace(",", "")
            comma >= 0 -> if (clean.count { it == ',' } > 1) clean.replace(",", "") else clean.replace(',', '.')
            else -> clean
        }
        if (!clean.all { it.isDigit() || it == '.' || it == '-' || it == '+' || it == 'e' || it == 'E' }) return null
        return clean.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** El número escrito sin ceros sobrantes: `12`, `3.5`, `0.3333`. */
    fun format(value: Double): String {
        if (!value.isFinite()) return ""
        val rounded = java.math.BigDecimal(value).setScale(MaxDecimals, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        val text = if (rounded.scale() < 0) rounded.setScale(0).toPlainString() else rounded.toPlainString()
        return if (text == "-0") "0" else text
    }

    /** Nombre de la columna [index] (0 es A, 26 es AA). */
    fun columnName(index: Int): String =
        if (index < 26) ('A' + index).toString() else ('A' + index / 26 - 1).toString() + ('A' + index % 26)

    private fun TableCell.text(): String = blocks.filterIsInstance<Paragraph>().joinToString(" ") { it.text }

    /** Texto de la celda que cubre la columna [column] de la fila [row], o null si no hay celda. */
    private fun Table.textAt(row: Int, column: Int): String? {
        if (row !in rows.indices || column !in 0 until columnCount) return null
        val index = rows[row].cellIndexAt(column)
        if (index < 0) return null
        val cell = rows[row].cells[index]
        return if (cell.verticalMerge == VerticalMerge.CONTINUE) "" else cell.text()
    }

    private class Parser(private val text: String, private val table: Table, private val row: Int, private val column: Int) {
        private var pos = 0

        fun parse(): Double? {
            val result = try {
                expression()
            } catch (_: FormulaError) {
                return null
            }
            skipSpaces()
            return if (pos == text.length && result.isFinite()) result else null
        }

        private class FormulaError : RuntimeException(null, null, false, false)

        private fun fail(): Nothing = throw FormulaError()

        private fun skipSpaces() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < text.length) text[pos] else '\u0000'

        private fun expression(): Double {
            var value = term()
            while (true) {
                skipSpaces()
                when (peek()) {
                    '+' -> { pos++; value += term() }
                    '-' -> { pos++; value -= term() }
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                skipSpaces()
                when (peek()) {
                    '*' -> { pos++; value *= factor() }
                    '/' -> {
                        pos++
                        val divisor = factor()
                        if (divisor == 0.0) fail()
                        value /= divisor
                    }
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            skipSpaces()
            val c = peek()
            return when {
                c == '-' -> { pos++; -factor() }
                c == '+' -> { pos++; factor() }
                c == '(' -> {
                    pos++
                    val inner = expression()
                    skipSpaces()
                    if (peek() != ')') fail()
                    pos++
                    inner
                }
                c.isDigit() || c == '.' -> number()
                c.isLetter() -> wordValue()
                else -> fail()
            }
        }

        private fun number(): Double {
            val start = pos
            while (pos < text.length && (text[pos].isDigit() || text[pos] == '.')) pos++
            return text.substring(start, pos).toDoubleOrNull() ?: fail()
        }

        private fun word(): String {
            val start = pos
            while (pos < text.length && (text[pos].isLetterOrDigit() || text[pos] == '_')) pos++
            return text.substring(start, pos)
        }

        /** Una referencia a celda o una llamada a función. */
        private fun wordValue(): Double {
            val start = pos
            val name = word()
            skipSpaces()
            if (peek() == '(') {
                pos++
                return call(name.uppercase())
            }
            pos = start
            val values = reference()
            // Una celda sola cuenta como número; si está vacía vale 0, si es texto es un error.
            if (values.size != 1) fail()
            return values[0] ?: 0.0
        }

        /** Los valores que nombra una referencia: una celda (`B2`) o un rango (`A1:C3`); null es una celda vacía. */
        private fun reference(): List<Double?> {
            val first = cellRef(word())
            skipSpaces()
            if (peek() != ':') return listOf(valueAt(first.first, first.second, strict = true))
            pos++
            skipSpaces()
            val second = cellRef(word())
            val rows = minOf(first.first, second.first)..maxOf(first.first, second.first)
            val columns = minOf(first.second, second.second)..maxOf(first.second, second.second)
            return rows.flatMap { r -> columns.map { c -> valueAt(r, c, strict = false) } }
        }

        /** (fila, columna) de un nombre como `B12`. */
        private fun cellRef(name: String): Pair<Int, Int> {
            val letters = name.takeWhile { it.isLetter() }
            val digits = name.drop(letters.length)
            if (letters.isEmpty() || letters.length > MaxColumnLetters || digits.isEmpty() || !digits.all { it.isDigit() }) fail()
            var column = 0
            for (letter in letters.uppercase()) column = column * 26 + (letter - 'A' + 1)
            val rowNumber = digits.toIntOrNull() ?: fail()
            if (rowNumber < 1) fail()
            return (rowNumber - 1) to (column - 1)
        }

        /** Valor numérico de la celda; null si está vacía o no es un número (en `strict`, un texto es un error). */
        private fun valueAt(r: Int, c: Int, strict: Boolean): Double? {
            val text = table.textAt(r, c) ?: fail()
            if (text.isBlank()) return null
            return parseNumber(text) ?: if (strict) fail() else null
        }

        private fun call(name: String): Double {
            val values = ArrayList<Double>()
            skipSpaces()
            if (peek() != ')') {
                while (true) {
                    values.addAll(argument())
                    skipSpaces()
                    if (peek() == ';' || peek() == ',') {
                        pos++
                        continue
                    }
                    break
                }
            }
            skipSpaces()
            if (peek() != ')') fail()
            pos++
            return when (name) {
                "SUMA", "SUM" -> values.sum()
                "PROMEDIO", "AVERAGE" -> if (values.isEmpty()) fail() else values.average()
                "MAX" -> values.maxOrNull() ?: fail()
                "MIN" -> values.minOrNull() ?: fail()
                "CONTAR", "COUNT" -> values.size.toDouble()
                "PRODUCTO", "PRODUCT" -> if (values.isEmpty()) fail() else values.fold(1.0) { a, b -> a * b }
                else -> fail()
            }
        }

        /** Un argumento de función: una dirección (ARRIBA…), un rango, una celda o una expresión. */
        private fun argument(): List<Double> {
            skipSpaces()
            val start = pos
            if (peek().isLetter()) {
                val name = word().uppercase()
                direction(name)?.let { return it }
                pos = start
                val isReference = runCatching { reference() }.getOrNull()
                if (isReference != null) {
                    skipSpaces()
                    if (peek() == ')' || peek() == ';' || peek() == ',') return isReference.filterNotNull()
                }
                pos = start
            }
            return listOf(expression())
        }

        /** Los números contiguos de la celda hacia [name] (ARRIBA, IZQUIERDA, ABAJO, DERECHA); null si no es una dirección. */
        private fun direction(name: String): List<Double>? {
            val (dr, dc) = when (name) {
                "ARRIBA", "ABOVE" -> -1 to 0
                "ABAJO", "BELOW" -> 1 to 0
                "IZQUIERDA", "LEFT" -> 0 to -1
                "DERECHA", "RIGHT" -> 0 to 1
                else -> return null
            }
            val values = ArrayList<Double>()
            var r = row + dr
            var c = column + dc
            while (true) {
                val text = table.textAt(r, c) ?: break
                val number = parseNumber(text) ?: break
                values.add(number)
                r += dr
                c += dc
            }
            return values
        }
    }
}
