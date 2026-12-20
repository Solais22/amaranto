package com.amaranto.core.model.merge

/**
 * Tabla de datos de una combinación: la primera fila del archivo son los nombres de las columnas
 * y cada fila siguiente es un registro.
 */
data class DataTable(
    val headers: List<String>,
    val rows: List<List<String>>,
    /** El archivo tenía más registros de los que se leen ([Csv.MaxRecords]). */
    val truncated: Boolean = false,
) {
    val size: Int get() = rows.size

    /** Valor de cada columna en el registro [index], por nombre de columna. */
    fun record(index: Int): Map<String, String> = headers.zip(rows[index]).toMap()
}

/** Lector de archivos CSV (RFC 4180) con coma, punto y coma, tabulador o barra vertical. */
object Csv {
    /** Registros que se leen como máximo; el resto se ignora y se avisa con [DataTable.truncated]. */
    const val MaxRecords = 5000

    private val delimiters = charArrayOf(',', ';', '\t', '|')

    /** Separador que más veces aparece, fuera de comillas, en la primera fila; la coma si no hay ninguno. */
    fun detectDelimiter(text: String): Char {
        val counts = IntArray(delimiters.size)
        var quoted = false
        for (c in text.removePrefix(BOM)) {
            if (c == '"') quoted = !quoted
            if (!quoted && (c == '\n' || c == '\r')) break
            if (!quoted) delimiters.indexOf(c).takeIf { it >= 0 }?.let { counts[it]++ }
        }
        val best = counts.indices.maxByOrNull { counts[it] } ?: return ','
        return if (counts[best] == 0) ',' else delimiters[best]
    }

    fun parse(raw: String, delimiter: Char? = null): DataTable {
        val text = raw.removePrefix(BOM)
        val separator = delimiter ?: detectDelimiter(text)
        val records = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false

        fun endCell() {
            row.add(cell.toString().trim())
            cell.setLength(0)
        }
        fun endRow() {
            endCell()
            // Una línea en blanco no es un registro.
            if (!(row.size == 1 && row[0].isEmpty())) records.add(row)
            row = ArrayList()
        }

        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        quoted = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when {
                    c == '"' && cell.isBlank() -> {
                        cell.setLength(0)
                        quoted = true
                    }
                    c == separator -> endCell()
                    c == '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        endRow()
                    }
                    c == '\n' -> endRow()
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return fromRows(records)
    }

    /**
     * Arma la tabla de datos con filas ya separadas, de un CSV o de una hoja de cálculo: la primera
     * fila son los nombres de columna y las filas cortas se completan con datos vacíos.
     */
    fun fromRows(records: List<List<String>>): DataTable {
        if (records.isEmpty()) return DataTable(emptyList(), emptyList())
        val headers = cleanHeaders(records[0])
        val body = records.drop(1)
        val kept = body.take(MaxRecords)
        val rows = kept.map { fields -> List(headers.size) { fields.getOrElse(it) { "" } } }
        return DataTable(headers, rows, truncated = body.size > kept.size)
    }

    /** Nombres de columna únicos, sin vacíos y sin los signos que usan los campos de combinación. */
    private fun cleanHeaders(raw: List<String>): List<String> {
        val seen = HashMap<String, Int>()
        return raw.mapIndexed { index, header ->
            val base = header.filter { it !in MergeFields.Reserved }.trim().ifEmpty { "Columna ${index + 1}" }
            val key = base.lowercase()
            val count = (seen[key] ?: 0) + 1
            seen[key] = count
            if (count == 1) base else "$base $count"
        }
    }

    private const val BOM = "\uFEFF"
}
