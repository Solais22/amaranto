package com.amaranto.core.model.block

import com.amaranto.core.model.style.Alignment

/** Elemento de nivel de bloque. */
sealed interface Block {
    /** Offsets válidos: 0..positionLength. En bloques sin texto, 0 es antes y 1 después. */
    val positionLength: Int
        get() = if (this is Paragraph) length else 1
}

data class Crop(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f) {
    init {
        require(left >= 0f && top >= 0f && right >= 0f && bottom >= 0f) { "El recorte no puede ser negativo" }
        require(left + right < 1f && top + bottom < 1f) { "El recorte no puede cubrir toda la imagen" }
    }
}

enum class TextWrap { INLINE, SQUARE, TIGHT, TOP_AND_BOTTOM, BEHIND, IN_FRONT }

/**
 * Si un objeto suelto aparta el texto. Con [BAND] se reserva una banda «arriba y abajo» a la altura
 * que le corresponde respecto de su párrafo; con [LINE] ocupa la línea en la que estaba (los dibujos
 * «en línea con el texto» de Word). El objeto sigue siendo suelto: se puede mover, agrupar y apilar.
 */
enum class TextReserve { NONE, BAND, LINE }

/** Estilo de color de una imagen, aplicado al dibujarla sin tocar sus bytes. */
enum class ImageTone { NORMAL, GRAYSCALE, SEPIA, INVERT }

/** Cómo se traza el contorno de una forma. */
enum class ShapeDash { SOLID, DASHED, DOTTED }

/**
 * Cómo se dibujó una forma: así se puede volver a dibujar con otro contorno o relleno.
 * [kind] es el nombre de la forma, [stroke] el color del contorno (ARGB), [fill] el del
 * relleno (null es transparente) y [strokeWidth] el grosor del contorno en píxeles de dibujo.
 *
 * Con [fillEnd] el relleno es un degradado que va de [fill] a [fillEnd] en la dirección de
 * [gradientAngle] (0° es de izquierda a derecha y 90° de arriba abajo). Los colores de [middle]
 * se reparten a partes iguales entre los dos (hasta [MaxMiddle]), y con [radial] el degradado
 * sale del centro hacia los bordes en vez de seguir una dirección. [label] es el texto que
 * lleva dentro, de [labelColor] o, si es null, negro o blanco según lo claro que sea el relleno.
 *
 * [adjust] es lo que marca el punto amarillo de la forma (ver [ShapeAdjust]): el tamaño de sus
 * esquinas o lo hondas que son las puntas de una estrella. Con null se usa el de siempre.
 */
data class ShapeSpec(
    val kind: String,
    val stroke: Int,
    val fill: Int?,
    val strokeWidth: Int = DefaultStroke,
    val fillEnd: Int? = null,
    val gradientAngle: Int = DefaultAngle,
    val dash: ShapeDash = ShapeDash.SOLID,
    val shadow: Boolean = false,
    val label: String = "",
    val labelColor: Int? = null,
    val middle: List<Int> = emptyList(),
    val radial: Boolean = false,
    val adjust: Float? = null,
    /**
     * Silueta libre de una forma importada (ver [ShapeOutline]); con ella [kind] es [ShapeOutline.Kind]
     * y la forma se dibuja con estos trazos, a lo ancho y alto que tenga.
     */
    val outline: String? = null,
    /** Tamaño fijo de la letra del texto, en medios puntos (el de Word); null usa la mayor que quepa. */
    val labelSize: Int? = null,
    /** Tamaño de cada renglón, en medios puntos; vacío si todos miden [labelSize]. */
    val lineSizes: List<Int> = emptyList(),
    /** El texto se alinea al principio del recuadro en vez de centrarse. */
    val labelStart: Boolean = false,
) {
    init {
        require(outline == null || outline.length <= ShapeOutline.MaxLength) { "La silueta de la forma es demasiado larga" }
        require(kind.isNotBlank()) { "La forma necesita un nombre" }
        require(strokeWidth in 0..MaxStroke) { "El grosor va de 0 a $MaxStroke" }
        require(gradientAngle in 0..359) { "El ángulo del degradado va de 0 a 359" }
        require(label.length <= MaxLabel) { "El texto de la forma admite $MaxLabel letras" }
        require(middle.size <= MaxMiddle) { "El degradado admite $MaxMiddle colores intermedios" }
        require(adjust == null || adjust in 0f..1f) { "El ajuste de la forma va de 0 a 1" }
    }

    /** Si el relleno es un degradado. */
    val isGradient: Boolean get() = fill != null && fillEnd != null

    /** Los colores del degradado, del primero al último; vacío si el relleno es liso. */
    val gradientColors: List<Int>
        get() {
            val start = fill ?: return emptyList()
            val end = fillEnd ?: return emptyList()
            return listOf(start) + middle + end
        }

    companion object {
        const val MaxMiddle = 3
        const val DefaultStroke = 14
        const val MaxStroke = 60
        const val DefaultAngle = 90
        const val MaxLabel = 200
    }
}

/** Un degradado con nombre para elegir de la lista. */
data class GradientPreset(
    val label: String,
    val start: Int,
    val end: Int,
    val angle: Int = ShapeSpec.DefaultAngle,
    val middle: List<Int> = emptyList(),
    val radial: Boolean = false,
)

/** Cuentas de los degradados y del texto de las formas, sin dibujar nada. */
object ShapePaint {
    /** Degradados listos para usar. */
    val Presets: List<GradientPreset> = listOf(
        GradientPreset("Atardecer", 0xFFF9A03F.toInt(), 0xFFC2185B.toInt()),
        GradientPreset("Océano", 0xFF4FC3F7.toInt(), 0xFF1A237E.toInt()),
        GradientPreset("Bosque", 0xFFA5D6A7.toInt(), 0xFF1B5E20.toInt()),
        GradientPreset("Amaranto", 0xFFE06C9F.toInt(), 0xFF6A1B4D.toInt()),
        GradientPreset("Oro", 0xFFFFE082.toInt(), 0xFFB8860B.toInt()),
        GradientPreset("Metal", 0xFFF5F5F5.toInt(), 0xFF757575.toInt()),
        GradientPreset("Aurora", 0xFF80DEEA.toInt(), 0xFF9575CD.toInt(), 45),
        GradientPreset("Fuego", 0xFFFFEB3B.toInt(), 0xFFD32F2F.toInt(), 0),
        GradientPreset("Arcoíris", 0xFFE53935.toInt(), 0xFF1E88E5.toInt(), 0, listOf(0xFFFDD835.toInt(), 0xFF43A047.toInt())),
        GradientPreset("Trópico", 0xFFFFEE58.toInt(), 0xFF8E24AA.toInt(), 45, listOf(0xFFFF7043.toInt(), 0xFFEC407A.toInt())),
        GradientPreset("Crepúsculo", 0xFFFFB74D.toInt(), 0xFF283593.toInt(), 90, listOf(0xFFE57373.toInt(), 0xFF7E57C2.toInt())),
        GradientPreset("Hielo", 0xFFE3F2FD.toInt(), 0xFF1565C0.toInt(), 90, listOf(0xFF90CAF9.toInt())),
        GradientPreset("Brillo", 0xFFFFFFFF.toInt(), 0xFFFF8F00.toInt(), 0, listOf(0xFFFFD54F.toInt()), radial = true),
        GradientPreset("Esfera", 0xFFF5F5F5.toInt(), 0xFF37474F.toInt(), 0, listOf(0xFF90A4AE.toInt()), radial = true),
    )

    /**
     * Dónde empieza y acaba un degradado de [angle] grados sobre un cuadro de [width] × [height]:
     * (x0, y0, x1, y1) de una esquina a la esquina opuesta o de un lado al contrario, de modo que
     * el primer color toque justo el borde por donde empieza y el segundo, el borde contrario.
     */
    fun gradientLine(angle: Int, width: Float, height: Float): FloatArray {
        val radians = Math.toRadians(angle.toDouble())
        val dx = Math.cos(radians).toFloat()
        val dy = Math.sin(radians).toFloat()
        // Mitad de lo que mide el cuadro proyectado sobre la dirección del degradado.
        val half = (Math.abs(dx) * width + Math.abs(dy) * height) / 2f
        val cx = width / 2f
        val cy = height / 2f
        return floatArrayOf(cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half)
    }

    /** Negro o blanco, el que mejor se lea sobre [background] (el color medio del relleno). */
    fun readableOn(background: Int?, other: Int? = null): Int {
        if (background == null) return Black
        val mixed = if (other == null) background else mix(background, other)
        // El relleno translúcido deja ver la hoja blanca: se mezcla con ella.
        val alpha = (mixed ushr 24) / 255.0
        fun channel(shift: Int) = ((mixed shr shift) and 0xFF) * alpha + 255.0 * (1 - alpha)
        val luminance = (0.299 * channel(16) + 0.587 * channel(8) + 0.114 * channel(0)) / 255.0
        return if (luminance < 0.5) White else Black
    }

    private fun mix(a: Int, b: Int): Int {
        fun part(shift: Int) = ((((a ushr shift) and 0xFF) + ((b ushr shift) and 0xFF)) / 2) shl shift
        return part(24) or part(16) or part(8) or part(0)
    }

    const val Black = 0xFF000000.toInt()
    const val White = 0xFFFFFFFF.toInt()

    /** El color con que se escribe el texto de [spec]: el que mejor se lee sobre el color medio de su relleno. */
    fun labelColor(spec: ShapeSpec): Int =
        spec.labelColor ?: if (spec.isGradient) readableOn(averageColor(spec.gradientColors)) else readableOn(spec.fill)

    /** El color medio de [colors]: cada canal (también la opacidad) es el promedio de los de la lista. */
    fun averageColor(colors: List<Int>): Int {
        if (colors.isEmpty()) return 0
        fun part(shift: Int) = (colors.sumOf { ((it ushr shift) and 0xFF).toLong() } / colors.size).toInt() shl shift
        return part(24) or part(16) or part(8) or part(0)
    }

    /** [spec] con el degradado al revés: el último color pasa a ser el primero y las paradas intermedias se invierten. */
    fun reversed(spec: ShapeSpec): ShapeSpec {
        val start = spec.fill ?: return spec
        val end = spec.fillEnd ?: return spec
        return spec.copy(fill = end, fillEnd = start, middle = spec.middle.reversed())
    }

    /** El ángulo [angle] girado [step] grados, siempre de 0 a 359. */
    fun turned(angle: Int, step: Int): Int = ((angle + step) % 360 + 360) % 360

    /**
     * Cuánto hay que aplastar un degradado radial de radio igual a la mitad del ancho para que
     * llegue justo a los bordes de arriba y abajo de un cuadro de [width] × [height].
     */
    fun radialScaleY(width: Float, height: Float): Float = if (width <= 0f) 1f else height / width

    /** Lo que se mete hacia dentro el cuadro de una forma: el contorno, y la sombra si la lleva, en la unidad de [unit]. */
    fun inset(spec: ShapeSpec, unit: Float): Float =
        (maxOf(spec.strokeWidth / 2f, 2f) + 2f) * unit + if (spec.shadow) ShadowReach * unit else 0f

    /** Cuánto sitio se deja a la sombra, en píxeles de diseño. */
    const val ShadowReach = 14f

    /** El tamaño de letra, en la unidad de [box], que hace caber [text] en un cuadro de [width] × [height]. */
    fun fitTextSize(text: String, width: Float, height: Float, min: Float): Float {
        if (text.isBlank() || width <= 0f || height <= 0f) return min
        val lines = text.lines().size
        val longest = text.lines().maxOf { it.length }.coerceAtLeast(1)
        // Una letra mide cerca de media altura de ancho; se reparte el espacio y se toma el menor.
        val byWidth = width / (longest * CharWidth)
        val byHeight = height / (lines * LineHeight)
        return maxOf(min, minOf(byWidth, byHeight, height))
    }

    private const val CharWidth = 0.55f
    private const val LineHeight = 1.2f

    /**
     * El cuadro donde cabe el texto de una forma de [kind]: el interior en el que es seguro
     * escribir, como fracciones del cuadro (izquierda, arriba, derecha, abajo).
     */
    fun textBox(kind: ShapeKind): FloatArray = when (kind) {
        ShapeKind.OVAL, ShapeKind.CIRCLE, ShapeKind.FLOW_CONNECTOR, ShapeKind.FLOW_SUMMING, ShapeKind.FLOW_OR,
        ShapeKind.DONUT, ShapeKind.SMILEY, ShapeKind.NO_SYMBOL, ShapeKind.SUN, ShapeKind.CALLOUT_OVAL,
        ShapeKind.CLOUD, ShapeKind.CALLOUT_CLOUD -> floatArrayOf(0.15f, 0.15f, 0.85f, 0.85f)
        ShapeKind.TRIANGLE, ShapeKind.FLOW_EXTRACT -> floatArrayOf(0.25f, 0.45f, 0.75f, 0.95f)
        ShapeKind.FLOW_MERGE -> floatArrayOf(0.25f, 0.05f, 0.75f, 0.55f)
        ShapeKind.RIGHT_TRIANGLE -> floatArrayOf(0.05f, 0.45f, 0.55f, 0.95f)
        ShapeKind.DIAMOND, ShapeKind.FLOW_DECISION -> floatArrayOf(0.25f, 0.25f, 0.75f, 0.75f)
        ShapeKind.HEART -> floatArrayOf(0.2f, 0.2f, 0.8f, 0.65f)
        ShapeKind.CALLOUT_RECT, ShapeKind.CALLOUT_ROUNDED -> floatArrayOf(0.05f, 0.05f, 0.95f, 0.7f)
        ShapeKind.CAN, ShapeKind.FLOW_DATABASE -> floatArrayOf(0.05f, 0.3f, 0.95f, 0.9f)
        else -> floatArrayOf(0.08f, 0.08f, 0.92f, 0.92f)
    }
}

/**
 * Imagen en bloque. [width] y [height] van en twips, como las medidas de página.
 * Los bytes viven fuera del modelo y se referencian con [mediaId].
 */
data class Image(
    val mediaId: String,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int = 0,
    val crop: Crop = Crop(),
    val wrap: TextWrap = TextWrap.INLINE,
    val altText: String = "",
    /** Dónde queda en el ancho de la página: START (izquierda), CENTER o END (derecha). */
    val align: Alignment = Alignment.START,
    /** Si la imagen es una forma dibujada por la aplicación, cómo se dibujó. */
    val shape: ShapeSpec? = null,
    /** Brillo y contraste de -100 a 100; 0 deja la imagen como está. */
    val brightness: Int = 0,
    val contrast: Int = 0,
    val tone: ImageTone = ImageTone.NORMAL,
    /** Desplazamiento en twips de una imagen suelta (detrás o delante del texto). */
    val offsetX: Int = 0,
    val offsetY: Int = 0,
    /** Capa entre los objetos sueltos de un mismo ajuste: los de número mayor se dibujan encima. */
    val layer: Int = 0,
    /** Grupo al que pertenece un objeto suelto (se mueven juntos); 0 es ninguno. */
    val group: Int = 0,
    /** Si el desplazamiento vertical se mide desde el borde de arriba de la hoja y no desde el párrafo. */
    val fromPageTop: Boolean = false,
    /** Si la foto se ve recortada en óvalo (redonda si es cuadrada), como las fotos de perfil de Word. */
    val oval: Boolean = false,
    /** Si el texto se aparta de este objeto suelto (ver [TextReserve]); solo cuenta en el cuerpo del documento. */
    val reserve: TextReserve = TextReserve.NONE,
) : Block {
    init {
        require(brightness in -MaxAdjust..MaxAdjust && contrast in -MaxAdjust..MaxAdjust) { "Brillo y contraste van de -100 a 100" }
        require(width > 0 && height > 0) { "La imagen necesita un tamaño positivo" }
        require(group >= 0) { "El grupo no puede ser negativo" }
        require(layer in -MaxLayer..MaxLayer) { "La capa va de -$MaxLayer a $MaxLayer" }
        require(rotationDegrees in 0..359) { "La rotación va de 0 a 359 grados" }
    }

    companion object {
        const val MaxAdjust = 100
        const val MaxLayer = 99
    }
}

data object PageBreak : Block
