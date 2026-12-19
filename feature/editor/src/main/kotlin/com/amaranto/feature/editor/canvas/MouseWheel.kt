package com.amaranto.feature.editor.canvas

import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.geometry.Offset
import com.amaranto.core.designsystem.tokens.GlassTokens
import kotlin.math.pow

/** Cuánto cambia el zoom con cada muesca de la rueda al pulsar Ctrl. */
private const val WheelZoomPerNotch = 1.1f

/**
 * Rueda del ratón sobre la hoja: sola desplaza hacia arriba o abajo y, con Ctrl, acerca o aleja
 * alrededor del puntero. Un dedo no genera estos eventos, así que no estorba a los gestos táctiles.
 */
suspend fun PointerInputScope.mouseWheel(context: CanvasContext) {
    val step = GlassTokens.Editor.WheelStep.toPx()
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type != PointerEventType.Scroll) continue
            val change = event.changes.firstOrNull() ?: continue
            val notches = change.scrollDelta.y
            if (notches == 0f) continue
            val viewport = context.viewport
            if (event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed) {
                // Hacia arriba (negativo) acerca.
                viewport.stop()
                viewport.pinch(WheelZoomPerNotch.pow(-notches), change.position, Offset.Zero)
                viewport.endGesture(Offset.Zero)
            } else {
                viewport.stop()
                viewport.scrollBy(-notches * step)
            }
            change.consume()
        }
    }
}
