package com.amaranto.core.model.block

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/** Lo que mide una forma en la vida real, calculado sobre su silueta y su tamaño en centímetros. */
object ShapeMeasures {
    private const val TwipsPerCm = 1440.0 / 2.54

    /** Dos lados se consideran iguales si difieren menos de esto (los centímetros van redondeados). */
    private const val SameSide = 0.01

    /** Una medida con nombre, lista para enseñar: «Diámetro» y «4 cm». */
    data class Line(val label: String, val value: String)

    /** Perímetro (suma de todos los contornos cerrados) y área, en cm y cm². */
    data class Size(val perimeter: Double, val area: Double)

    fun cm(twips: Int): Double = twips / TwipsPerCm

    /** Los números con coma decimal y sin ceros de más: «12,57», «4». */
    fun text(value: Double): String {
        val hundredths = Math.round(value * 100)
        val whole = hundredths / 100
        val rest = abs(hundredths % 100)
        return when {
            rest == 0L -> "$whole"
            rest % 10 == 0L -> "$whole,${rest / 10}"
            else -> "$whole,${rest.toString().padStart(2, '0')}"
        }
    }

    fun isEllipse(kind: ShapeKind) = kind == ShapeKind.OVAL || kind == ShapeKind.CIRCLE || kind == ShapeKind.FLOW_CONNECTOR

    /** Perímetro y área de [kind] en una caja de [widthCm] × [heightCm]. Una línea tiene el largo de su trazo y área 0. */
    fun size(kind: ShapeKind, widthCm: Double, heightCm: Double, adjust: Float? = null): Size {
        if (isEllipse(kind)) {
            val a = widthCm / 2
            val b = heightCm / 2
            val h = (a - b) * (a - b) / ((a + b) * (a + b))
            // Fórmula de Ramanujan: exacta en el círculo y con error mínimo en cualquier óvalo.
            val perimeter = PI * (a + b) * (1 + 3 * h / (10 + sqrt(4 - 3 * h)))
            return Size(perimeter, PI * a * b)
        }
        val paths = ShapeGeometry.outline(kind, widthCm.toFloat(), heightCm.toFloat(), adjust = adjust)
        val bodies = paths.filter { it.isBody }
        if (bodies.isEmpty()) {
            return Size(paths.filter { !it.closed }.sumOf { length(it.points, false) }, 0.0)
        }
        var perimeter = 0.0
        var area = 0.0
        for (body in bodies) {
            perimeter += length(body.points, true)
            // Un contorno dentro de otro es un hueco: resta.
            val inside = bodies.count { other -> other !== body && contains(other.points, body.points[0]) }
            area += (if (inside % 2 == 0) 1 else -1) * abs(signedArea(body.points))
        }
        return Size(perimeter, maxOf(0.0, area))
    }

    /** Las medidas que se enseñan de la forma. */
    fun describe(kind: ShapeKind, widthTwips: Int, heightTwips: Int, adjust: Float? = null): List<Line> {
        // Los twips son más finos que un centésimo de cm: se redondea a lo que la persona escribió.
        val w = Math.round(cm(widthTwips) * 100) / 100.0
        val h = Math.round(cm(heightTwips) * 100) / 100.0
        val same = abs(w - h) < SameSide
        val measured = size(kind, w, h, adjust)
        val lines = ArrayList<Line>()
        when {
            kind == ShapeKind.CIRCLE || (isEllipse(kind) && same) -> {
                lines.add(Line("Diámetro", "${text(w)} cm"))
                lines.add(Line("Radio", "${text(w / 2)} cm"))
                lines.add(Line("Circunferencia", "${text(measured.perimeter)} cm"))
                lines.add(Line("Área", "${text(measured.area)} cm²"))
            }
            isEllipse(kind) -> {
                lines.add(Line("Eje horizontal", "${text(w)} cm"))
                lines.add(Line("Eje vertical", "${text(h)} cm"))
                lines.add(Line("Perímetro (aprox.)", "${text(measured.perimeter)} cm"))
                lines.add(Line("Área", "${text(measured.area)} cm²"))
            }
            kind.isLine && kind.category == ShapeCategory.LINES -> {
                lines.add(Line("Ancho", "${text(w)} cm"))
                lines.add(Line("Alto", "${text(h)} cm"))
                if (kind == ShapeKind.LINE || kind == ShapeKind.ARROW || kind == ShapeKind.DOUBLE_ARROW) {
                    lines.add(Line("Largo de la línea", "${text(w)} cm"))
                } else {
                    lines.add(Line("Largo del trazo", "${text(measured.perimeter)} cm"))
                }
            }
            kind.isLine -> {
                lines.add(Line("Ancho", "${text(w)} cm"))
                lines.add(Line("Alto", "${text(h)} cm"))
            }
            kind == ShapeKind.SQUARE || (kind == ShapeKind.RECTANGLE && same) -> {
                lines.add(Line("Lado", "${text(w)} cm"))
                lines.add(Line("Perímetro", "${text(measured.perimeter)} cm"))
                lines.add(Line("Área", "${text(measured.area)} cm²"))
            }
            else -> {
                lines.add(Line("Ancho", "${text(w)} cm"))
                lines.add(Line("Alto", "${text(h)} cm"))
                lines.add(Line("Perímetro", "${text(measured.perimeter)} cm"))
                lines.add(Line("Área", "${text(measured.area)} cm²"))
            }
        }
        return lines
    }

    /**
     * El tamaño en twips con que nace [kind]: el suyo normal, o con [widthCm] de ancho (de diámetro
     * en el círculo) conservando sus proporciones.
     */
    fun startingSize(kind: ShapeKind, widthCm: Double?): Pair<Int, Int> {
        val form = kind.form
        val w = widthCm ?: form.widthCm
        val h = w * form.heightCm / form.widthCm
        return maxOf(MinTwips, (w * TwipsPerCm).toInt()) to maxOf(MinTwips, (h * TwipsPerCm).toInt())
    }

    private const val MinTwips = 142

    private fun length(points: List<ShapePoint>, closed: Boolean): Double {
        var total = 0.0
        for (i in 0 until points.size - 1) total += distance(points[i], points[i + 1])
        if (closed && points.size > 1) total += distance(points.last(), points.first())
        return total
    }

    private fun distance(a: ShapePoint, b: ShapePoint): Double {
        val dx = (a.x - b.x).toDouble()
        val dy = (a.y - b.y).toDouble()
        return sqrt(dx * dx + dy * dy)
    }

    private fun signedArea(points: List<ShapePoint>): Double {
        var sum = 0.0
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x.toDouble() * b.y - b.x.toDouble() * a.y
        }
        return sum / 2
    }

    /** Si [point] cae dentro del polígono [polygon] (regla del rayo). */
    private fun contains(polygon: List<ShapePoint>, point: ShapePoint): Boolean {
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[j]
            if ((a.y > point.y) != (b.y > point.y) &&
                point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }
}
