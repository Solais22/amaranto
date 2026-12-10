package com.amaranto.core.docx

/** Escribe XML escapando todo el texto y descartando los caracteres que XML no admite. */
internal class XmlWriter {
    private val output = StringBuilder()

    fun element(name: String, vararg attributes: Pair<String, Any?>, content: (XmlWriter.() -> Unit)? = null) {
        output.append('<').append(name)
        for ((attribute, value) in attributes) {
            if (value == null) continue
            output.append(' ').append(attribute).append("=\"")
            escape(value.toString(), inAttribute = true)
            output.append('"')
        }
        if (content == null) {
            output.append("/>")
        } else {
            output.append('>')
            content()
            output.append("</").append(name).append('>')
        }
    }

    fun text(value: String) = escape(value, inAttribute = false)

    /** Agrega XML ya escrito por otro [XmlWriter] (su [fragment]). */
    fun raw(xml: String) {
        output.append(xml)
    }

    /** Lo escrito hasta ahora, sin la cabecera `<?xml?>`. */
    fun fragment(): String = output.toString()

    private fun escape(value: String, inAttribute: Boolean) {
        var index = 0
        while (index < value.length) {
            val code = value.codePointAt(index)
            index += Character.charCount(code)
            when {
                code == '&'.code -> output.append("&amp;")
                code == '<'.code -> output.append("&lt;")
                code == '>'.code -> output.append("&gt;")
                code == '"'.code -> output.append("&quot;")
                // Dentro de un atributo, los saltos se perderían si no se codifican.
                code == '\r'.code -> output.append("&#13;")
                inAttribute && code == '\n'.code -> output.append("&#10;")
                inAttribute && code == '\t'.code -> output.append("&#9;")
                isAllowed(code) -> output.appendCodePoint(code)
            }
        }
    }

    private fun isAllowed(code: Int): Boolean =
        code == '\t'.code || code == '\n'.code || code in 0x20..0xD7FF || code in 0xE000..0xFFFD || code >= 0x10000

    fun bytes(): ByteArray = (Header + output).toByteArray(Charsets.UTF_8)

    companion object {
        private const val Header = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"

        fun document(
            name: String,
            vararg attributes: Pair<String, Any?>,
            content: XmlWriter.() -> Unit,
        ): ByteArray = XmlWriter().apply { element(name, *attributes, content = content) }.bytes()
    }
}
