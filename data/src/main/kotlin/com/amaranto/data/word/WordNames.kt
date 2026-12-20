package com.amaranto.data.word

/** Nombres de archivo y de documento al abrir y guardar archivos de Word. */
object WordNames {
    private const val Extension = ".docx"
    private const val MaxLength = 100
    private val TextExtensions = listOf(".txt", ".md", ".markdown")
    private val WebExtensions = listOf(".html", ".htm", ".rtf", ".odt", ".ott", ".doc")

    /** Caracteres que algunos sistemas no admiten en un nombre de archivo. */
    private val Forbidden = Regex("""[\\/:*?"<>|\p{Cntrl}]""")

    /** El nombre que se propone al guardar el documento [title]. */
    fun fileName(title: String, extension: String = Extension): String {
        val clean = Forbidden.replace(title, "-").trim().trimStart('.').take(MaxLength).trim()
        return clean.ifEmpty { "Documento" } + extension
    }

    /** Si el archivo [fileName] es de texto o Markdown, no de Word. */
    fun isText(fileName: String?): Boolean {
        val name = fileName.orEmpty().lowercase()
        return TextExtensions.any { name.endsWith(it) }
    }

    /** Si [fileName] es una página web. */
    fun isHtml(fileName: String?): Boolean {
        val name = fileName.orEmpty().lowercase()
        return name.endsWith(".html") || name.endsWith(".htm")
    }

    /** Si [fileName] es un documento de OpenDocument Texto (.odt). */
    fun isOdt(fileName: String?): Boolean {
        val name = fileName.orEmpty().lowercase()
        return name.endsWith(".odt") || name.endsWith(".ott")
    }

    /** Si [fileName] es texto enriquecido (.rtf). */
    fun isRtf(fileName: String?): Boolean = fileName.orEmpty().lowercase().endsWith(".rtf")

    /** Si [fileName] es de Markdown (y se leen sus marcas). */
    fun isMarkdown(fileName: String?): Boolean {
        val name = fileName.orEmpty().lowercase()
        return name.endsWith(".md") || name.endsWith(".markdown")
    }

    /** El nombre del documento que se abre desde el archivo [fileName]. */
    fun title(fileName: String?): String {
        val name = fileName.orEmpty().substringAfterLast('/').trim()
        val known = (listOf(Extension) + TextExtensions + WebExtensions).firstOrNull { name.endsWith(it, ignoreCase = true) }
        val withoutExtension = if (known != null) name.dropLast(known.length) else name
        return withoutExtension.trim().take(MaxLength).trim().ifEmpty { "Documento importado" }
    }
}
