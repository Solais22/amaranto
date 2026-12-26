package com.amaranto.core.model.page

import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph

/** Tamaño del papel en vertical, en twips. */
data class PageSize(val width: Int, val height: Int) {
    companion object {
        val LETTER = PageSize(12240, 15840)
        val LEGAL = PageSize(12240, 20160)
        val A3 = PageSize(16838, 23811)
        val A4 = PageSize(11906, 16838)
        val A5 = PageSize(8391, 11906)

        /** B4 japonés (JIS), 257 × 364 mm; distinto del B4 de la norma ISO. */
        val JIS_B4 = PageSize(14570, 20636)
    }
}

enum class Orientation { PORTRAIT, LANDSCAPE }

data class Margins(val top: Int = 1440, val bottom: Int = 1440, val start: Int = 1440, val end: Int = 1440) {
    init {
        require(top >= 0 && bottom >= 0 && start >= 0 && end >= 0) { "Los márgenes no pueden ser negativos" }
    }
}

/** Cómo se ve el papel de una hoja, aparte de su color. */
enum class PaperStyle { PLAIN, RULED, GRID, DOTS, MILLIMETER }

/** Una columna de ancho propio: lo que mide y el hueco que la separa de la siguiente, en twips. */
data class PageColumn(val width: Int, val space: Int)

data class PageSetup(
    val size: PageSize = PageSize.LETTER,
    val orientation: Orientation = Orientation.PORTRAIT,
    val margins: Margins = Margins(),
    /** Color de fondo de la hoja en ARGB; null es papel blanco. */
    val color: Int? = null,
    /** Número de columnas de texto (1 a [MaxColumns]). */
    val columns: Int = 1,
    /** Espacio entre columnas, en twips. */
    val columnGap: Int = DefaultColumnGap,
    /** Texto en diagonal detrás del contenido de cada hoja (por ejemplo «BORRADOR»); null es sin marca. */
    val watermark: String? = null,
    /** Borde alrededor de la hoja; null es sin borde. */
    val pageBorder: Border? = null,
    /** Numera las líneas del cuerpo en el margen, empezando en 1 en cada hoja. */
    val lineNumbers: Boolean = false,
    /** Dónde queda el contenido de cada hoja: arriba, centrado o pegado abajo. */
    val verticalAlign: VerticalAlign = VerticalAlign.TOP,
    /** Parte las palabras largas con guion al final de la línea, según las reglas del español. */
    val hyphenation: Boolean = false,
    /** Márgenes simétricos, como un libro: en las hojas pares se intercambian el izquierdo y el derecho. */
    val mirrorMargins: Boolean = false,
    /** Dibujo del papel detrás del contenido: liso, rayado, cuadriculado, de puntos o milimétrico. */
    val paperStyle: PaperStyle = PaperStyle.PLAIN,
    /** Anchos propios de las columnas (como en Word); solo valen si hay tantos como [columns]. */
    val unevenColumns: List<PageColumn> = emptyList(),
) {
    val width: Int get() = if (orientation == Orientation.PORTRAIT) size.width else size.height
    val height: Int get() = if (orientation == Orientation.PORTRAIT) size.height else size.width
    val contentWidth: Int get() = width - margins.start - margins.end
    val contentHeight: Int get() = height - margins.top - margins.bottom

    /** Ancho de cada columna cuando son iguales, en twips. */
    val columnWidth: Int get() = (contentWidth - columnGap * (columns - 1)) / columns

    private val ownWidths: Boolean get() = columns > 1 && unevenColumns.size == columns

    /** Ancho de la columna [index], en twips. */
    fun widthOfColumn(index: Int): Int = if (ownWidths) unevenColumns[index].width.coerceAtLeast(1) else columnWidth

    /** Dónde empieza la columna [index], en twips desde el margen izquierdo. */
    fun startOfColumn(index: Int): Int =
        if (ownWidths) unevenColumns.take(index).sumOf { it.width + it.space } else index * (columnWidth + columnGap)

    init {
        require(contentWidth > 0 && contentHeight > 0) { "Los márgenes no dejan espacio para el contenido" }
        require(columns in 1..MaxColumns) { "Las columnas van de 1 a $MaxColumns" }
        require(watermark == null || watermark.length <= MaxWatermark) { "La marca de agua es demasiado larga" }
        require(columnGap >= 0 && (columns == 1 || ownWidths || columnWidth >= MinColumnWidth)) { "Las columnas no caben en la hoja" }
    }

    companion object {
        const val MaxColumns = 8
        const val DefaultColumnGap = 720
        const val MinColumnWidth = 720

        /** Letras máximas de la marca de agua. */
        const val MaxWatermark = 40
    }
}

/**
 * Un encabezado o pie: sus párrafos y los adornos de página que lleva (marcos, pestañas, bandas).
 * Cada adorno es una imagen suelta cuyos desplazamientos cuentan desde la esquina de arriba a la izquierda
 * de la hoja, y se dibuja detrás del texto en cada página donde este encabezado o pie se usa.
 */
data class HeaderFooter(val paragraphs: List<Paragraph>, val shapes: List<Image> = emptyList()) {
    init {
        require(shapes.size <= MaxShapes) { "Demasiados adornos de página" }
    }

    companion object {
        const val MaxShapes = 64
    }
}

data class Section(
    val blocks: List<Block> = listOf(Paragraph()),
    val pageSetup: PageSetup = PageSetup(),
    val header: HeaderFooter? = null,
    val footer: HeaderFooter? = null,
    /** La primera página de la sección usa [firstHeader] y [firstFooter] (vacíos si son null). */
    val differentFirstPage: Boolean = false,
    val firstHeader: HeaderFooter? = null,
    val firstFooter: HeaderFooter? = null,
    /** Las páginas pares usan [evenHeader] y [evenFooter]; las impares, el encabezado y pie normales. */
    val differentOddEven: Boolean = false,
    val evenHeader: HeaderFooter? = null,
    val evenFooter: HeaderFooter? = null,
    /** La sección sigue en la misma hoja donde acabó la anterior (salto de sección continuo) si la hoja es igual. */
    val continuous: Boolean = false,
) {
    /** El encabezado de la página número [number] (desde 1), según las variantes activas. */
    fun headerFor(number: Int, firstOfSection: Boolean): HeaderFooter? = when {
        differentFirstPage && firstOfSection -> firstHeader
        differentOddEven && number % 2 == 0 -> evenHeader
        else -> header
    }

    /** El pie de la página número [number] (desde 1), según las variantes activas. */
    fun footerFor(number: Int, firstOfSection: Boolean): HeaderFooter? = when {
        differentFirstPage && firstOfSection -> firstFooter
        differentOddEven && number % 2 == 0 -> evenFooter
        else -> footer
    }

    init {
        require(blocks.isNotEmpty()) { "Una sección necesita al menos un bloque" }
    }
}
