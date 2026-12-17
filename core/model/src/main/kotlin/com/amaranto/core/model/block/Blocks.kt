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

/** Estilo de color de una imagen, aplicado al dibujarla sin tocar sus bytes. */
enum class ImageTone { NORMAL, GRAYSCALE, SEPIA, INVERT }

/**
 * Cómo se dibujó una forma: así se puede volver a dibujar con otro contorno o relleno.
 * [kind] es el nombre de la forma, [stroke] el color del contorno (ARGB), [fill] el del
 * relleno (null es transparente) y [strokeWidth] el grosor del contorno en píxeles de dibujo.
 */
data class ShapeSpec(val kind: String, val stroke: Int, val fill: Int?, val strokeWidth: Int = DefaultStroke) {
    init {
        require(kind.isNotBlank()) { "La forma necesita un nombre" }
        require(strokeWidth in 0..MaxStroke) { "El grosor va de 0 a $MaxStroke" }
    }

    companion object {
        const val DefaultStroke = 14
        const val MaxStroke = 60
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
