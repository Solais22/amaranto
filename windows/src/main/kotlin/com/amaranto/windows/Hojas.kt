package com.amaranto.windows

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.amaranto.core.layout.CellFragment
import com.amaranto.core.layout.ImageFragment
import com.amaranto.core.layout.LayoutRect
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.layout.PageLayout
import com.amaranto.core.layout.TextFragment
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.position.Selection

/** Píxeles independientes por unidad de maquetación al 100 % (4 unidades = 1 punto = 96/72 px). */
private const val PorUnidad = 96f / 72f / LayoutUnits.PerPoint

private val Tinta = Color(0xFF1D1B20)

/** Una hoja con su contenido, la selección y el cursor. */
@Composable
fun Hoja(sesion: Sesion, indice: Int, zoom: Float, cursorVisible: Boolean, alPulsar: () -> Unit) {
    val disposicion = sesion.hojas
    val pagina = disposicion.pages.getOrNull(indice) ?: return
    val dp = PorUnidad * zoom
    val escala = dp * LocalDensity.current.density
    val seleccion = sesion.seleccion

    Canvas(
        Modifier
            .size((pagina.width * dp).dpUnit, (pagina.height * dp).dpUnit)
            .pointerInput(indice, escala) {
                awaitEachGesture {
                    val abajo = awaitFirstDown()
                    alPulsar()
                    fun posicion(p: Offset) = sesion.hojas.positionAt(indice, p.x / escala, p.y / escala)
                    val inicio = posicion(abajo.position) ?: return@awaitEachGesture
                    sesion.seleccionar(Selection(inicio))
                    drag(abajo.id) { cambio ->
                        posicion(cambio.position)?.let { sesion.seleccionar(Selection(inicio, it)) }
                        cambio.consume()
                    }
                }
            },
    ) {
        drawRect(Color.White)
        scale(escala, escala, pivot = Offset.Zero) {
            contenido(sesion, pagina)
            if (!seleccion.isCollapsed) {
                for (r in disposicion.selectionRects(indice, seleccion.start, seleccion.end)) {
                    drawRect(Color(0x55C2185B), Offset(r.left, r.top), Size(r.right - r.left, r.bottom - r.top))
                }
            } else if (cursorVisible) {
                disposicion.caret(seleccion.focus)?.takeIf { it.page == indice }?.let {
                    drawLine(Color(0xFFC2185B), Offset(it.x, it.top), Offset(it.x, it.bottom), strokeWidth = 1.5f / dp)
                }
            }
        }
    }
}

private val Float.dpUnit get() = androidx.compose.ui.unit.Dp(this)

private fun DrawScope.contenido(sesion: Sesion, pagina: PageLayout) {
    for (trozo in pagina.fragments) {
        when (trozo) {
            is CellFragment -> {
                val b = trozo.bounds
                trozo.shading?.let { drawRect(Color(it), Offset(b.left, b.top), Size(b.right - b.left, b.bottom - b.top)) }
                trozo.top?.let { borde(it, b.left, b.top, b.right, b.top) }
                trozo.bottom?.let { borde(it, b.left, b.bottom, b.right, b.bottom) }
                borde(trozo.start, b.left, b.top, b.left, b.bottom)
                borde(trozo.end, b.right, b.top, b.right, b.bottom)
            }
            is ImageFragment -> imagen(sesion, trozo.image.mediaId, trozo.bounds)
            is TextFragment -> texto(trozo)
            else -> Unit
        }
    }
}

private fun DrawScope.texto(trozo: TextFragment) {
    val parrafo = trozo.measured as? Parrafo ?: return
    val b = trozo.bounds
    trozo.shading?.let { drawRect(Color(it), Offset(b.left, b.top), Size(b.right - b.left, b.bottom - b.top)) }
    translate(trozo.x + parrafo.margen, trozo.paragraphTop) {
        val ancho = parrafo.resultado.size.width.toFloat()
        // A los lados se deja margen: una cursiva puede sobresalir de la caja.
        clipRect(-ancho, parrafo.lines[trozo.firstLine].top, ancho * 2, parrafo.lines[trozo.lastLine].bottom) {
            drawText(parrafo.resultado)
        }
    }
}

private fun DrawScope.imagen(sesion: Sesion, id: String, donde: LayoutRect) {
    val ancho = donde.right - donde.left
    val alto = donde.bottom - donde.top
    val mapa = sesion.imagen(id)
    if (mapa == null) {
        drawRect(Color(0xFFE8E0E4), Offset(donde.left, donde.top), Size(ancho, alto))
        return
    }
    drawImage(
        mapa,
        dstOffset = IntOffset(donde.left.toInt(), donde.top.toInt()),
        dstSize = IntSize(ancho.toInt().coerceAtLeast(1), alto.toInt().coerceAtLeast(1)),
    )
}

private fun DrawScope.borde(borde: Border, x1: Float, y1: Float, x2: Float, y2: Float) {
    if (borde.style == BorderStyle.NONE) return
    drawLine(
        borde.color?.let { Color(it) } ?: Tinta,
        Offset(x1, y1),
        Offset(x2, y2),
        strokeWidth = borde.widthEighthPoints * LayoutUnits.PerPoint / 8f,
    )
}
