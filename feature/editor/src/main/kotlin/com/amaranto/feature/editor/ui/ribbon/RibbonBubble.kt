package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * El panel de la cinta como un globo: un rectángulo redondeado con una flecha arriba que apunta
 * a la pestaña abierta. Los píxeles de arriba, hasta [pointerHeight], son solo de la flecha.
 *
 * [anchorX] es el centro de la pestaña medido desde el borde izquierdo del panel; si no es un
 * número (la pestaña aún no se midió) el globo se dibuja sin flecha.
 */
class RibbonBubbleShape(
    private val cornerRadius: Float,
    private val pointerWidth: Float,
    private val pointerHeight: Float,
    private val anchorX: Float,
) : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val body = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, pointerHeight, size.width, size.height),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                ),
            )
        }
        if (anchorX.isNaN()) return Outline.Generic(body)
        // La flecha no se acerca a las esquinas redondeadas.
        val margin = cornerRadius + pointerWidth / 2f
        val center = if (size.width > margin * 2f) anchorX.coerceIn(margin, size.width - margin) else size.width / 2f
        val pointer = Path().apply {
            moveTo(center - pointerWidth / 2f, pointerHeight + OVERLAP)
            lineTo(center, 0f)
            lineTo(center + pointerWidth / 2f, pointerHeight + OVERLAP)
            close()
        }
        val bubble = Path.combine(PathOperation.Union, body, pointer)
        return Outline.Generic(bubble)
    }

    override fun equals(other: Any?): Boolean =
        other is RibbonBubbleShape &&
            other.cornerRadius == cornerRadius &&
            other.pointerWidth == pointerWidth &&
            other.pointerHeight == pointerHeight &&
            (other.anchorX == anchorX || (other.anchorX.isNaN() && anchorX.isNaN()))

    override fun hashCode(): Int {
        var result = cornerRadius.hashCode()
        result = 31 * result + pointerWidth.hashCode()
        result = 31 * result + pointerHeight.hashCode()
        result = 31 * result + anchorX.hashCode()
        return result
    }

    private companion object {
        /** La flecha se mete un poco en el cuerpo para que no quede una rendija entre ambos. */
        const val OVERLAP = 1f
    }
}
