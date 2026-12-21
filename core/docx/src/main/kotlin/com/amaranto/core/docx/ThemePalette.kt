package com.amaranto.core.docx

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Los colores del tema del documento (accent1…accent6, dk1, lt1…), para resolver `a:schemeClr`. */
internal class ThemePalette(private val colors: Map<String, Int> = emptyMap()) {

    /**
     * El color ARGB opaco que lleva [holder] (un `a:solidFill`, un `a:gs`, un `a:fillRef`…), con sus
     * ajustes de luminosidad (`lumMod`, `lumOff`); null si no trae color o no se puede saber.
     */
    fun colorOf(holder: XmlNode?): Int? {
        val color = holder?.children?.firstOrNull { it.name in ColorNodes } ?: return null
        val base = when (color.name) {
            "a:srgbClr" -> Ooxml.color(color["val"])
            "a:sysClr" -> Ooxml.color(color["lastClr"])
            else -> color["val"]?.let { colors[Alias[it] ?: it] }
        } ?: return null
        var lumMod = 1.0
        var lumOff = 0.0
        for (change in color.children) {
            val amount = change["val"]?.toDoubleOrNull()?.div(100_000.0) ?: continue
            when (change.name) {
                "a:lumMod" -> lumMod = amount
                "a:lumOff" -> lumOff = amount
            }
        }
        return if (lumMod == 1.0 && lumOff == 0.0) base else adjustLightness(base, lumMod, lumOff)
    }

    private fun adjustLightness(argb: Int, mod: Double, off: Double): Int {
        val r = (argb shr 16 and 0xFF) / 255.0
        val g = (argb shr 8 and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        val high = max(r, max(g, b))
        val low = min(r, min(g, b))
        val l = (high + low) / 2
        val d = high - low
        val s = if (d == 0.0) 0.0 else d / (1 - abs(2 * l - 1))
        val h = when {
            d == 0.0 -> 0.0
            high == r -> 60 * (((g - b) / d) % 6)
            high == g -> 60 * ((b - r) / d + 2)
            else -> 60 * ((r - g) / d + 4)
        }.let { if (it < 0) it + 360 else it }
        val lightness = (l * mod + off).coerceIn(0.0, 1.0)
        val c = (1 - abs(2 * lightness - 1)) * s
        val x = c * (1 - abs((h / 60) % 2 - 1))
        val m = lightness - c / 2
        val (r1, g1, b1) = when {
            h < 60 -> Triple(c, x, 0.0)
            h < 120 -> Triple(x, c, 0.0)
            h < 180 -> Triple(0.0, c, x)
            h < 240 -> Triple(0.0, x, c)
            h < 300 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        fun channel(value: Double) = ((value + m) * 255).roundToInt().coerceIn(0, 255)
        return Ooxml.opaque(channel(r1) shl 16 or (channel(g1) shl 8) or channel(b1))
    }

    companion object {
        private val ColorNodes = setOf("a:srgbClr", "a:schemeClr", "a:sysClr")
        private val Alias = mapOf("tx1" to "dk1", "tx2" to "dk2", "bg1" to "lt1", "bg2" to "lt2")

        fun read(theme: XmlNode?): ThemePalette {
            val scheme = theme?.find("a:clrScheme") ?: return ThemePalette()
            val colors = HashMap<String, Int>()
            for (entry in scheme.children) {
                val color = entry.children.firstOrNull() ?: continue
                val value = Ooxml.color(color["val"] ?: color["lastClr"]) ?: continue
                colors[entry.name.removePrefix("a:")] = value
            }
            return ThemePalette(colors)
        }
    }
}
