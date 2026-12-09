package com.amaranto.core.docx

/** Lee el texto de las notas al pie del archivo, por número de nota. */
internal object FootnotesReader {

    /** Letras que se guardan de una nota como mucho: el resto no cabría al pie de la página. */
    private const val MaxLength = 2000

    fun read(part: XmlNode?): Map<Int, String> {
        if (part == null) return emptyMap()
        val result = HashMap<Int, String>()
        for (note in part.all("w:footnote")) {
            // Las notas de separación (tipos separator y continuationSeparator) no llevan texto.
            if (note["w:type"] != null) continue
            val id = note["w:id"]?.toIntOrNull()?.takeIf { it > 0 } ?: continue
            val paragraphs = Nodes.blocks(note).filter { it.name == "w:p" }.map(::plain).filter { it.isNotBlank() }
            val text = paragraphs.joinToString(" ").trim().take(MaxLength)
            if (text.isNotEmpty()) result[id] = text
        }
        return result
    }

    private fun plain(paragraph: XmlNode): String {
        val text = StringBuilder()
        fun collect(node: XmlNode) {
            when (node.name) {
                "w:t" -> text.append(node.text)
                "w:tab" -> text.append(' ')
                "w:br", "w:cr" -> text.append(' ')
                "w:pPr", "w:rPr", "w:del" -> Unit
                else -> node.children.forEach(::collect)
            }
        }
        collect(paragraph)
        return text.toString().replace(Regex("\\s+"), " ").trim()
    }
}
