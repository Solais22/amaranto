package com.amaranto.feature.editor.export

/** Nombres de archivo para los PDF. */
object PdfNames {
    private const val Extension = ".pdf"
    private const val MaxLength = 100

    /** Caracteres que algunos sistemas no admiten en un nombre de archivo. */
    private val Forbidden = Regex("""[\\/:*?"<>|\p{Cntrl}]""")

    /** El nombre que se propone para el PDF del documento [title]. */
    fun fileName(title: String): String {
        val clean = Forbidden.replace(title, "-").trim().trimStart('.').take(MaxLength).trim()
        return clean.ifEmpty { "Documento" } + Extension
    }

    /** El nombre de la imagen de la página [page] (empieza en 1) del documento [title]. */
    fun imageName(title: String, page: Int): String = baseName(title) + "-pagina-$page.png"

    /** El nombre del ZIP con todas las páginas del documento [title] como imágenes. */
    fun imagesZipName(title: String): String = baseName(title) + "-paginas.zip"

    private fun baseName(title: String): String =
        Forbidden.replace(title, "-").trim().trimStart('.').take(MaxLength).trim().ifEmpty { "Documento" }
}
