package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.VerticalPosition

/** Petición de medida de un párrafo y su colocación respecto al ancho disponible. */
internal data class ParagraphPlan(
    val request: ParagraphRequest,
    /** Desplazamiento del borde izquierdo del párrafo respecto al del contenedor. */
    val left: Float,
    val spaceBefore: Float,
    val spaceAfter: Float,
    val label: LabelPlan? = null,
    val shading: Int? = null,
    val border: com.amaranto.core.model.block.Border? = null,
    val keepWithNext: Boolean? = null,
    val keepLinesTogether: Boolean = false,
    val pageBreakBefore: Boolean = false,
    val widowControl: Boolean = true,
    /** Sin espacio entre este párrafo y el contiguo del mismo estilo. */
    val contextual: Boolean = false,
)

internal data class LabelPlan(val request: ParagraphRequest, val left: Float)

private const val DefaultFontHalfPoints = 22
private const val SingleSpacing = 240f
private const val MinLineSpacing = 0.5f
private const val MinExactSpacing = 0.1f

/** Con letra diminuta (un párrafo que solo sostiene una forma) la línea exacta puede ser decenas de veces la sencilla. */
private const val MaxExactSpacing = 200f

/** Lo que mide una línea sencilla respecto al tamaño de la letra. */
private const val SingleLineRatio = 1.2f
private const val MaxLineSpacing = 3f
private const val MinTextWidthRatio = 2f

/** Tamaño de las versalitas respecto a las mayúsculas, como en Word. */
private const val SmallCapsScale = 0.8f

/** Colores de los cambios controlados pendientes. */
private const val InsertionColor = 0xFF2F6FD0.toInt()
private const val LinkColor = 0xFF1A5FB4.toInt()
private const val DeletionColor = 0xFFC0392B.toInt()

/** Lo que valen los campos de encabezado y pie en esta maquetación: total de páginas y fecha de hoy. */
internal class PageFields(val total: Int, val today: String)

/** Resuelve la cascada de estilos y las sangrías de un párrafo. */
internal object RequestBuilder {

    fun style(document: Document, format: CharFormat, styleId: String?, paragraphStyleId: String): TextStyle {
        val resolved = document.styles.resolveCharFormat(format, styleId, paragraphStyleId)
        return TextStyle(
            fontFamily = resolved.fontFamily.orEmpty(),
            size = LayoutUnits.fromHalfPoints(resolved.fontSizeHalfPoints ?: DefaultFontHalfPoints),
            bold = resolved.bold == true,
            italic = resolved.italic == true,
            underline = resolved.underline == true,
            doubleUnderline = resolved.underline == true && resolved.doubleUnderline == true,
            strikethrough = resolved.strikethrough == true,
            verticalPosition = resolved.verticalPosition ?: VerticalPosition.BASELINE,
            color = resolved.color,
            highlight = resolved.highlight,
            letterSpacing = LayoutUnits.fromTwips(resolved.letterSpacing ?: 0),
        )
    }

    /** Un tramo de texto de un mismo estilo; las versalitas parten una ejecución en varios. */
    private fun styled(document: Document, paragraph: Paragraph, run: Run, pageNumber: Int?, fields: PageFields?): List<StyledRun> {
        var style = style(document, run.format, run.styleId, paragraph.styleId)
        if (run.annotations.insertion != null) style = style.copy(underline = true, color = InsertionColor)
        if (run.annotations.link != null) style = style.copy(underline = true, color = LinkColor)
        if (run.annotations.deletion != null) style = style.copy(strikethrough = true, color = DeletionColor)
        val text = when {
            run.field == FieldType.PAGE_NUMBER && pageNumber != null -> pageNumber.toString()
            run.field == FieldType.TOTAL_PAGES && fields != null -> fields.total.toString()
            run.field == FieldType.TODAY && fields != null -> fields.today
            else -> run.text
        }
        val resolved = document.styles.resolveCharFormat(run.format, run.styleId, paragraph.styleId)
        // Letra por letra para que cada posición del texto siga siendo la misma.
        if (resolved.allCaps == true) {
            return listOf(StyledRun(String(CharArray(text.length) { text[it].uppercaseChar() }), style))
        }
        if (resolved.smallCaps == true && text.any { it.isLowerCase() }) return smallCaps(text, style)
        return listOf(StyledRun(text, style))
    }

    /** Las minúsculas pasan a mayúsculas más pequeñas; las mayúsculas escritas conservan su tamaño. */
    private fun smallCaps(text: String, style: TextStyle): List<StyledRun> {
        val small = style.copy(size = style.size * SmallCapsScale)
        val parts = ArrayList<StyledRun>()
        var start = 0
        while (start < text.length) {
            val lower = text[start].isLowerCase()
            var end = start + 1
            while (end < text.length && text[end].isLowerCase() == lower) end++
            val piece = text.substring(start, end)
            parts.add(
                if (lower) StyledRun(String(CharArray(piece.length) { piece[it].uppercaseChar() }), small)
                else StyledRun(piece, style),
            )
            start = end
        }
        return parts
    }

    fun plan(
        document: Document,
        paragraph: Paragraph,
        availableWidth: Float,
        label: String? = null,
        pageNumber: Int? = null,
        fields: PageFields? = null,
        inCell: Boolean = false,
        hyphenate: Boolean = false,
    ): ParagraphPlan {
        var direct = paragraph.properties
        // Como el estilo "Tabla con cuadrícula" de Word: dentro de una celda no hay aire extra.
        if (inCell && paragraph.styleId == StyleSheet.NORMAL) {
            direct = direct.copy(
                spaceAfter = direct.spaceAfter ?: 0,
                lineSpacing = direct.lineSpacing ?: SingleSpacing.toInt(),
            )
        }
        val properties = document.styles.resolveParagraphProperties(direct, paragraph.styleId)
        val level = properties.numbering?.takeIf { it.numId != 0 }?.let { document.numbering.level(it) }

        val indentStart: Float
        val firstLine: Float
        if (level != null) {
            // En una lista la sangría la fija el nivel, salvo que se haya cambiado a mano.
            indentStart = LayoutUnits.fromTwips(paragraph.properties.indentStart ?: level.indentStart)
            firstLine = 0f
        } else {
            indentStart = LayoutUnits.fromTwips(properties.indentStart ?: 0)
            firstLine = LayoutUnits.fromTwips(properties.firstLineIndent ?: 0)
        }
        val indentEnd = LayoutUnits.fromTwips(properties.indentEnd ?: 0)
        val left = indentStart + minOf(0f, firstLine)

        val emptyStyle = style(document, paragraph.markFormat, null, paragraph.styleId)
        val width = maxOf(availableWidth - left - indentEnd, emptyStyle.size * MinTextWidthRatio)
        // Con interlineado exacto, la línea mide lo fijado: se pasa a múltiplo de la línea sencilla de la letra.
        val exact = properties.lineExact
        val styledRuns = paragraph.runs.flatMap { styled(document, paragraph, it, pageNumber, fields) }
        val spacing = if (exact != null) {
            val letter = styledRuns.maxOfOrNull { it.style.size } ?: emptyStyle.size
            (LayoutUnits.fromTwips(exact) / (letter * SingleLineRatio)).coerceIn(MinExactSpacing, MaxExactSpacing)
        } else {
            ((properties.lineSpacing ?: SingleSpacing.toInt()) / SingleSpacing).coerceIn(MinLineSpacing, MaxLineSpacing)
        }

        val request = ParagraphRequest(
            runs = styledRuns,
            emptyStyle = emptyStyle,
            width = width,
            alignment = properties.alignment ?: Alignment.START,
            rightToLeft = properties.rightToLeft == true,
            firstLineIndent = maxOf(0f, firstLine),
            otherLinesIndent = maxOf(0f, -firstLine),
            lineSpacing = spacing,
            tabStops = properties.tabStops
                .map { LayoutTab(LayoutUnits.fromTwips(it.position) - left, it.align, it.leader) }
                .filter { it.position > 0f },
            hyphenate = hyphenate,
            // Dentro de una celda no hay letra capital: el hueco no cabría en columnas estrechas.
            dropCapLines = if (inCell) 0 else (properties.dropCap ?: 0),
        )

        val labelPlan = if (level != null && !label.isNullOrEmpty()) {
            val first = paragraph.runs.firstOrNull()
            // La viñeta usa el tamaño y color del texto, sin subrayado ni resaltado.
            val labelStyle = style(
                document,
                first?.format ?: paragraph.markFormat,
                first?.styleId,
                paragraph.styleId,
            ).copy(underline = false, strikethrough = false, highlight = null)
            val hanging = LayoutUnits.fromTwips(level.hanging)
            LabelPlan(
                ParagraphRequest(
                    runs = listOf(StyledRun(label, labelStyle)),
                    emptyStyle = labelStyle,
                    width = maxOf(hanging, labelStyle.size * label.length),
                    lineSpacing = spacing,
                ),
                left = indentStart - hanging,
            )
        } else {
            null
        }

        return ParagraphPlan(
            request = request,
            left = left,
            spaceBefore = LayoutUnits.fromTwips(properties.spaceBefore ?: 0),
            spaceAfter = LayoutUnits.fromTwips(properties.spaceAfter ?: 0),
            label = labelPlan,
            shading = properties.shading,
            border = properties.border,
            keepWithNext = properties.keepWithNext,
            keepLinesTogether = properties.keepLinesTogether == true,
            pageBreakBefore = properties.pageBreakBefore == true,
            widowControl = properties.widowControl != false,
            contextual = properties.contextualSpacing == true,
        )
    }
}
