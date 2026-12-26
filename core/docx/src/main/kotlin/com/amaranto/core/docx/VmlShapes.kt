package com.amaranto.core.docx

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePoint
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.TextWrap
import kotlin.math.roundToInt

/** Las medidas de una hoja de Word, en EMU: su tamaño y lo que miden sus márgenes. */
internal class Sheet(
    val width: Double, val height: Double, val left: Double, val right: Double, val top: Double, val bottom: Double,
    /** Donde empieza el párrafo del encabezado o pie, desde arriba de la hoja: lo que mide `relativeFrom="paragraph"`. */
    val paragraphTop: Double = top,
)

/** Dónde empieza una pieza a lo largo de un eje de la hoja, según cómo la ancla Word. */
internal object Anchoring {
    /** Respecto a qué se miden las posiciones cuando no se dice "la hoja". */
    private val MarginLike = setOf(
        "margin", "column", "text", "char", "paragraph", "para", "line",
        "leftMargin", "rightMargin", "topMargin", "bottomMargin", "insideMargin", "outsideMargin",
    )

    /**
     * El comienzo de una pieza de [size] en un eje de [sheetLength], con márgenes [marginStart] y [marginEnd].
     * [relative] es lo que dice `relativeFrom`; [align] el alineado ("center", "left"…) y [offset] la distancia fija.
     */
    fun start(
        relative: String?, align: String?, offset: Double?, size: Double,
        sheetLength: Double, marginStart: Double, marginEnd: Double,
    ): Double {
        val fromMargin = relative == null || relative in MarginLike
        val base = if (fromMargin) marginStart else 0.0
        val room = if (fromMargin) sheetLength - marginStart - marginEnd else sheetLength
        return when (align) {
            "left", "top", "inside" -> base
            "center" -> base + (room - size) / 2
            "right", "bottom", "outside" -> base + room - size
            else -> base + (offset ?: 0.0)
        }
    }
}

/** Coloca una pieza en [box] como forma suelta, girada [degrees], con las reglas que usan los grupos y los adornos. */
internal fun placeShape(
    box: Box, base: Image, fromPage: Boolean, groupId: Int, index: Int,
    degrees: Int = 0, wrap: TextWrap = TextWrap.BEHIND,
): Image {
    // Word gira sobre el centro; con un cuarto de vuelta la maquetación cambia el ancho por el alto.
    val turned = degrees == 90 || degrees == 270
    val left = if (turned) box.left + (box.width - box.height) / 2 else box.left
    val top = if (turned) box.top + (box.height - box.width) / 2 else box.top
    fun twips(emu: Double) = (emu / Ooxml.EmuPerTwip).roundToInt()
    return base.copy(
        wrap = wrap,
        rotationDegrees = degrees,
        offsetX = twips(left).coerceIn(-20000, 20000),
        offsetY = twips(top).coerceIn(-20000, 20000),
        fromPageTop = fromPage,
        layer = index.coerceAtMost(Image.MaxLayer),
        group = groupId,
    )
}

/**
 * Las formas dibujadas con VML, el formato gráfico antiguo de Word, que los encabezados de muchas
 * plantillas siguen usando: marcos, pestañas y bandas. Se leen `v:shape`, `v:rect`, `v:oval`,
 * `v:roundrect` y los `v:group` que las agrupan.
 */
internal class VmlShapes(private val sheet: Sheet, private val unsupported: () -> Unit) {
    private val types = HashMap<String, XmlNode>()
    private val found = ArrayList<Image>()
    private var index = 0

    /** Las piezas de un `w:pict`, colocadas sobre la hoja; vacío si no hay ninguna que se sepa dibujar. */
    fun read(pict: XmlNode): List<Image> {
        for (type in pict.all("v:shapetype")) type["id"]?.let { types[it] = type }
        for (node in pict.children) if (node.name in Drawable) top(node)
        return found
    }

    private val Drawable = setOf("v:group", "v:shape", "v:rect", "v:oval", "v:roundrect")

    // --- Medidas ---

    private fun style(node: XmlNode): Map<String, String> =
        node["style"].orEmpty().split(';').mapNotNull {
            val key = it.substringBefore(':', "").trim()
            if (key.isEmpty()) null else key to it.substringAfter(':').trim()
        }.toMap()

    /** Una medida con unidad (`560.2pt`, `1in`…) en EMU; null si no trae unidad conocida. */
    private fun length(text: String?): Double? {
        if (text == null) return null
        for ((unit, emu) in Units) {
            if (text.endsWith(unit)) return text.removeSuffix(unit).trim().toDoubleOrNull()?.times(emu)
        }
        return null
    }

    private fun number(text: String?): Double? = text?.trim()?.takeWhile { it.isDigit() || it == '-' || it == '.' }?.toDoubleOrNull()

    // --- Recorrido ---

    /** Un elemento de primer nivel: su caja sale de las medidas con unidad y de cómo se ancla a la hoja. */
    private fun top(node: XmlNode) {
        val s = style(node)
        val width = length(s["width"]) ?: percentOf(s["mso-width-percent"], sheet.width) ?: return unsupported()
        val height = length(s["height"]) ?: percentOf(s["mso-height-percent"], sheet.height) ?: return unsupported()
        val offsetX = length(s["margin-left"]) ?: length(s["left"])
        val offsetY = length(s["margin-top"]) ?: length(s["top"])
        val left = Anchoring.start(
            s["mso-position-horizontal-relative"], s["mso-position-horizontal"], offsetX, width, sheet.width, sheet.left, sheet.right,
        )
        val topEdge = Anchoring.start(
            s["mso-position-vertical-relative"], s["mso-position-vertical"], offsetY, height, sheet.height, sheet.top, sheet.bottom,
        )
        element(node, Box(left, topEdge, width, height))
    }

    /** `mso-width-percent:941` es el 94,1 % del ancho de la hoja (las milésimas del porcentaje). */
    private fun percentOf(text: String?, whole: Double): Double? = number(text)?.let { whole * it / 1000.0 }

    private fun element(node: XmlNode, box: Box) {
        if (node.name == "v:group") group(node, box) else shape(node, box)
    }

    private fun group(node: XmlNode, box: Box) {
        val size = pair(node["coordsize"]) ?: (1000.0 to 1000.0)
        val origin = pair(node["coordorigin"]) ?: (0.0 to 0.0)
        if (size.first <= 0.0 || size.second <= 0.0) return unsupported()
        val x = Axis(box.left - origin.first * box.width / size.first, box.width / size.first)
        val y = Axis(box.top - origin.second * box.height / size.second, box.height / size.second)
        for (child in node.children) {
            if (child.name !in Drawable) continue
            val s = style(child)
            val left = number(s["left"]) ?: 0.0
            val topValue = number(s["top"]) ?: 0.0
            val width = number(s["width"]) ?: return unsupported()
            val height = number(s["height"]) ?: return unsupported()
            element(child, Box(x.at(left), y.at(topValue), x.length(width), y.length(height)))
        }
    }

    private fun shape(node: XmlNode, box: Box) {
        if (box.width <= 0.0 || box.height <= 0.0) return
        val s = style(node)
        val fillNode = node.child("v:fill")
        val filled = node["filled"] !in Off && fillNode?.get("on") !in Off
        val fill = if (filled) (color(fillNode?.get("color")) ?: color(node["fillcolor"]) ?: WHITE) else null
        val stroked = node["stroked"] !in Off && node.child("v:stroke")?.get("on") !in Off
        val stroke = if (stroked) (color(node["strokecolor"]) ?: BLACK) else null
        if (fill == null && stroke == null) return

        val flipH = s["flip"]?.contains('x') == true
        val flipV = s["flip"]?.contains('y') == true
        val type = node["type"]?.removePrefix("#")?.let(types::get)
        val path = node["path"] ?: type?.get("path")
        val size = pair(node["coordsize"]) ?: pair(type?.get("coordsize")) ?: (21600.0 to 21600.0)
        val kind: String
        val outline: String?
        when {
            path != null -> {
                outline = VmlPath.outline(path, size.first, size.second, flipH, flipV)
                if (outline == null) return unsupported()
                kind = ShapeOutline.Kind
            }
            node.name == "v:rect" -> {
                outline = ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f))))
                kind = ShapeOutline.Kind
            }
            node.name == "v:oval" -> { outline = null; kind = "OVAL" }
            node.name == "v:roundrect" -> { outline = null; kind = "ROUNDED" }
            else -> return unsupported()
        }
        val spec = ShapeSpec(
            kind = kind,
            stroke = stroke ?: fill ?: Ooxml.opaque(0),
            fill = fill,
            strokeWidth = if (stroke == null) 0 else {
                // `strokeweight` viene en puntos; sin él, Word usa 0,75.
                val points = number(node["strokeweight"]) ?: 0.75
                (points * Ooxml.EmuPerTwip * 20 / DecorationWriter.StrokeEmu).roundToInt().coerceIn(1, ShapeSpec.MaxStroke)
            },
            outline = outline,
        )
        val image = Image(
            mediaId = ShapeOutline.MediaId,
            width = (box.width / Ooxml.EmuPerTwip).roundToInt().coerceIn(1, MaxTwips),
            height = (box.height / Ooxml.EmuPerTwip).roundToInt().coerceIn(1, MaxTwips),
            shape = spec,
        )
        val degrees = number(s["rotation"])?.let { ((it.roundToInt() % 360) + 360) % 360 } ?: 0
        found.add(placeShape(box, image, fromPage = true, groupId = 0, index = index++, degrees = degrees))
    }

    private fun pair(text: String?): Pair<Double, Double>? {
        val parts = text?.split(',') ?: return null
        val a = parts.getOrNull(0)?.trim()?.toDoubleOrNull() ?: return null
        val b = parts.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return null
        return a to b
    }

    /** Un color de VML: `#e3ab47`, `#fff` o un nombre habitual; null si no se conoce. */
    private fun color(text: String?): Int? {
        val word = text?.trim()?.lowercase()?.substringBefore(' ') ?: return null
        if (word.startsWith("#")) {
            val digits = word.drop(1)
            val full = if (digits.length == 3) digits.map { "$it$it" }.joinToString("") else digits
            return if (full.length == 6) full.toIntOrNull(16)?.let(Ooxml::opaque) else null
        }
        return Names[word]
    }

    private companion object {
        const val MaxTwips = 40_000
        val BLACK = Ooxml.opaque(0x000000)
        val WHITE = Ooxml.opaque(0xFFFFFF)
        val Off = setOf("f", "false", "off", "0", "no")
        val Units = listOf("pt" to 12700.0, "in" to 914400.0, "cm" to 360000.0, "mm" to 36000.0, "px" to 9525.0, "pc" to 152400.0)
        val Names = mapOf(
            "black" to BLACK, "white" to WHITE, "red" to Ooxml.opaque(0xFF0000), "green" to Ooxml.opaque(0x008000),
            "blue" to Ooxml.opaque(0x0000FF), "yellow" to Ooxml.opaque(0xFFFF00), "gray" to Ooxml.opaque(0x808080),
            "silver" to Ooxml.opaque(0xC0C0C0), "orange" to Ooxml.opaque(0xFFA500), "purple" to Ooxml.opaque(0x800080),
        )
    }
}

/** El atributo `path` de VML (`m,l7315200,r,9601200x e`) pasado a trazos de 0 a 1. */
internal object VmlPath {
    private const val CurveSteps = 8

    private class Pt(val x: Double, val y: Double)

    /** Las órdenes de dos letras (arcos y calificadores) no se trazan; con ellas la forma no se importa. */
    private val TwoLetter = setOf("qx", "qy", "qb", "nf", "ns", "ar", "at", "wa", "wr", "ae", "al")

    fun outline(path: String, width: Double, height: Double, flipH: Boolean, flipV: Boolean): String? {
        if (width <= 0.0 || height <= 0.0) return null
        val strokes = trace(path) ?: return null
        val shapes = strokes.filter { it.size >= 3 }.map { stroke ->
            stroke.map {
                val x = (it.x / width).toFloat()
                val y = (it.y / height).toFloat()
                ShapePoint(if (flipH) 1f - x else x, if (flipV) 1f - y else y)
            }
        }
        return ShapeOutline.encode(shapes)
    }

    /** Recorre las órdenes; null si usa alguna que no se sabe trazar (fórmulas `@1`, arcos…). */
    private fun trace(path: String): List<List<Pt>>? {
        val strokes = ArrayList<List<Pt>>()
        var points = ArrayList<Pt>()
        fun finish() {
            if (points.size >= 3) strokes.add(points)
            points = ArrayList()
        }
        var x = 0.0
        var y = 0.0
        var i = 0
        while (i < path.length) {
            val c = path[i]
            if (!c.isLetter()) { i++; continue }
            if (i + 1 < path.length && path[i + 1].isLetter() && path.substring(i, i + 2) in TwoLetter) return null
            // Los argumentos llegan hasta la siguiente letra; un hueco entre comas vale 0.
            var end = i + 1
            while (end < path.length && !path[end].isLetter()) end++
            val raw = path.substring(i + 1, end)
            if ('@' in raw) return null
            val args = if (raw.isEmpty()) emptyList() else raw.split(',').map { it.trim().ifEmpty { "0" }.toDoubleOrNull() ?: return null }
            when (c) {
                'm', 't' -> {
                    finish()
                    // Los pares que siguen al primero de un «moveTo» son líneas.
                    args.chunked(2).forEach { p ->
                        val dx = p[0]
                        val dy = p.getOrElse(1) { 0.0 }
                        if (c == 'm') { x = dx; y = dy } else { x += dx; y += dy }
                        points.add(Pt(x, y))
                    }
                    if (args.isEmpty()) points.add(Pt(x, y))
                }
                'l', 'r' -> args.chunked(2).forEach { p ->
                    val dx = p[0]
                    val dy = p.getOrElse(1) { 0.0 }
                    if (c == 'l') { x = dx; y = dy } else { x += dx; y += dy }
                    points.add(Pt(x, y))
                }
                'c', 'v' -> args.chunked(6).forEach { p ->
                    if (p.size < 6) return null
                    val base = if (c == 'v') Pt(x, y) else Pt(0.0, 0.0)
                    val control = listOf(Pt(x, y), Pt(base.x + p[0], base.y + p[1]), Pt(base.x + p[2], base.y + p[3]), Pt(base.x + p[4], base.y + p[5]))
                    for (step in 1..CurveSteps) points.add(castelJau(control, step.toDouble() / CurveSteps))
                    x = control.last().x
                    y = control.last().y
                }
                'x' -> finish()
                'e' -> { finish(); return strokes }
                else -> return null
            }
            i = end
        }
        finish()
        return strokes
    }

    private fun castelJau(control: List<Pt>, t: Double): Pt {
        var level = control
        while (level.size > 1) level = level.zipWithNext { a, b -> Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) }
        return level.single()
    }
}
