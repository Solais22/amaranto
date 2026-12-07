package com.amaranto.core.docx

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Construye archivos `.docx` pequeños para las pruebas. */
object Samples {

    const val Namespaces =
        """xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
            """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
            """xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """ +
            """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
            """xmlns:v="urn:schemas-microsoft-com:vml" """ +
            """xmlns:wps="http://schemas.microsoft.com/office/word/2010/wordprocessingShape" """ +
            """xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006""""

    fun part(root: String, content: String) = "<$root $Namespaces>$content</$root>"

    fun zip(vararg entries: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    /**
     * Un documento con el cuerpo [body]. Cada parte extra es "tipo" a XML, o "image:relación" a
     * los datos de una imagen.
     */
    fun docx(body: String, vararg parts: Pair<String, String>): ByteArray {
        val entries = ArrayList<Pair<String, String>>()
        entries.add("word/document.xml" to part("w:document", "<w:body>$body</w:body>"))
        val links = StringBuilder()
        parts.forEachIndexed { index, (kind, content) ->
            val image = kind.startsWith("image:")
            val name = if (image) "media/imagen$index.png" else "$kind.xml"
            val id = if (image) kind.substringAfter(':') else "rId$index"
            val type = if (image) "image" else kind
            links.append("""<Relationship Id="$id" Type="http://x/relationships/$type" Target="$name"/>""")
            entries.add("word/$name" to content)
        }
        entries.add("word/_rels/document.xml.rels" to "<Relationships>$links</Relationships>")
        return zip(*entries.toTypedArray())
    }
}
