package com.amaranto.core.docx

import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import com.amaranto.core.model.style.VerticalPosition

/** Fuentes del tema del documento: "Cuerpo" y "Encabezados" en Word. */
internal data class ThemeFonts(val major: String? = null, val minor: String? = null) {
    companion object {
        fun read(theme: XmlNode?): ThemeFonts {
            val scheme = theme?.find("a:fontScheme") ?: return ThemeFonts()
            fun latin(name: String) = scheme.child(name)?.child("a:latin")?.get("typeface")?.takeIf { it.isNotBlank() }
            return ThemeFonts(latin("a:majorFont"), latin("a:minorFont"))
        }
    }
}

/** Lee las propiedades de carácter (`w:rPr`) y de párrafo (`w:pPr`). */
internal class PropertyReader(private val theme: ThemeFonts, private val losses: LossReport) {

    fun charFormat(properties: XmlNode?): CharFormat {
        if (properties == null) return CharFormat()
        if (Unsupported.any { Ooxml.toggle(properties.child(it)) == true }) losses.add(Loss.FORMATTING)
        val strike = Ooxml.toggle(properties.child("w:strike"))
        val doubleStrike = Ooxml.toggle(properties.child("w:dstrike"))
        val highlight = Ooxml.Highlights[properties.value("w:highlight")]
            ?: Ooxml.color(properties.child("w:shd")?.get("w:fill"))
        return CharFormat(
            bold = Ooxml.toggle(properties.child("w:b")),
            italic = Ooxml.toggle(properties.child("w:i")),
            underline = properties.value("w:u")?.let { it != "none" },
            doubleUnderline = (properties.value("w:u") == "double").takeIf { it },
            strikethrough = if (strike == true || doubleStrike == true) true else strike ?: doubleStrike,
            verticalPosition = when (properties.value("w:vertAlign")) {
                "superscript" -> VerticalPosition.SUPERSCRIPT
                "subscript" -> VerticalPosition.SUBSCRIPT
                "baseline" -> VerticalPosition.BASELINE
                else -> null
            },
            fontFamily = properties.child("w:rFonts")?.let(::fontFamily),
            fontSizeHalfPoints = properties.value("w:sz")?.toIntOrNull()?.takeIf { it in 1..3276 },
            color = Ooxml.color(properties.value("w:color")),
            highlight = highlight,
            allCaps = Ooxml.toggle(properties.child("w:caps")),
            smallCaps = Ooxml.toggle(properties.child("w:smallCaps")),
            letterSpacing = properties.value("w:spacing")?.toIntOrNull()
                ?.takeIf { it in CharFormat.MinLetterSpacing..CharFormat.MaxLetterSpacing && it != 0 },
        )
    }

    private fun fontFamily(fonts: XmlNode): String? {
        // Una referencia al tema tiene prioridad sobre el nombre escrito, como en Word.
        val reference = fonts["w:asciiTheme"] ?: fonts["w:hAnsiTheme"]
        val fromTheme = when {
            reference == null -> null
            reference.startsWith("major") -> theme.major
            else -> theme.minor
        }
        return fromTheme ?: (fonts["w:ascii"] ?: fonts["w:hAnsi"])?.takeIf { it.isNotBlank() }
    }

    fun paragraphProperties(properties: XmlNode?): ParagraphProperties {
        if (properties == null) return ParagraphProperties()
        val frame = paragraphBorder(properties.child("w:pBdr"))
        val shading = Ooxml.color(properties.child("w:shd")?.get("w:fill"))
        val indent = properties.child("w:ind")
        val hanging = Ooxml.twips(indent?.get("w:hanging"))
        val spacing = properties.child("w:spacing")
        val rule = spacing?.get("w:lineRule")
        val line = Ooxml.twips(spacing?.get("w:line"))
        val proportional = rule == null || rule == "auto"
        val exact = rule == "exact" && line != null && line > 0
        if (line != null && !proportional && !exact) losses.add(Loss.FORMATTING)
        return ParagraphProperties(
            alignment = Ooxml.alignment(properties.value("w:jc")),
            indentStart = within(Ooxml.twips(indent?.get("w:start") ?: indent?.get("w:left"))),
            indentEnd = within(Ooxml.twips(indent?.get("w:end") ?: indent?.get("w:right"))),
            firstLineIndent = within(
                if (hanging != null) -hanging.coerceAtLeast(-MaxTwips) else Ooxml.twips(indent?.get("w:firstLine")),
            ),
            lineSpacing = line?.takeIf { proportional && it > 0 }?.coerceAtMost(MaxTwips),
            lineExact = line?.takeIf { exact }?.coerceAtMost(MaxTwips),
            spaceBefore = Ooxml.twips(spacing?.get("w:before"))?.coerceIn(0, MaxTwips),
            spaceAfter = Ooxml.twips(spacing?.get("w:after"))?.coerceIn(0, MaxTwips),
            numbering = numbering(properties.child("w:numPr")),
            outlineLevel = properties.value("w:outlineLvl")?.toIntOrNull()?.takeIf { it in 0..8 },
            tabStops = tabStops(properties.child("w:tabs")),
            shading = shading,
            border = frame,
            keepWithNext = Ooxml.toggle(properties.child("w:keepNext")),
            keepLinesTogether = Ooxml.toggle(properties.child("w:keepLines")),
            pageBreakBefore = Ooxml.toggle(properties.child("w:pageBreakBefore")),
            widowControl = Ooxml.toggle(properties.child("w:widowControl")),
            rightToLeft = Ooxml.toggle(properties.child("w:bidi")),
            contextualSpacing = Ooxml.toggle(properties.child("w:contextualSpacing")),
        )
    }

    /** El marco de un párrafo: Amaranto usa un solo borde para los cuatro lados, así que otros distintos se avisan como pérdida. */
    private fun paragraphBorder(node: XmlNode?): Border? {
        if (node == null) return null
        val sides = listOf("w:top", "w:left", "w:bottom", "w:right").mapNotNull { node.child(it) }
        val first = sides.firstOrNull { Ooxml.borderStyle(it["w:val"]) != BorderStyle.NONE } ?: return null
        val style = Ooxml.borderStyle(first["w:val"])
        // Los lados que de verdad se dibujan: un subrayado de título trae solo el de abajo.
        var mask = 0
        for ((name, bit) in listOf("w:top" to Border.TOP, "w:left" to Border.START, "w:bottom" to Border.BOTTOM, "w:right" to Border.END)) {
            val side = node.child(name) ?: continue
            if (Ooxml.borderStyle(side["w:val"]) != BorderStyle.NONE) mask = mask or bit
        }
        if (mask == 0) return null
        fun line(side: XmlNode) = Border(
            style = Ooxml.borderStyle(side["w:val"]),
            widthEighthPoints = side["w:sz"]?.toIntOrNull()?.coerceIn(1, 96) ?: 4,
            color = Ooxml.color(side["w:color"]),
        )
        val top = line(first)
        fun sameAsFirst(side: XmlNode) = Ooxml.borderStyle(side["w:val"]) == BorderStyle.NONE || line(side) == top
        // Un título con línea gruesa arriba y fina abajo es muy común: el lado de abajo se guarda aparte.
        val bottomNode = node.child("w:bottom")
        val bottomDiffers = bottomNode != null && Border.BOTTOM and mask != 0 && !sameAsFirst(bottomNode)
        val others = sides.filter { it !== bottomNode || !bottomDiffers }
        val same = others.all(::sameAsFirst)
        if (!same) losses.add(Loss.FORMATTING)
        return top.copy(sides = mask, bottom = if (bottomDiffers && same) line(bottomNode!!) else null)
    }

    /** Tabuladores izquierdo, centrado y derecho; los decimales y de barra se leen como izquierdos. */
    private fun tabStops(tabs: XmlNode?): List<TabStop> {
        val stops = tabs?.children.orEmpty().filter { it.name == "w:tab" }.mapNotNull { tab ->
            val position = Ooxml.twips(tab["w:pos"])?.takeIf { it in 1..TabStop.MaxPosition } ?: return@mapNotNull null
            val kind = tab["w:val"]
            if (kind == "clear" || kind == "bar") return@mapNotNull null
            val align = when (kind) {
                "center" -> TabAlign.CENTER
                "right", "end" -> TabAlign.RIGHT
                else -> TabAlign.LEFT
            }
            val leader = when (tab["w:leader"]) {
                "dot", "middleDot" -> TabLeader.DOTS
                "underscore", "hyphen", "heavy" -> TabLeader.LINE
                else -> TabLeader.NONE
            }
            TabStop(position, align, leader)
        }
        return stops.sortedBy { it.position }.distinctBy { it.position }.take(TabStop.MaxStops)
    }

    private fun within(twips: Int?): Int? = twips?.coerceIn(-MaxTwips, MaxTwips)

    private fun numbering(properties: XmlNode?): NumberingRef? {
        val numId = properties?.value("w:numId")?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val level = properties.value("w:ilvl")?.toIntOrNull() ?: 0
        return NumberingRef(numId, level.coerceIn(0, 8))
    }

    private companion object {
        /** 22 pulgadas, la medida más grande que admite Word. */
        const val MaxTwips = 31_680

        val Unsupported = listOf("w:vanish")
    }
}
