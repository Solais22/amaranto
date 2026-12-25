package com.amaranto.core.docx

import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePoint
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Las líneas y conectores de Word (rectos y en codo), con sus puntas de flecha. Se trazan como una
 * silueta rellena del grosor de la línea, así la punta se ve del mismo tamaño que en Word.
 */
internal object Connectors {
    val Presets = setOf("line", "straightConnector1", "bentConnector2", "bentConnector3")

    /** Grosor de una línea sin `w`: tres cuartos de punto, en EMU. */
    private const val DefaultWidth = 9525.0

    private class Pt(val x: Double, val y: Double)

    fun hasHeads(line: XmlNode?): Boolean = head(line, "a:headEnd") > 0.0 || head(line, "a:tailEnd") > 0.0

    /** Cuántas veces el grosor mide la punta de [end]; 0 si no lleva. */
    private fun head(line: XmlNode?, end: String): Double {
        val node = line?.child(end) ?: return 0.0
        val type = node["type"] ?: return 0.0
        if (type == "none") return 0.0
        return when (node["len"]) {
            "sm" -> 2.0
            "lg" -> 5.0
            else -> 3.0
        }
    }

    /**
     * La caja que ocupa el conector descrito en [properties] y su silueta dentro de ella, con los
     * volteos, el giro propio y el de sus grupos ya aplicados. Null si no tiene largo.
     */
    fun trace(
        properties: XmlNode, x: Axis, y: Axis, fallbackWidth: Double?, fallbackHeight: Double?, turns: List<GroupTurn>,
    ): Pair<Box, String>? {
        val transform = properties.child("a:xfrm")
        val extent = transform?.child("a:ext")
        val width = x.length(extent?.get("cx")?.toDoubleOrNull() ?: fallbackWidth ?: return null)
        val height = y.length(extent?.get("cy")?.toDoubleOrNull() ?: fallbackHeight ?: return null)
        if (hypot(width, height) <= 0.0) return null
        val off = transform?.child("a:off")
        val left = x.at(off?.get("x")?.toDoubleOrNull() ?: 0.0)
        val top = y.at(off?.get("y")?.toDoubleOrNull() ?: 0.0)
        val flipH = transform?.get("flipH") in listOf("1", "true")
        val flipV = transform?.get("flipV") in listOf("1", "true")
        val geometry = properties.child("a:prstGeom")
        val middle = geometry?.child("a:avLst")?.all("a:gd")?.firstOrNull { it["name"] == "adj1" }
            ?.get("fmla")?.removePrefix("val")?.trim()?.toDoubleOrNull()?.div(100_000.0) ?: 0.5
        val path = when (geometry?.get("prst")) {
            "bentConnector2" -> listOf(Pt(0.0, 0.0), Pt(1.0, 0.0), Pt(1.0, 1.0))
            "bentConnector3" -> listOf(Pt(0.0, 0.0), Pt(middle, 0.0), Pt(middle, 1.0), Pt(1.0, 1.0))
            else -> listOf(Pt(0.0, 0.0), Pt(1.0, 1.0))
        }
        // Volteos, giro sobre el centro y, después, el de cada grupo de dentro hacia fuera.
        val cx = left + width / 2
        val cy = top + height / 2
        val own = OutlineTracer.rotationOf(transform)
        val points = path.map { p ->
            var point = Pt(left + width * (if (flipH) 1 - p.x else p.x), top + height * (if (flipV) 1 - p.y else p.y))
            point = turned(point, cx, cy, own)
            for (turn in turns.asReversed()) point = turned(point, turn.centerX, turn.centerY, turn.degrees)
            point
        }.fold(ArrayList<Pt>()) { kept, p ->
            if (kept.isEmpty() || hypot(p.x - kept.last().x, p.y - kept.last().y) > 1.0) kept.add(p)
            kept
        }
        if (points.size < 2) return null
        val line = properties.child("a:ln")
        val thickness = (line?.get("w")?.toDoubleOrNull() ?: DefaultWidth).coerceAtLeast(DefaultWidth / 2)
        val polygons = ArrayList<List<Pt>>()
        val shaft = ArrayList(points)
        // `headEnd` es la punta del principio y `tailEnd` la del final.
        for ((end, atStart) in listOf("a:headEnd" to true, "a:tailEnd" to false)) {
            val size = head(line, end) * thickness
            if (size <= 0.0) continue
            val tip = if (atStart) shaft.first() else shaft.last()
            val from = if (atStart) shaft[1] else shaft[shaft.size - 2]
            val length = hypot(tip.x - from.x, tip.y - from.y)
            if (length <= 0.0) continue
            val ux = (tip.x - from.x) / length
            val uy = (tip.y - from.y) / length
            val reach = minOf(size, length)
            val base = Pt(tip.x - ux * reach, tip.y - uy * reach)
            polygons.add(listOf(tip, Pt(base.x - uy * size / 2, base.y + ux * size / 2), Pt(base.x + uy * size / 2, base.y - ux * size / 2)))
            if (atStart) shaft[0] = base else shaft[shaft.lastIndex] = base
        }
        for ((a, b) in shaft.zipWithNext()) {
            val length = hypot(b.x - a.x, b.y - a.y)
            if (length <= 0.0) continue
            val nx = -(b.y - a.y) / length * thickness / 2
            val ny = (b.x - a.x) / length * thickness / 2
            polygons.add(listOf(Pt(a.x + nx, a.y + ny), Pt(b.x + nx, b.y + ny), Pt(b.x - nx, b.y - ny), Pt(a.x - nx, a.y - ny)))
        }
        val all = polygons.flatten()
        if (all.isEmpty()) return null
        val minX = all.minOf { it.x }
        val minY = all.minOf { it.y }
        val spanX = (all.maxOf { it.x } - minX).coerceAtLeast(1.0)
        val spanY = (all.maxOf { it.y } - minY).coerceAtLeast(1.0)
        val outline = ShapeOutline.encode(
            polygons.map { polygon -> polygon.map { ShapePoint(((it.x - minX) / spanX).toFloat(), ((it.y - minY) / spanY).toFloat()) } },
        ) ?: return null
        return Box(minX, minY, spanX, spanY) to outline
    }

    private fun turned(point: Pt, cx: Double, cy: Double, degrees: Int): Pt {
        if (degrees == 0) return point
        val angle = Math.toRadians(degrees.toDouble())
        val dx = point.x - cx
        val dy = point.y - cy
        return Pt(cx + dx * cos(angle) - dy * sin(angle), cy + dx * sin(angle) + dy * cos(angle))
    }
}
