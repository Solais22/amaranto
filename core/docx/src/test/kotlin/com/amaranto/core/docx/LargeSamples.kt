package com.amaranto.core.docx

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Documentos grandes para las pruebas, escritos por trozos para no llenar la memoria. */
internal object LargeSamples {

    /** Un zip con una parte de [size] bytes hechos de repetir [unit]. */
    fun zipOfRepeated(name: String, unit: String, size: Long): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(name))
            val chunk = unit.repeat(64 * 1024).toByteArray()
            var written = 0L
            while (written < size) {
                val length = minOf(chunk.size.toLong(), size - written).toInt()
                zip.write(chunk, 0, length)
                written += length
            }
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    /**
     * Un documento con [tables] tablas de [rows] filas de [cells] celdas, cada una con un párrafo
     * y un párrafo de título antes de cada tabla. Con relleno [pad] en cada celda crece a voluntad.
     */
    fun tables(tables: Int, rows: Int, cells: Int = 5, pad: String = ""): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            fun entry(name: String, write: (OutputStream) -> Unit) {
                zip.putNextEntry(ZipEntry(name))
                write(zip)
                zip.closeEntry()
            }
            entry("[Content_Types].xml") {
                it.write(
                    ("""<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
                        """<Default Extension="xml" ContentType="application/xml"/></Types>""").toByteArray(),
                )
            }
            entry("word/document.xml") { out ->
                val writer = out.bufferedWriter()
                writer.write("""<?xml version="1.0" encoding="UTF-8"?><w:document ${Samples.Namespaces}><w:body>""")
                for (table in 0 until tables) {
                    writer.write("<w:p><w:r><w:t>Sección $table</w:t></w:r></w:p><w:tbl><w:tblGrid>")
                    repeat(cells) { writer.write("""<w:gridCol w:w="1800"/>""") }
                    writer.write("</w:tblGrid>")
                    for (row in 0 until rows) {
                        writer.write("<w:tr>")
                        for (cell in 0 until cells) {
                            writer.write(
                                """<w:tc><w:p><w:r><w:t>$table-$row-$cell$pad</w:t></w:r></w:p></w:tc>""",
                            )
                        }
                        writer.write("</w:tr>")
                    }
                    writer.write("</w:tbl>")
                }
                writer.write("""<w:p/><w:sectPr><w:pgSz w:w="12240" w:h="15840"/></w:sectPr></w:body></w:document>""")
                writer.flush()
            }
        }
        return output.toByteArray()
    }
}
