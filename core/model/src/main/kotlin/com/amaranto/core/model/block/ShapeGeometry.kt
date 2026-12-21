package com.amaranto.core.model.block

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Un punto de una forma, en las mismas unidades que el ancho y el alto con que se pidió. */
data class ShapePoint(val x: Float, val y: Float)

/**
 * Un trazo de una forma. Un trazo cerrado y [filled] forma el cuerpo (varios a la vez se rellenan
 * con la regla par-impar, así un marco queda hueco); los demás solo se dibujan como línea: los
 * detalles de dentro, las líneas y los corchetes.
 */
class ShapePath(val points: List<ShapePoint>, val closed: Boolean, val filled: Boolean = closed) {
    val isBody: Boolean get() = closed && filled
}

/**
 * La silueta de cada forma, calculada a partir de su ancho y alto. Es geometría pura (sin
 * dibujar nada): la pantalla, el PDF, la galería y las medidas en centímetros usan los mismos
 * puntos, así lo que se mide es lo que se ve. Las curvas se aproximan con muchos tramos cortos.
 */
object ShapeGeometry {
    private const val CurveSteps = 96
    private const val Degrees = PI.toFloat() / 180f

    /**
     * Los trazos de [kind] dentro de un cuadro de [width] × [height]. [head] es el largo de la punta
     * de las flechas de línea (0 para no dibujarla). [adjust] es el valor del punto amarillo (ver
     * [ShapeAdjust]); con null, la forma sale como siempre.
     */
    fun outline(kind: ShapeKind, width: Float, height: Float, head: Float = 0f, adjust: Float? = null): List<ShapePath> {
        require(width > 0f && height > 0f) { "La forma necesita un tamaño" }
        val unit = Builder(width, height, adjust?.let { ShapeAdjust.clamp(kind, it) }).apply { build(kind) }
        val result = ArrayList<ShapePath>(unit.paths.size + 1)
        for (path in unit.paths) {
            val scaled = path.points.map { ShapePoint(it.x * width, it.y * height) }
            result.add(ShapePath(scaled, path.closed, path.filled))
            if (head > 0f && !path.closed) {
                if (path.arrowEnd) result.add(arrowHead(scaled, head, atEnd = true))
                if (path.arrowStart) result.add(arrowHead(scaled, head, atEnd = false))
            }
        }
        return result
    }

    /** Dos rayas de [head] de largo a 45° del trazo, en la punta del extremo pedido. */
    private fun arrowHead(points: List<ShapePoint>, head: Float, atEnd: Boolean): ShapePath {
        val tip = if (atEnd) points.last() else points.first()
        val near = if (atEnd) points[maxOf(0, points.size - 1 - NearSteps)] else points[min(points.size - 1, NearSteps)]
        var dx = tip.x - near.x
        var dy = tip.y - near.y
        val length = sqrt(dx * dx + dy * dy).takeIf { it > 0f } ?: 1f
        dx /= length
        dy /= length
        val backX = tip.x - dx * head
        val backY = tip.y - dy * head
        return ShapePath(
            listOf(
                ShapePoint(backX - dy * head, backY + dx * head),
                tip,
                ShapePoint(backX + dy * head, backY - dx * head),
            ),
            closed = false,
        )
    }

    private const val NearSteps = 3

    /** Trazo en coordenadas de 0 a 1, antes de escalarlo al cuadro. */
    private class Raw(val points: List<ShapePoint>, val closed: Boolean, val filled: Boolean, val arrowStart: Boolean, val arrowEnd: Boolean)

    private class Builder(val w: Float, val h: Float, val adjust: Float?) {
        val paths = ArrayList<Raw>()

        /** Lo que mide por [fraction] el lado corto, como fracción del ancho y del alto. */
        private val m = min(w, h)
        private fun ax(fraction: Float) = fraction * m / w
        private fun ay(fraction: Float) = fraction * m / h

        private fun pts(c: FloatArray) = List(c.size / 2) { ShapePoint(c[2 * it], c[2 * it + 1]) }
        fun body(vararg c: Float) { paths.add(Raw(pts(c), true, true, false, false)) }
        fun body(points: List<ShapePoint>) { paths.add(Raw(points, true, true, false, false)) }
        fun detail(vararg c: Float) { paths.add(Raw(pts(c), false, false, false, false)) }
        fun detail(points: List<ShapePoint>, closed: Boolean = false) { paths.add(Raw(points, closed, false, false, false)) }
        fun stroke(points: List<ShapePoint>, arrowStart: Boolean = false, arrowEnd: Boolean = false) {
            paths.add(Raw(points, false, false, arrowStart, arrowEnd))
        }

        /** Puntos de una elipse (o de un arco) entre los ángulos [from] y [to], en grados; 0° es la derecha y crece hacia abajo. */
        fun arc(cx: Float, cy: Float, rx: Float, ry: Float, from: Float, to: Float, steps: Int = CurveSteps): List<ShapePoint> =
            List(steps + 1) {
                val angle = (from + (to - from) * it / steps) * Degrees
                ShapePoint(cx + rx * cos(angle), cy + ry * sin(angle))
            }

        fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): List<ShapePoint> = arc(cx, cy, rx, ry, 0f, 360f).dropLast(1)

        /** Un polígono regular de [sides] lados, o una estrella si [inner] es menor que 1. */
        fun star(points: Int, startDegrees: Float, inner: Float): List<ShapePoint> = List(points * 2) {
            val angle = (startDegrees + 180f * it / points) * Degrees
            val reach = if (it % 2 == 1) inner else 1f
            ShapePoint(0.5f + 0.5f * reach * cos(angle), 0.5f + 0.5f * reach * sin(angle))
        }

        fun regular(sides: Int, startDegrees: Float): List<ShapePoint> = List(sides) {
            val angle = (startDegrees + 360f * it / sides) * Degrees
            ShapePoint(0.5f + 0.5f * cos(angle), 0.5f + 0.5f * sin(angle))
        }

        /** Curva de Bézier cúbica muestreada. */
        fun bezier(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, steps: Int = 40): List<ShapePoint> =
            List(steps + 1) {
                val t = it.toFloat() / steps
                val u = 1f - t
                ShapePoint(
                    u * u * u * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3,
                    u * u * u * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3,
                )
            }

        /** Curva de Bézier cuadrática muestreada. */
        fun quad(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, steps: Int = 16): List<ShapePoint> =
            List(steps + 1) {
                val t = it.toFloat() / steps
                val u = 1f - t
                ShapePoint(u * u * x0 + 2 * u * t * x1 + t * t * x2, u * u * y0 + 2 * u * t * y1 + t * t * y2)
            }

        /**
         * Las cuatro esquinas de un rectángulo de (x0,y0) a (x1,y1): las marcadas se cortan en
         * diagonal ([round] falso) o se redondean. Devuelve los puntos de cada esquina en orden:
         * arriba a la izquierda, arriba a la derecha, abajo a la derecha, abajo a la izquierda.
         */
        fun corners(
            x0: Float, y0: Float, x1: Float, y1: Float,
            cut: Float, marked: BooleanArray, round: Boolean,
        ): List<List<ShapePoint>> {
            val size = min(cut, 0.5f * min((x1 - x0) * w, (y1 - y0) * h))
            val dx = size / w
            val dy = size / h
            fun corner(index: Int, plain: ShapePoint, cx: Float, cy: Float, from: Float): List<ShapePoint> {
                if (!marked[index]) return listOf(plain)
                return if (round) arc(cx, cy, dx, dy, from, from + 90f, 12) else {
                    val first = arc(cx, cy, dx, dy, from, from, 1)[0]
                    val last = arc(cx, cy, dx, dy, from + 90f, from + 90f, 1)[0]
                    listOf(first, last)
                }
            }
            return listOf(
                corner(0, ShapePoint(x0, y0), x0 + dx, y0 + dy, 180f),
                corner(1, ShapePoint(x1, y0), x1 - dx, y0 + dy, 270f),
                corner(2, ShapePoint(x1, y1), x1 - dx, y1 - dy, 0f),
                corner(3, ShapePoint(x0, y1), x0 + dx, y1 - dy, 90f),
            )
        }

        fun cornered(cut: Float, round: Boolean, vararg marked: Int) {
            val flags = BooleanArray(4) { it in marked }
            body(corners(0f, 0f, 1f, 1f, cut * m, flags, round).flatten())
        }

        /** Los puntos de una curva de contorno ondulado de lado a lado. */
        fun waves(periods: Float, amplitude: Float, base: Float): List<ShapePoint> = List(CurveSteps + 1) {
            val x = it.toFloat() / CurveSteps
            ShapePoint(x, base + amplitude * sin(2f * PI.toFloat() * periods * x))
        }

        fun build(kind: ShapeKind) {
            when (kind) {
                ShapeKind.LINE -> stroke(pts(floatArrayOf(0f, 0.5f, 1f, 0.5f)))
                ShapeKind.ARROW -> stroke(pts(floatArrayOf(0f, 0.5f, 1f, 0.5f)), arrowEnd = true)
                ShapeKind.DOUBLE_ARROW -> stroke(pts(floatArrayOf(0f, 0.5f, 1f, 0.5f)), arrowStart = true, arrowEnd = true)
                ShapeKind.ELBOW -> stroke(pts(floatArrayOf(0f, 0f, 0.5f, 0f, 0.5f, 1f, 1f, 1f)))
                ShapeKind.ELBOW_ARROW -> stroke(pts(floatArrayOf(0f, 0f, 0.5f, 0f, 0.5f, 1f, 1f, 1f)), arrowEnd = true)
                ShapeKind.CURVE -> stroke(bezier(0f, 0f, 0.55f, 0f, 0.45f, 1f, 1f, 1f))
                ShapeKind.CURVE_ARROW -> stroke(bezier(0f, 0f, 0.55f, 0f, 0.45f, 1f, 1f, 1f), arrowEnd = true)

                ShapeKind.RECTANGLE, ShapeKind.SQUARE, ShapeKind.FLOW_PROCESS -> body(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                ShapeKind.ROUNDED, ShapeKind.FLOW_ALT_PROCESS -> cornered(adjust ?: 0.2f, true, 0, 1, 2, 3)
                ShapeKind.FLOW_TERMINATOR -> cornered(0.5f, true, 0, 1, 2, 3)
                ShapeKind.SNIP_ONE -> cornered(adjust ?: 0.25f, false, 1)
                ShapeKind.SNIP_TOP -> cornered(adjust ?: 0.25f, false, 0, 1)
                ShapeKind.SNIP_DIAGONAL -> cornered(adjust ?: 0.25f, false, 0, 2)
                ShapeKind.ROUND_ONE -> cornered(adjust ?: 0.3f, true, 1)
                ShapeKind.ROUND_TOP -> cornered(adjust ?: 0.3f, true, 0, 1)
                ShapeKind.ROUND_DIAGONAL -> cornered(adjust ?: 0.3f, true, 0, 2)

                ShapeKind.OVAL, ShapeKind.CIRCLE, ShapeKind.FLOW_CONNECTOR -> body(ellipse(0.5f, 0.5f, 0.5f, 0.5f))
                ShapeKind.TRIANGLE -> body(0.5f, 0f, 1f, 1f, 0f, 1f)
                ShapeKind.RIGHT_TRIANGLE -> body(0f, 0f, 1f, 1f, 0f, 1f)
                ShapeKind.PARALLELOGRAM, ShapeKind.FLOW_DATA -> body(0.25f, 0f, 1f, 0f, 0.75f, 1f, 0f, 1f)
                ShapeKind.TRAPEZOID -> body(0.2f, 0f, 0.8f, 0f, 1f, 1f, 0f, 1f)
                ShapeKind.DIAMOND, ShapeKind.FLOW_DECISION -> body(0.5f, 0f, 1f, 0.5f, 0.5f, 1f, 0f, 0.5f)
                ShapeKind.PENTAGON -> body(regular(5, -90f))
                ShapeKind.HEXAGON -> body(regular(6, 0f))
                ShapeKind.HEPTAGON -> body(regular(7, -90f))
                ShapeKind.OCTAGON -> body(regular(8, -67.5f))
                ShapeKind.DECAGON -> body(regular(10, -72f))
                ShapeKind.DODECAGON -> body(regular(12, -75f))
                ShapeKind.PIE -> body(listOf(ShapePoint(0.5f, 0.5f)) + arc(0.5f, 0.5f, 0.5f, 0.5f, 0f, 270f))
                ShapeKind.CHORD -> body(arc(0.5f, 0.5f, 0.5f, 0.5f, 60f, 300f))
                ShapeKind.TEAR -> body(arc(0.5f, 0.5f, 0.5f, 0.5f, 270f, 0f) + ShapePoint(1f, 0f))
                ShapeKind.FRAME -> {
                    body(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                    val ix = ax(adjust ?: 0.15f)
                    val iy = ay(adjust ?: 0.15f)
                    body(ix, iy, 1f - ix, iy, 1f - ix, 1f - iy, ix, 1f - iy)
                }
                ShapeKind.HALF_FRAME -> body(0f, 0f, 1f, 0f, 0.55f, 0.3f, 0.3f, 0.3f, 0.3f, 0.6f, 0f, 1f)
                ShapeKind.L_SHAPE -> body(0f, 0f, 0.4f, 0f, 0.4f, 0.6f, 1f, 0.6f, 1f, 1f, 0f, 1f)
                ShapeKind.DIAGONAL_STRIPE -> body(0f, 1f, 0.65f, 0f, 1f, 0f, 0.35f, 1f)
                ShapeKind.CROSS -> body(
                    1f / 3, 0f, 2f / 3, 0f, 2f / 3, 1f / 3, 1f, 1f / 3, 1f, 2f / 3, 2f / 3, 2f / 3,
                    2f / 3, 1f, 1f / 3, 1f, 1f / 3, 2f / 3, 0f, 2f / 3, 0f, 1f / 3, 1f / 3, 1f / 3,
                )
                ShapeKind.CAN, ShapeKind.FLOW_DATABASE -> {
                    val e = min(0.3f, ay(0.15f))
                    body(arc(0.5f, e, 0.5f, e, 180f, 360f, 48) + arc(0.5f, 1f - e, 0.5f, e, 0f, 180f, 48))
                    detail(arc(0.5f, e, 0.5f, e, 0f, 180f, 48))
                }
                ShapeKind.CUBE -> {
                    val dx = ax(adjust ?: 0.25f)
                    val dy = ay(adjust ?: 0.25f)
                    body(0f, dy, dx, 0f, 1f, 0f, 1f, 1f - dy, 1f - dx, 1f, 0f, 1f)
                    detail(0f, dy, 1f - dx, dy, 1f, 0f)
                    detail(1f - dx, dy, 1f - dx, 1f)
                }
                ShapeKind.BEVEL -> {
                    val ix = ax(adjust ?: 0.15f)
                    val iy = ay(adjust ?: 0.15f)
                    body(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                    detail(listOf(ShapePoint(ix, iy), ShapePoint(1f - ix, iy), ShapePoint(1f - ix, 1f - iy), ShapePoint(ix, 1f - iy)), closed = true)
                    detail(0f, 0f, ix, iy)
                    detail(1f, 0f, 1f - ix, iy)
                    detail(1f, 1f, 1f - ix, 1f - iy)
                    detail(0f, 1f, ix, 1f - iy)
                }
                ShapeKind.DONUT -> {
                    body(ellipse(0.5f, 0.5f, 0.5f, 0.5f))
                    body(ellipse(0.5f, 0.5f, 0.5f - ax(adjust ?: 0.25f), 0.5f - ay(adjust ?: 0.25f)))
                }
                ShapeKind.NO_SYMBOL -> {
                    val rx = 0.5f - ax(0.12f)
                    val ry = 0.5f - ay(0.12f)
                    body(ellipse(0.5f, 0.5f, 0.5f, 0.5f))
                    body(ellipse(0.5f, 0.5f, rx, ry))
                    fun onInner(degrees: Float) = arc(0.5f, 0.5f, rx, ry, degrees, degrees, 1)[0]
                    body(listOf(onInner(33f), onInner(57f), onInner(237f), onInner(213f)))
                }
                ShapeKind.BLOCK_ARC -> body(arc(0.5f, 1f, 0.5f, 1f, 180f, 360f, 48) + arc(0.5f, 1f, 0.5f - ax(adjust ?: 0.25f), 1f - ay(adjust ?: 0.25f), 360f, 180f, 48))
                ShapeKind.FOLDED_CORNER -> {
                    val dx = ax(adjust ?: 0.25f)
                    val dy = ay(adjust ?: 0.25f)
                    body(0f, 0f, 1f, 0f, 1f, 1f - dy, 1f - dx, 1f, 0f, 1f)
                    detail(1f - dx, 1f, 1f - dx, 1f - dy, 1f, 1f - dy)
                }
                ShapeKind.SMILEY -> {
                    body(ellipse(0.5f, 0.5f, 0.5f, 0.5f))
                    body(ellipse(0.35f, 0.38f, 0.06f, 0.06f))
                    body(ellipse(0.65f, 0.38f, 0.06f, 0.06f))
                    detail(arc(0.5f, 0.5f, 0.3f, 0.3f, 25f, 155f, 32))
                }
                ShapeKind.HEART -> body(heart())
                ShapeKind.LIGHTNING -> body(0.45f, 0f, 0.15f, 0.55f, 0.42f, 0.55f, 0.25f, 1f, 0.85f, 0.4f, 0.55f, 0.4f, 0.75f, 0f)
                ShapeKind.SUN -> {
                    body(ellipse(0.5f, 0.5f, 0.22f, 0.22f))
                    for (ray in 0 until 8) {
                        val center = ray * 45f
                        fun at(radius: Float, degrees: Float) = arc(0.5f, 0.5f, radius, radius, degrees, degrees, 1)[0]
                        body(listOf(at(0.3f, center - 9f), at(0.5f, center), at(0.3f, center + 9f)))
                    }
                }
                ShapeKind.MOON -> body(arc(1f, 0.5f, 1f, 0.5f, 270f, 90f, 48) + arc(1f, 0.5f, 0.55f, 0.5f, 90f, 270f, 48))
                ShapeKind.CLOUD -> body(cloud(0.5f, 0.5f, 0.5f, 0.5f))
                ShapeKind.BRACKET_LEFT -> stroke(pts(floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 1f, 1f)))
                ShapeKind.BRACKET_RIGHT -> stroke(pts(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)))
                ShapeKind.BRACE_LEFT -> stroke(brace(mirrored = false))
                ShapeKind.BRACE_RIGHT -> stroke(brace(mirrored = true))

                ShapeKind.BLOCK_RIGHT -> body(0f, 0.3f, 0.6f, 0.3f, 0.6f, 0f, 1f, 0.5f, 0.6f, 1f, 0.6f, 0.7f, 0f, 0.7f)
                ShapeKind.BLOCK_LEFT -> body(1f, 0.3f, 0.4f, 0.3f, 0.4f, 0f, 0f, 0.5f, 0.4f, 1f, 0.4f, 0.7f, 1f, 0.7f)
                ShapeKind.BLOCK_UP -> body(0.3f, 1f, 0.3f, 0.4f, 0f, 0.4f, 0.5f, 0f, 1f, 0.4f, 0.7f, 0.4f, 0.7f, 1f)
                ShapeKind.BLOCK_DOWN -> body(0.3f, 0f, 0.3f, 0.6f, 0f, 0.6f, 0.5f, 1f, 1f, 0.6f, 0.7f, 0.6f, 0.7f, 0f)
                ShapeKind.BLOCK_LEFT_RIGHT -> body(0f, 0.5f, 0.25f, 0f, 0.25f, 0.3f, 0.75f, 0.3f, 0.75f, 0f, 1f, 0.5f, 0.75f, 1f, 0.75f, 0.7f, 0.25f, 0.7f, 0.25f, 1f)
                ShapeKind.BLOCK_UP_DOWN -> body(0.5f, 0f, 1f, 0.25f, 0.7f, 0.25f, 0.7f, 0.75f, 1f, 0.75f, 0.5f, 1f, 0f, 0.75f, 0.3f, 0.75f, 0.3f, 0.25f, 0f, 0.25f)
                ShapeKind.BLOCK_QUAD -> body(
                    0.5f, 0f, 0.65f, 0.17f, 0.57f, 0.17f, 0.57f, 0.43f, 0.83f, 0.43f, 0.83f, 0.35f, 1f, 0.5f, 0.83f, 0.65f,
                    0.83f, 0.57f, 0.57f, 0.57f, 0.57f, 0.83f, 0.65f, 0.83f, 0.5f, 1f, 0.35f, 0.83f, 0.43f, 0.83f, 0.43f, 0.57f,
                    0.17f, 0.57f, 0.17f, 0.65f, 0f, 0.5f, 0.17f, 0.35f, 0.17f, 0.43f, 0.43f, 0.43f, 0.43f, 0.17f, 0.35f, 0.17f,
                )
                ShapeKind.BLOCK_BENT -> body(0f, 0.65f, 0.6f, 0.65f, 0.6f, 0.35f, 0.45f, 0.35f, 0.75f, 0f, 1f, 0.35f, 0.9f, 0.35f, 0.9f, 1f, 0f, 1f)
                ShapeKind.BLOCK_U_TURN -> body(
                    listOf(ShapePoint(0f, 1f)) + arc(0.4f, 0.4f, 0.4f, 0.4f, 180f, 360f, 24) +
                        listOf(ShapePoint(0.8f, 0.55f), ShapePoint(0.9f, 0.55f), ShapePoint(0.7f, 0.9f), ShapePoint(0.5f, 0.55f), ShapePoint(0.6f, 0.55f)) +
                        arc(0.4f, 0.4f, 0.2f, 0.2f, 360f, 180f, 24) + ShapePoint(0.2f, 1f),
                )
                ShapeKind.CHEVRON -> body(0f, 0f, 0.6f, 0f, 1f, 0.5f, 0.6f, 1f, 0f, 1f, 0.4f, 0.5f)
                ShapeKind.HOME_PLATE -> body(0f, 0f, 0.7f, 0f, 1f, 0.5f, 0.7f, 1f, 0f, 1f)
                ShapeKind.NOTCHED_ARROW -> body(0f, 0.3f, 0.6f, 0.3f, 0.6f, 0f, 1f, 0.5f, 0.6f, 1f, 0.6f, 0.7f, 0f, 0.7f, 0.15f, 0.5f)

                ShapeKind.FLOW_PREPARATION -> body(0.2f, 0f, 0.8f, 0f, 1f, 0.5f, 0.8f, 1f, 0.2f, 1f, 0f, 0.5f)
                ShapeKind.FLOW_PREDEFINED -> {
                    body(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                    detail(0.12f, 0f, 0.12f, 1f)
                    detail(0.88f, 0f, 0.88f, 1f)
                }
                ShapeKind.FLOW_DOCUMENT -> body(
                    listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f)) +
                        List(CurveSteps + 1) {
                            val x = 1f - it.toFloat() / CurveSteps
                            ShapePoint(x, 0.88f + 0.12f * sin(2f * PI.toFloat() * (1f - x)))
                        },
                )
                ShapeKind.FLOW_MANUAL_INPUT -> body(0f, 0.2f, 1f, 0f, 1f, 1f, 0f, 1f)
                ShapeKind.FLOW_OFFPAGE -> body(0f, 0f, 1f, 0f, 1f, 0.7f, 0.5f, 1f, 0f, 0.7f)
                ShapeKind.FLOW_DELAY -> body(listOf(ShapePoint(0f, 0f)) + arc(0.5f, 0.5f, 0.5f, 0.5f, 270f, 450f, 48) + ShapePoint(0f, 1f))
                ShapeKind.FLOW_MERGE -> body(0f, 0f, 1f, 0f, 0.5f, 1f)
                ShapeKind.FLOW_EXTRACT -> body(0.5f, 0f, 1f, 1f, 0f, 1f)
                ShapeKind.FLOW_SUMMING -> {
                    body(ellipse(0.5f, 0.5f, 0.5f, 0.5f))
                    detail(0.146f, 0.146f, 0.854f, 0.854f)
                    detail(0.854f, 0.146f, 0.146f, 0.854f)
                }
                ShapeKind.FLOW_OR -> {
                    body(ellipse(0.5f, 0.5f, 0.5f, 0.5f))
                    detail(0.5f, 0f, 0.5f, 1f)
                    detail(0f, 0.5f, 1f, 0.5f)
                }

                ShapeKind.STAR -> body(star(5, -90f, adjust ?: 0.42f))
                ShapeKind.STAR_4 -> body(star(4, -90f, adjust ?: 0.4f))
                ShapeKind.STAR_6 -> body(star(6, -90f, adjust ?: 0.58f))
                ShapeKind.STAR_7 -> body(star(7, -90f, adjust ?: 0.6f))
                ShapeKind.STAR_8 -> body(star(8, -90f, adjust ?: 0.62f))
                ShapeKind.STAR_10 -> body(star(10, -90f, adjust ?: 0.72f))
                ShapeKind.STAR_12 -> body(star(12, -90f, adjust ?: 0.78f))
                ShapeKind.STAR_16 -> body(star(16, -90f, adjust ?: 0.82f))
                ShapeKind.STAR_24 -> body(star(24, -90f, adjust ?: 0.87f))
                ShapeKind.STAR_32 -> body(star(32, -90f, adjust ?: 0.9f))
                ShapeKind.EXPLOSION -> {
                    val radii = floatArrayOf(1f, 0.62f, 0.93f, 0.55f, 1f, 0.6f, 0.9f, 0.58f, 1f, 0.62f, 0.95f, 0.55f, 0.92f, 0.6f, 1f, 0.58f)
                    body(
                        List(radii.size) {
                            val angle = (-90f + 360f * it / radii.size) * Degrees
                            ShapePoint(0.5f + 0.5f * radii[it] * cos(angle), 0.5f + 0.5f * radii[it] * sin(angle))
                        },
                    )
                }
                ShapeKind.WAVE -> body(waves(1f, 0.1f, 0.12f) + waves(1f, 0.1f, 0.88f).reversed())
                ShapeKind.DOUBLE_WAVE -> body(waves(2f, 0.08f, 0.12f) + waves(2f, 0.08f, 0.88f).reversed())
                ShapeKind.RIBBON -> body(0f, 0.2f, 1f, 0.2f, 0.9f, 0.5f, 1f, 0.8f, 0f, 0.8f, 0.1f, 0.5f)

                ShapeKind.CALLOUT_RECT -> body(0f, 0f, 1f, 0f, 1f, 0.75f, 0.5f, 0.75f, 0.1f, 1f, 0.25f, 0.75f, 0f, 0.75f)
                ShapeKind.CALLOUT_ROUNDED -> {
                    val c = corners(0f, 0f, 1f, 0.75f, 0.2f * m, BooleanArray(4) { true }, true)
                    body(c[0] + c[1] + c[2] + listOf(ShapePoint(0.5f, 0.75f), ShapePoint(0.1f, 1f), ShapePoint(0.25f, 0.75f)) + c[3])
                }
                ShapeKind.CALLOUT_OVAL -> body(arc(0.5f, 0.4f, 0.5f, 0.4f, 125f, 465f, 96) + ShapePoint(0.1f, 1f))
                ShapeKind.CALLOUT_CLOUD -> {
                    body(cloud(0.55f, 0.4f, 0.45f, 0.38f))
                    body(ellipse(0.22f, 0.8f, 0.06f, 0.06f))
                    body(ellipse(0.1f, 0.92f, 0.045f, 0.045f))
                }
            }
        }

        private fun heart(): List<ShapePoint> {
            val raw = List(CurveSteps) {
                val t = 2.0 * PI * it / CurveSteps
                val x = 16.0 * sin(t).let { s -> s * s * s }
                val y = 13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t)
                x to -y
            }
            val minX = raw.minOf { it.first }
            val maxX = raw.maxOf { it.first }
            val minY = raw.minOf { it.second }
            val maxY = raw.maxOf { it.second }
            return raw.map { ShapePoint(((it.first - minX) / (maxX - minX)).toFloat(), ((it.second - minY) / (maxY - minY)).toFloat()) }
        }

        /** Una nube: el contorno de una elipse con seis bultos, de picos hacia dentro entre uno y otro. */
        private fun cloud(cx: Float, cy: Float, rx: Float, ry: Float): List<ShapePoint> = List(CurveSteps * 2) {
            val angle = 2.0 * PI * it / (CurveSteps * 2)
            val reach = 0.78 + 0.22 * abs(sin(3.0 * angle))
            ShapePoint(cx + rx * (reach * cos(angle)).toFloat(), cy + ry * (reach * sin(angle)).toFloat())
        }

        private fun brace(mirrored: Boolean): List<ShapePoint> {
            val left = quad(1f, 0f, 0.5f, 0f, 0.5f, 0.2f) + quad(0.5f, 0.3f, 0.5f, 0.5f, 0f, 0.5f) +
                quad(0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.7f) + quad(0.5f, 0.8f, 0.5f, 1f, 1f, 1f)
            return if (mirrored) left.map { ShapePoint(1f - it.x, it.y) } else left
        }
    }
}
