package com.amaranto.core.model.style

/**
 * Estilos de Amaranto que no viven en todos los documentos: aparecen en la galería y se
 * añaden al documento la primera vez que se aplican. Un estilo del documento con el mismo id
 * tiene siempre prioridad sobre el del catálogo.
 */
object StyleCatalog {
    private const val Gray = 0xFF5A5A6E.toInt()
    private const val Accent = 0xFF9F2B68.toInt()
    private const val Wash = 0xFFEFEAF3.toInt()
    private const val Marker = 0xFFFFF176.toInt()

    /** Estilos de párrafo del catálogo. */
    val paragraph: List<Style> = listOf(
        Style(
            id = "Cita", name = "Cita", basedOn = StyleSheet.NORMAL, nextStyleId = StyleSheet.NORMAL,
            charFormat = CharFormat(italic = true, color = Gray),
            paragraphProperties = ParagraphProperties(indentStart = 720, indentEnd = 720, spaceBefore = 120, spaceAfter = 200),
        ),
        Style(
            id = "CitaDestacada", name = "Cita destacada", basedOn = StyleSheet.NORMAL, nextStyleId = StyleSheet.NORMAL,
            charFormat = CharFormat(bold = true, italic = true, color = Accent),
            paragraphProperties = ParagraphProperties(
                alignment = Alignment.CENTER, indentStart = 720, indentEnd = 720, spaceBefore = 200, spaceAfter = 240,
            ),
        ),
        Style(
            id = "SinEspacio", name = "Sin espacio", basedOn = StyleSheet.NORMAL, nextStyleId = "SinEspacio",
            paragraphProperties = ParagraphProperties(spaceBefore = 0, spaceAfter = 0, lineSpacing = 240),
        ),
        Style(
            id = "BloqueCodigo", name = "Bloque de código", basedOn = StyleSheet.NORMAL, nextStyleId = "BloqueCodigo",
            charFormat = CharFormat(fontFamily = "Courier New", fontSizeHalfPoints = 20),
            paragraphProperties = ParagraphProperties(spaceBefore = 0, spaceAfter = 0, lineSpacing = 240, shading = Wash),
        ),
    )

    /** Estilos de carácter del catálogo. */
    val character: List<Style> = listOf(
        Style("Enfasis", "Énfasis", StyleType.CHARACTER, charFormat = CharFormat(italic = true)),
        Style("EnfasisFuerte", "Énfasis fuerte", StyleType.CHARACTER, charFormat = CharFormat(bold = true)),
        Style("Codigo", "Código", StyleType.CHARACTER, charFormat = CharFormat(fontFamily = "Courier New", highlight = Wash)),
        Style("Tenue", "Texto tenue", StyleType.CHARACTER, charFormat = CharFormat(color = Gray)),
        Style("Marca", "Marca", StyleType.CHARACTER, charFormat = CharFormat(highlight = Marker)),
    )

    val all: List<Style> = paragraph + character

    fun find(id: String): Style? = all.firstOrNull { it.id == id }

    /**
     * Los estilos de [type] que se pueden aplicar: primero los del documento, y detrás los del
     * catálogo que el documento todavía no tiene.
     */
    fun available(sheet: StyleSheet, type: StyleType): List<Style> =
        sheet.styles.values.filter { it.type == type } + all.filter { it.type == type && sheet[it.id] == null }
}

/** Genera identificadores de estilo a partir del nombre que escribe el usuario. */
object StyleNames {
    /** Largo máximo del nombre de un estilo. */
    const val MaxLength = 60

    /** Recorta y colapsa espacios; devuelve null si no queda nada utilizable. */
    fun clean(name: String): String? =
        name.trim().replace(Regex("\\s+"), " ").take(MaxLength).trim().ifEmpty { null }

    /**
     * Un id sin espacios ni acentos que no esté en [taken]; si ya existe, añade un número.
     * Ejemplo: «Mi título» → «MiTitulo», y «MiTitulo2» si «MiTitulo» ya está.
     */
    fun idFor(name: String, taken: Set<String>): String {
        val plain = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        val base = plain.split(Regex("[^A-Za-z0-9]+"))
            .filter { it.isNotEmpty() }
            .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } }
            .ifEmpty { "Estilo" }
        if (base !in taken) return base
        var n = 2
        while ("$base$n" in taken) n++
        return "$base$n"
    }
}
