package com.amaranto.core.docx

import com.amaranto.core.model.merge.Csv
import com.amaranto.core.model.merge.DataTable
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDateTime

/**
 * Lee la primera hoja de un libro de Excel (.xlsx) como tabla de datos para combinar correspondencia:
 * la primera fila son los nombres de columna. Se leen textos, números, fechas y horas, valores
 * lógicos y resultados de fórmulas tal como Excel los guardó; los números salen sin formato.
 * El contenido se trata como no fiable.
 */
object XlsxReader {
    private const val MaxColumns = 256
    private const val MaxRows = Csv.MaxRecords + 2

    /** @throws DocxException si el archivo no es un libro de Excel legible. */
    fun read(file: ByteArray): DataTable {
        if (OleFile.isOle(file)) {
            throw DocxException("Es un archivo .xls antiguo o con contraseña: guárdalo en Excel como .xlsx o .csv")
        }
        val pkg = DocxPackage.open(file)
        val workbook = pkg.xml("xl/workbook.xml") ?: throw DocxException("No es un libro de Excel (.xlsx)")
        val sheetPath = firstSheetPath(pkg, workbook)
        val sheet = pkg.xml(sheetPath) ?: throw DocxException("El libro no tiene hojas")
        val strings = pkg.xml("xl/sharedStrings.xml")?.all("?:si")?.map { text(it) } ?: emptyList()
        val dateStyles = dateStyles(pkg)
        val epoch = if (workbook.find("?:workbookPr")?.get("date1904") in setOf("1", "true")) Epoch1904 else Epoch1900

        val rows = ArrayList<List<String>>()
        val data = sheet.find("?:sheetData") ?: return Csv.fromRows(emptyList())
        for (row in data.all("?:row")) {
            if (rows.size >= MaxRows) break
            val cells = ArrayList<String>()
            for (cell in row.all("?:c")) {
                val column = columnOf(cell["r"].orEmpty()) ?: cells.size
                if (column >= MaxColumns) continue
                while (cells.size <= column) cells.add("")
                cells[column] = value(cell, strings, dateStyles, epoch).trim()
            }
            if (cells.any { it.isNotEmpty() }) rows.add(cells)
        }
        return Csv.fromRows(rows)
    }

    private fun firstSheetPath(pkg: DocxPackage, workbook: XmlNode): String {
        val id = workbook.find("?:sheets")?.all("?:sheet")?.firstOrNull()?.get("r:id")
        val target = id?.let { wanted ->
            pkg.xml("xl/_rels/workbook.xml.rels")?.all("?:Relationship")?.firstOrNull { it["Id"] == wanted }?.get("Target")
        }
        return when {
            target == null -> "xl/worksheets/sheet1.xml"
            target.startsWith("/") -> target.removePrefix("/")
            else -> "xl/" + target.removePrefix("./")
        }
    }

    /** Todo el texto de una cadena compartida o en línea, sin la pronunciación fonética de Excel. */
    private fun text(node: XmlNode): String {
        val out = StringBuilder()
        fun walk(n: XmlNode) {
            for (child in n.children) {
                when (child.name) {
                    "?:t" -> out.append(child.text)
                    "?:r" -> walk(child)
                    else -> Unit
                }
            }
        }
        walk(node)
        return out.toString()
    }

    private fun value(cell: XmlNode, strings: List<String>, dateStyles: Set<Int>, epoch: LocalDateTime): String {
        val raw = cell.child("?:v")?.text.orEmpty()
        return when (cell["t"]) {
            "s" -> raw.trim().toIntOrNull()?.let { strings.getOrNull(it) }.orEmpty()
            "inlineStr" -> cell.child("?:is")?.let { text(it) }.orEmpty()
            "str" -> raw
            "b" -> if (raw.trim() == "1") "Sí" else "No"
            "e" -> ""
            else -> number(raw, (cell["s"]?.toIntOrNull() ?: 0) in dateStyles, epoch)
        }
    }

    private fun number(raw: String, isDate: Boolean, epoch: LocalDateTime): String {
        val value = raw.trim().toBigDecimalOrNull() ?: return raw.trim()
        if (isDate && value.signum() >= 0 && value < MaxSerial) {
            val days = value.toBigInteger().toLong()
            val seconds = Math.round(value.remainder(BigDecimal.ONE).toDouble() * 86400)
            // Antes de marzo de 1900 Excel cuenta un día 29 de febrero que no existió.
            val moment = epoch.plusDays(if (epoch == Epoch1900 && days < 61) days + 1 else days).plusSeconds(seconds)
            val day = "%02d/%02d/%04d".format(moment.dayOfMonth, moment.monthValue, moment.year)
            return if (seconds == 0L) day else day + " %02d:%02d".format(moment.hour, moment.minute)
        }
        return value.round(MathContext(15)).stripTrailingZeros().toPlainString()
    }

    /** Posición (desde 0) de la columna de una referencia como «C7»; null si no tiene forma de referencia. */
    private fun columnOf(reference: String): Int? {
        var column = 0
        var letters = 0
        for (c in reference) {
            if (c !in 'A'..'Z' && c !in 'a'..'z') break
            column = column * 26 + (c.uppercaseChar() - 'A' + 1)
            if (++letters > 3) return null
        }
        return if (letters == 0) null else column - 1
    }

    /** Los estilos de celda que muestran fechas u horas, por su posición en la lista de estilos. */
    private fun dateStyles(pkg: DocxPackage): Set<Int> {
        val styles = pkg.xml("xl/styles.xml") ?: return emptySet()
        val custom = HashSet<Int>()
        styles.find("?:numFmts")?.all("?:numFmt")?.forEach { format ->
            val id = format["numFmtId"]?.toIntOrNull() ?: return@forEach
            if (isDateFormat(format["formatCode"].orEmpty())) custom.add(id)
        }
        val result = HashSet<Int>()
        styles.find("?:cellXfs")?.all("?:xf")?.forEachIndexed { index, xf ->
            val id = xf["numFmtId"]?.toIntOrNull() ?: return@forEachIndexed
            if (id in BuiltInDates || id in custom) result.add(index)
        }
        return result
    }

    /** Si un formato de número personalizado muestra una fecha: tiene d, m, y, h o s fuera de comillas y corchetes. */
    private fun isDateFormat(code: String): Boolean {
        var quoted = false
        var bracket = false
        for (c in code.lowercase()) {
            when {
                c == '"' -> quoted = !quoted
                quoted -> Unit
                c == '[' -> bracket = true
                c == ']' -> bracket = false
                bracket -> Unit
                c in "dmyhs" -> return true
            }
        }
        return false
    }

    private val BuiltInDates = (14..22).toSet() + (27..36) + (45..47) + (50..58)
    private val Epoch1900 = LocalDateTime.of(1899, 12, 30, 0, 0)
    private val Epoch1904 = LocalDateTime.of(1904, 1, 1, 0, 0)
    private val MaxSerial = BigDecimal(3_000_000)
}
