package com.amaranto.core.docx

import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Una coordenada de un grupo a la hoja: `valor_en_hoja = origen + factor × valor_del_grupo`. */
internal class Axis(val origin: Double, val factor: Double) {
    fun at(value: Double) = origin + factor * value
    fun length(value: Double) = factor * value

    /** El eje de los hijos de un grupo colocado en [off] con tamaño [ext] y cuyos hijos miden desde [chOff] con tamaño [chExt]. */
    fun inside(off: Double, chOff: Double, ext: Double, chExt: Double): Axis {
        val scale = if (chExt > 0.0 && ext > 0.0) ext / chExt else 1.0
        return Axis(at(off - chOff * scale), factor * scale)
    }
}

/** Posición y tamaño, en EMU y ya en coordenadas de la hoja, de una pieza de un dibujo. */
internal class Box(val left: Double, val top: Double, val width: Double, val height: Double) {
    companion object {
        /**
         * La caja de un `a:xfrm`. Una forma suelta no trae `a:off` (va en 0); si no trae `a:ext`,
         * se usa [fallbackWidth] × [fallbackHeight], que son las medidas del ancla.
         */
        fun of(transform: XmlNode?, x: Axis, y: Axis, fallbackWidth: Double? = null, fallbackHeight: Double? = null): Box? {
            val ext = transform?.child("a:ext")
            val width = x.length(ext?.get("cx")?.toDoubleOrNull() ?: fallbackWidth ?: return null)
            val height = y.length(ext?.get("cy")?.toDoubleOrNull() ?: fallbackHeight ?: return null)
            if (width <= 0.0 || height <= 0.0) return null
            val off = transform?.child("a:off")
            return Box(x.at(off?.get("x")?.toDoubleOrNull() ?: 0.0), y.at(off?.get("y")?.toDoubleOrNull() ?: 0.0), width, height)
        }
    }
}

/** Convierte las siluetas de DrawingML (`a:custGeom`) en trazos normalizados de 0 a 1. */
internal object OutlineTracer {
    /** Tramos en que se parte una curva. */
    private const val CurveSteps = 8

    /** Grados que abarca cada tramo de un arco. */
    private const val ArcStepDegrees = 10.0

    /** Un punto en las unidades propias del trazo, sin normalizar. */
    private class Pt(val x: Double, val y: Double)

    /** Grados de giro de un `a:xfrm` (los giros se dan en sesentamilésimas de grado), de 0 a 359. */
    fun rotationOf(transform: XmlNode?): Int {
        val raw = transform?.get("rot")?.toLongOrNull() ?: return 0
        val degrees = (raw.toDouble() / Ooxml.AngleUnit).roundToInt()
        return ((degrees % 360) + 360) % 360
    }

    /**
     * Los trazos de [geometry] dentro de una caja de [boxWidth] × [boxHeight], espejados si se pide.
     * Devuelve null si no queda ninguno dibujable; [unsupported] se llama por cada tramo que no se sabe trazar.
     */
    fun outline(geometry: XmlNode, boxWidth: Double, boxHeight: Double, flipH: Boolean, flipV: Boolean, unsupported: () -> Unit): String? {
        val result = ArrayList<List<ShapePoint>>()
        for (path in geometry.child("a:pathLst")?.all("a:path").orEmpty()) {
            val width = path["w"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: boxWidth
            val height = path["h"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: boxHeight
            for (stroke in trace(path, unsupported)) {
                if (stroke.size < 3) continue
                result.add(
                    stroke.map {
                        val nx = (it.x / width).toFloat()
                        val ny = (it.y / height).toFloat()
                        ShapePoint(if (flipH) 1f - nx else nx, if (flipV) 1f - ny else ny)
                    },
                )
            }
        }
        return ShapeOutline.encode(result).also { if (it == null) unsupported() }
    }

    /** Recorre las órdenes de un `a:path` y devuelve un trazo por cada `moveTo` o `close`. */
    private fun trace(path: XmlNode, unsupported: () -> Unit): List<List<Pt>> {
        val strokes = ArrayList<List<Pt>>()
        var points = ArrayList<Pt>()
        fun finish() {
            if (points.size >= 3) strokes.add(points)
            points = ArrayList()
        }
        fun pointOf(node: XmlNode?): Pt? {
            val x = node?.get("x")?.toDoubleOrNull() ?: return null
            val y = node["y"]?.toDoubleOrNull() ?: return null
            return Pt(x, y)
        }
        for (order in path.children) {
            when (order.name) {
                "a:moveTo" -> {
                    finish()
                    pointOf(order.child("a:pt"))?.let(points::add)
                }
                "a:lnTo" -> pointOf(order.child("a:pt"))?.let(points::add)
                "a:quadBezTo", "a:cubicBezTo" -> {
                    val control = order.all("a:pt").mapNotNull(::pointOf)
                    val wanted = if (order.name == "a:quadBezTo") 2 else 3
                    val start = points.lastOrNull()
                    if (control.size == wanted && start != null) {
                        val all = listOf(start) + control
                        for (step in 1..CurveSteps) points.add(castelJau(all, step.toDouble() / CurveSteps))
                    }
                }
                "a:arcTo" -> {
                    val start = points.lastOrNull()
                    if (start == null || !arc(order, start, points)) unsupported()
                }
                "a:close" -> finish()
            }
        }
        finish()
        return strokes
    }

    /** El punto de una curva de Bézier de cualquier grado en el instante [t] (de 0 a 1). */
    private fun castelJau(control: List<Pt>, t: Double): Pt {
        var level = control
        while (level.size > 1) {
            level = level.zipWithNext { a, b -> Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) }
        }
        return level.single()
    }

    /**
     * Añade a [out] los puntos de un `a:arcTo`: un arco de elipse que parte del punto actual,
     * con radios `wR`×`hR`, ángulo de salida `stAng` y recorrido `swAng` (el ángulo es visual, no paramétrico).
     */
    private fun arc(order: XmlNode, start: Pt, out: MutableList<Pt>): Boolean {
        val radiusX = order["wR"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return false
        val radiusY = order["hR"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return false
        val from = (order["stAng"]?.toDoubleOrNull() ?: 0.0) / Ooxml.AngleUnit
        val sweep = (order["swAng"]?.toDoubleOrNull() ?: return false) / Ooxml.AngleUnit
        fun parametric(visualDegrees: Double): Double {
            val a = visualDegrees * PI / 180.0
            return atan2(radiusX * sin(a), radiusY * cos(a))
        }
        val t0 = parametric(from)
        val centerX = start.x - radiusX * cos(t0)
        val centerY = start.y - radiusY * sin(t0)
        val steps = (kotlin.math.abs(sweep) / ArcStepDegrees).roundToInt().coerceAtLeast(1)
        for (step in 1..steps) {
            // Los ángulos paramétricos se desenrollan para que el arco no salte de vuelta al cruzar ±180°.
            var t = parametric(from + sweep * step / steps)
            val turned = (from + sweep * step / steps) - from
            val base = t0 + Math.toRadians(turned)
            while (t - base > PI) t -= 2 * PI
            while (base - t > PI) t += 2 * PI
            out.add(Pt(centerX + radiusX * cos(t), centerY + radiusY * sin(t)))
        }
        return true
    }
}

/** Un grupo de formas girado: su centro en la hoja (EMU) y los grados que gira. */
internal class GroupTurn(val centerX: Double, val centerY: Double, val degrees: Int) {
    companion object {
        /**
         * Lo que le pasa a una pieza cuando sus grupos giran: su centro da la vuelta alrededor del de cada grupo
         * (de dentro hacia fuera) y sus grados se suman. Devuelve la caja corrida y los grados totales.
         */
        fun apply(box: Box, degrees: Int, turns: List<GroupTurn>): Pair<Box, Int> {
            if (turns.isEmpty()) return box to degrees
            var cx = box.left + box.width / 2
            var cy = box.top + box.height / 2
            var total = degrees
            for (turn in turns.asReversed()) {
                val angle = Math.toRadians(turn.degrees.toDouble())
                val dx = cx - turn.centerX
                val dy = cy - turn.centerY
                cx = turn.centerX + dx * Math.cos(angle) - dy * Math.sin(angle)
                cy = turn.centerY + dx * Math.sin(angle) + dy * Math.cos(angle)
                total += turn.degrees
            }
            return Box(cx - box.width / 2, cy - box.height / 2, box.width, box.height) to ((total % 360) + 360) % 360
        }
    }
}
