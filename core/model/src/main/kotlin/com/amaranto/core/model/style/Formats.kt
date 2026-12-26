package com.amaranto.core.model.style

enum class VerticalPosition { BASELINE, SUPERSCRIPT, SUBSCRIPT }

/**
 * Formato de carácter. `null` significa "se hereda" según la cascada de estilos.
 * Los colores son ARGB; `null` en color o resaltado equivale a automático / sin resaltado.
 */
data class CharFormat(
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Boolean? = null,
    val strikethrough: Boolean? = null,
    val verticalPosition: VerticalPosition? = null,
    val fontFamily: String? = null,
    val fontSizeHalfPoints: Int? = null,
    val color: Int? = null,
    val highlight: Int? = null,
    /** Todo el texto se ve en mayúsculas sin cambiar las letras escritas. */
    val allCaps: Boolean? = null,
    /** Las minúsculas se ven como mayúsculas más pequeñas, sin cambiar las letras escritas. */
    val smallCaps: Boolean? = null,
    /** Espacio extra entre letras en veinteavos de punto (negativo las junta); null es el normal. */
    val letterSpacing: Int? = null,
    /** El subrayado se dibuja con dos líneas; solo cuenta si además [underline] está puesto. */
    val doubleUnderline: Boolean? = null,
) {
    /** Combina dos formatos: los valores de este tienen prioridad sobre los de [base]. */
    fun over(base: CharFormat): CharFormat = CharFormat(
        bold = bold ?: base.bold,
        italic = italic ?: base.italic,
        underline = underline ?: base.underline,
        strikethrough = strikethrough ?: base.strikethrough,
        verticalPosition = verticalPosition ?: base.verticalPosition,
        fontFamily = fontFamily ?: base.fontFamily,
        fontSizeHalfPoints = fontSizeHalfPoints ?: base.fontSizeHalfPoints,
        color = color ?: base.color,
        highlight = highlight ?: base.highlight,
        allCaps = allCaps ?: base.allCaps,
        smallCaps = smallCaps ?: base.smallCaps,
        letterSpacing = letterSpacing ?: base.letterSpacing,
        doubleUnderline = doubleUnderline ?: base.doubleUnderline,
    )

    companion object {
        /** Límites del espaciado entre letras, los mismos que admite Word. */
        const val MinLetterSpacing = -1584
        const val MaxLetterSpacing = 1584
    }
}

enum class Alignment { START, CENTER, END, JUSTIFY }

/** Referencia a una lista. `numId = 0` quita la numeración heredada del estilo (como en OOXML). */
data class NumberingRef(val numId: Int, val level: Int = 0) {
    init {
        require(level in 0..8) { "El nivel de lista debe estar entre 0 y 8" }
    }
}

/**
 * Propiedades de párrafo en twips (1/20 de punto). `lineSpacing` usa 240 = sencillo.
 * Una sangría de primera línea negativa es sangría francesa.
 */
/** Cómo se alinea el texto que sigue a un tabulador. */
enum class TabAlign { LEFT, CENTER, RIGHT }

/** Relleno entre el texto y el tabulador. */
enum class TabLeader { NONE, DOTS, LINE }

/** Un tabulador personalizado; [position] se mide en twips desde el margen izquierdo. */
data class TabStop(val position: Int, val align: TabAlign = TabAlign.LEFT, val leader: TabLeader = TabLeader.NONE) {
    init {
        require(position in 1..MaxPosition) { "Posición de tabulador fuera de rango" }
    }

    companion object {
        /** 22 pulgadas, el máximo de Word. */
        const val MaxPosition = 31_680
        const val MaxStops = 20
    }
}

data class ParagraphProperties(
    val alignment: Alignment? = null,
    val indentStart: Int? = null,
    val indentEnd: Int? = null,
    val firstLineIndent: Int? = null,
    val lineSpacing: Int? = null,
    val spaceBefore: Int? = null,
    val spaceAfter: Int? = null,
    val numbering: NumberingRef? = null,
    val outlineLevel: Int? = null,
    /** Tabuladores personalizados, ordenados por posición; vacío hereda los del estilo. */
    val tabStops: List<TabStop> = emptyList(),
    /** Color de fondo del párrafo (ARGB); null no tiene. */
    val shading: Int? = null,
    /** Marco alrededor del párrafo; null no tiene. */
    val border: com.amaranto.core.model.block.Border? = null,
    /** El párrafo se queda en la misma página que el siguiente; null usa lo que pide su estilo. */
    val keepWithNext: Boolean? = null,
    /** El párrafo no se parte entre dos páginas. */
    val keepLinesTogether: Boolean? = null,
    /** El párrafo empieza siempre en una página nueva. */
    val pageBreakBefore: Boolean? = null,
    /** Evita una sola línea suelta al principio o al final de una página; null lo deja activo. */
    val widowControl: Boolean? = null,
    /** Letra capital: la primera letra ocupa este número de líneas (2 a 6); null es sin letra capital. */
    val dropCap: Int? = null,
    /** El párrafo se escribe de derecha a izquierda (árabe, hebreo); null usa lo que pida su estilo. */
    val rightToLeft: Boolean? = null,
    /** No se deja espacio entre este párrafo y el de al lado si tienen el mismo estilo (listas apretadas). */
    val contextualSpacing: Boolean? = null,
    /** Altura fija de cada línea, en twips (interlineado «exacto» de Word); manda sobre [lineSpacing]. */
    val lineExact: Int? = null,
    /** El párrafo empieza en la columna siguiente (salto de columna de Word). */
    val columnBreakBefore: Boolean? = null,
) {
    fun over(base: ParagraphProperties): ParagraphProperties = ParagraphProperties(
        alignment = alignment ?: base.alignment,
        indentStart = indentStart ?: base.indentStart,
        indentEnd = indentEnd ?: base.indentEnd,
        firstLineIndent = firstLineIndent ?: base.firstLineIndent,
        lineSpacing = lineSpacing ?: base.lineSpacing,
        spaceBefore = spaceBefore ?: base.spaceBefore,
        spaceAfter = spaceAfter ?: base.spaceAfter,
        numbering = numbering ?: base.numbering,
        outlineLevel = outlineLevel ?: base.outlineLevel,
        tabStops = tabStops.ifEmpty { base.tabStops },
        shading = shading ?: base.shading,
        border = border ?: base.border,
        keepWithNext = keepWithNext ?: base.keepWithNext,
        keepLinesTogether = keepLinesTogether ?: base.keepLinesTogether,
        pageBreakBefore = pageBreakBefore ?: base.pageBreakBefore,
        widowControl = widowControl ?: base.widowControl,
        dropCap = dropCap ?: base.dropCap,
        rightToLeft = rightToLeft ?: base.rightToLeft,
        contextualSpacing = contextualSpacing ?: base.contextualSpacing,
        lineExact = lineExact ?: base.lineExact,
        columnBreakBefore = columnBreakBefore ?: base.columnBreakBefore,
    )
}

/** Estilos de título que por defecto se mantienen con el párrafo siguiente. */
val KeepWithNextStyles: Set<String> = setOf("Title", "Subtitle", "Heading1", "Heading2", "Heading3")
