package com.amaranto.core.model.block

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * El punto amarillo de una forma: un solo valor que se arrastra para cambiar cómo es por dentro.
 * En los rectángulos con esquinas redondas o cortadas es el tamaño de la esquina (de 0 a la mitad
 * del lado corto); en las estrellas, lo hondas que son las puntas (la distancia del centro a los
 * vértices de dentro, como fracción de la de las puntas). Son cuentas sobre fracciones del cuadro,
 * sin nada de pantalla: la hoja, las pruebas y los botones de ajuste fino usan las mismas.
 */
object ShapeAdjust {
    /** Qué cambia el punto: una esquina, las puntas de una estrella o el grosor (o la profundidad) de la forma. */
    enum class Role { CORNER, STAR, DEPTH }

    /** Con cuántas puntas nace cada estrella (también la geometría de [ShapeGeometry] las usa). */
    private val StarPoints = mapOf(
        ShapeKind.STAR to 5, ShapeKind.STAR_4 to 4, ShapeKind.STAR_6 to 6, ShapeKind.STAR_7 to 7,
        ShapeKind.STAR_8 to 8, ShapeKind.STAR_10 to 10, ShapeKind.STAR_12 to 12, ShapeKind.STAR_16 to 16,
        ShapeKind.STAR_24 to 24, ShapeKind.STAR_32 to 32,
    )

    private val StarDefault = mapOf(
        ShapeKind.STAR to 0.42f, ShapeKind.STAR_4 to 0.4f, ShapeKind.STAR_6 to 0.58f, ShapeKind.STAR_7 to 0.6f,
        ShapeKind.STAR_8 to 0.62f, ShapeKind.STAR_10 to 0.72f, ShapeKind.STAR_12 to 0.78f, ShapeKind.STAR_16 to 0.82f,
        ShapeKind.STAR_24 to 0.87f, ShapeKind.STAR_32 to 0.9f,
    )

    /** Esquina que se ajusta y de qué lado de arriba cuelga el punto: [fromRight] si es la de la derecha. */
    private class Corner(val default: Float, val fromRight: Boolean = false)

    private val Corners = mapOf(
        ShapeKind.ROUNDED to Corner(0.2f),
        ShapeKind.FLOW_ALT_PROCESS to Corner(0.2f),
        ShapeKind.SNIP_ONE to Corner(0.25f, fromRight = true),
        ShapeKind.SNIP_TOP to Corner(0.25f),
        ShapeKind.SNIP_DIAGONAL to Corner(0.25f),
        ShapeKind.ROUND_ONE to Corner(0.3f, fromRight = true),
        ShapeKind.ROUND_TOP to Corner(0.3f),
        ShapeKind.ROUND_DIAGONAL to Corner(0.3f),
    )

    /**
     * Formas cuyo punto cambia un grosor: el marco, el bisel, el anillo, el arco grueso, el cubo y la
     * esquina doblada. [y] es la altura del punto (fracción del alto) y [fromRight] si cuelga del lado derecho.
     */
    private class Depth(val default: Float, val y: Float, val fromRight: Boolean = false)

    private val Depths = mapOf(
        ShapeKind.FRAME to Depth(0.15f, 0.5f),
        ShapeKind.BEVEL to Depth(0.15f, 0.5f),
        ShapeKind.DONUT to Depth(0.25f, 0.5f),
        ShapeKind.BLOCK_ARC to Depth(0.25f, 1f),
        ShapeKind.CUBE to Depth(0.25f, 0f),
        ShapeKind.FOLDED_CORNER to Depth(0.25f, 1f, fromRight = true),
    )

    /** Lo menos y lo más que puede medir un grosor, como fracción del lado corto. */
    private const val DepthMin = 0.05f
    private const val DepthMax = 0.45f

    /** Lo más hondas que pueden ser las puntas: sin llegar a cero (una aguja) ni a uno (un polígono liso). */
    private const val StarMin = 0.1f
    private const val StarMax = 0.95f

    /** Una esquina puede ocupar hasta la mitad del lado corto. */
    private const val CornerMax = 0.5f

    /** El tamaño de esquina con el que el rectángulo redondeado nació, en píxeles de diseño (antes del punto amarillo). */
    const val LegacyRound = 90f

    /** Cuánto mueve cada toque de «más» o «menos» en el ajuste fino. */
    const val Step = 0.05f

    fun role(kind: ShapeKind): Role? = when {
        kind in Corners -> Role.CORNER
        kind in StarPoints -> Role.STAR
        kind in Depths -> Role.DEPTH
        else -> null
    }

    fun has(kind: ShapeKind): Boolean = role(kind) != null

    /** El ajuste con que nace [kind]; 0,5 si la forma no se puede ajustar. */
    fun default(kind: ShapeKind): Float = Corners[kind]?.default ?: Depths[kind]?.default ?: StarDefault[kind] ?: CornerMax

    fun range(kind: ShapeKind): ClosedFloatingPointRange<Float> = when (role(kind)) {
        Role.CORNER -> 0f..CornerMax
        Role.STAR -> StarMin..StarMax
        Role.DEPTH -> DepthMin..DepthMax
        null -> 0f..CornerMax
    }

    /** El ajuste de [kind] a [value], dentro de lo que admite y redondeado al centésimo. */
    fun clamp(kind: ShapeKind, value: Float): Float {
        val range = range(kind)
        return (Math.round(value.coerceIn(range.start, range.endInclusive) * 100f) / 100f).coerceIn(range.start, range.endInclusive)
    }

    /**
     * El ajuste con que se dibuja [spec] en un cuadro de [width] × [height] con un píxel de diseño
     * de [unit]: el suyo, o el de siempre. El rectángulo redondeado nació con una esquina de 90
     * píxeles de diseño, así que ese es su valor de partida mientras nadie lo toque.
     */
    fun effective(spec: ShapeSpec, width: Float, height: Float, unit: Float): Float {
        val kind = ShapeKind.named(spec.kind)
        spec.adjust?.let { return clamp(kind, it) }
        if (kind == ShapeKind.ROUNDED) {
            val side = min(width, height)
            if (side <= 0f) return default(kind)
            return (min(LegacyRound * unit, side / 2f) / side).coerceIn(0f, CornerMax)
        }
        return default(kind)
    }

    /**
     * Dónde está el punto de [kind] con el ajuste [value], como fracción (de 0 a 1) del ancho y del
     * alto de un cuadro de [width] × [height]; null si la forma no se ajusta.
     */
    fun handle(kind: ShapeKind, value: Float, width: Float, height: Float): ShapePoint? {
        if (width <= 0f || height <= 0f) return null
        Corners[kind]?.let { corner ->
            val reach = value * min(width, height) / width
            return ShapePoint(if (corner.fromRight) 1f - reach else reach, 0f)
        }
        Depths[kind]?.let { depth ->
            val reach = value * min(width, height) / width
            return ShapePoint(if (depth.fromRight) 1f - reach else reach, depth.y)
        }
        val points = StarPoints[kind] ?: return null
        // El primer vértice de dentro, entre la primera punta (arriba) y la siguiente.
        val angle = (-90.0 + 180.0 / points) * PI / 180.0
        return ShapePoint(
            (0.5 + 0.5 * value * cos(angle)).toFloat(),
            (0.5 + 0.5 * value * sin(angle)).toFloat(),
        )
    }

    /**
     * El ajuste que corresponde a un dedo en ([fx], [fy]), fracciones del cuadro como las de
     * [handle]. En una esquina cuenta lo que se aleja del lado; en una estrella, lo que se aleja
     * del centro (en cualquier dirección, para que arrastrar sea fácil).
     */
    fun valueAt(kind: ShapeKind, fx: Float, fy: Float, width: Float, height: Float): Float {
        if (width <= 0f || height <= 0f) return default(kind)
        Corners[kind]?.let { corner ->
            val across = if (corner.fromRight) 1f - fx else fx
            return clamp(kind, across * width / min(width, height))
        }
        Depths[kind]?.let { depth ->
            val across = if (depth.fromRight) 1f - fx else fx
            return clamp(kind, across * width / min(width, height))
        }
        val nx = (fx - 0.5f) / 0.5f
        val ny = (fy - 0.5f) / 0.5f
        return clamp(kind, sqrt(nx * nx + ny * ny))
    }
}
