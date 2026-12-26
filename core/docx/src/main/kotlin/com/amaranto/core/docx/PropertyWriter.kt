package com.amaranto.core.docx

import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import com.amaranto.core.model.style.VerticalPosition

/*
 * Propiedades de carácter y de párrafo. El orden de los elementos es el que exige el esquema
 * de Word: cambiarlo puede hacer que Word rechace el archivo.
 */

internal fun XmlWriter.revisionElement(name: String, revision: Revision, content: (XmlWriter.() -> Unit)? = null) {
    element(
        name,
        "w:id" to revision.id,
        "w:author" to revision.author,
        "w:date" to Ooxml.date(revision.dateMillis),
        content = content,
    )
}

/**
 * Los elementos que van dentro de `w:rPr`. En un estilo el resaltado se escribe como
 * sombreado, porque Word no admite ahí `w:highlight`.
 */
internal fun XmlWriter.charElements(format: CharFormat, characterStyle: String? = null, inStyle: Boolean = false) {
    if (characterStyle != null) element("w:rStyle", "w:val" to characterStyle)
    format.fontFamily?.let { element("w:rFonts", "w:ascii" to it, "w:hAnsi" to it, "w:cs" to it) }
    toggle("w:b", format.bold)
    toggle("w:i", format.italic)
    toggle("w:caps", format.allCaps)
    toggle("w:smallCaps", format.smallCaps)
    toggle("w:strike", format.strikethrough)
    format.color?.let { element("w:color", "w:val" to Ooxml.hex(it)) }
    format.letterSpacing?.let { element("w:spacing", "w:val" to it) }
    format.fontSizeHalfPoints?.let {
        element("w:sz", "w:val" to it)
        element("w:szCs", "w:val" to it)
    }
    val highlight = format.highlight
    val named = if (highlight == null || inStyle) null
    else Ooxml.Highlights.entries.firstOrNull { it.value == Ooxml.opaque(highlight) }?.key
    if (named != null) element("w:highlight", "w:val" to named)
    format.underline?.let {
                val kind = if (format.doubleUnderline == true) "double" else "single"
                element("w:u", "w:val" to if (it) kind else "none")
            }
    if (highlight != null && named == null) shading(highlight)
    format.verticalPosition?.let {
        val word = when (it) {
            VerticalPosition.BASELINE -> "baseline"
            VerticalPosition.SUPERSCRIPT -> "superscript"
            VerticalPosition.SUBSCRIPT -> "subscript"
        }
        element("w:vertAlign", "w:val" to word)
    }
}

private fun XmlWriter.toggle(name: String, value: Boolean?) {
    if (value == null) return
    element(name, "w:val" to if (value) null else "0")
}

internal fun XmlWriter.shading(color: Int) {
    element("w:shd", "w:val" to "clear", "w:color" to "auto", "w:fill" to Ooxml.hex(color))
}

/** Escribe `w:rPr` solo si hay algo que decir. */
internal fun XmlWriter.charProperties(format: CharFormat, inStyle: Boolean = false) {
    if (format == CharFormat()) return
    element("w:rPr") { charElements(format, inStyle = inStyle) }
}

/** Los elementos de `w:pPr` que van entre el estilo y las propiedades de la marca. */
internal fun XmlWriter.paragraphElements(properties: ParagraphProperties) {
    toggle("w:keepNext", properties.keepWithNext)
    toggle("w:keepLines", properties.keepLinesTogether)
    toggle("w:pageBreakBefore", properties.pageBreakBefore)
    toggle("w:widowControl", properties.widowControl)
    properties.numbering?.let {
        element("w:numPr") {
            element("w:ilvl", "w:val" to it.level)
            element("w:numId", "w:val" to it.numId)
        }
    }
    properties.border?.takeIf { it.style != com.amaranto.core.model.block.BorderStyle.NONE }?.let { border ->
        element("w:pBdr") {
            for ((side, bit) in listOf("w:top" to com.amaranto.core.model.block.Border.TOP, "w:left" to com.amaranto.core.model.block.Border.START, "w:bottom" to com.amaranto.core.model.block.Border.BOTTOM, "w:right" to com.amaranto.core.model.block.Border.END)) {
                if (!border.has(bit)) continue
                // El lado de abajo puede ser distinto (por ejemplo, más fino).
                val line = if (bit == com.amaranto.core.model.block.Border.BOTTOM) border.bottom ?: border else border
                element(
                    side,
                    "w:val" to Ooxml.BorderStyles.getValue(line.style),
                    "w:sz" to line.widthEighthPoints,
                    "w:space" to 4,
                    "w:color" to (line.color?.let(Ooxml::hex) ?: "auto"),
                )
            }
        }
    }
    properties.shading?.let { shading(it) }
    if (properties.tabStops.isNotEmpty()) {
        element("w:tabs") {
            for (stop in properties.tabStops) {
                element(
                    "w:tab",
                    "w:val" to stop.align.name.lowercase(),
                    "w:leader" to when (stop.leader) {
                        TabLeader.NONE -> null
                        TabLeader.DOTS -> "dot"
                        TabLeader.LINE -> "underscore"
                    },
                    "w:pos" to stop.position,
                )
            }
        }
    }
    toggle("w:bidi", properties.rightToLeft)
    toggle("w:contextualSpacing", properties.contextualSpacing)
    val exact = properties.lineExact
    val line = exact ?: properties.lineSpacing
    if (properties.spaceBefore != null || properties.spaceAfter != null || line != null) {
        element(
            "w:spacing",
            "w:before" to properties.spaceBefore,
            "w:after" to properties.spaceAfter,
            "w:line" to line,
            "w:lineRule" to line?.let { if (exact != null) "exact" else "auto" },
        )
    }
    val first = properties.firstLineIndent
    if (properties.indentStart != null || properties.indentEnd != null || first != null) {
        element(
            "w:ind",
            "w:left" to properties.indentStart,
            "w:right" to properties.indentEnd,
            "w:firstLine" to first?.takeIf { it >= 0 },
            "w:hanging" to first?.takeIf { it < 0 }?.let { -it },
        )
    }
    properties.alignment?.let { element("w:jc", "w:val" to Ooxml.Alignments.getValue(it)) }
    properties.outlineLevel?.let { element("w:outlineLvl", "w:val" to it) }
}
