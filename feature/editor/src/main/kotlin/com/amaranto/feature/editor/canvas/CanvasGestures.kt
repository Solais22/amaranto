package com.amaranto.feature.editor.canvas

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.layout.TableGrip
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.position.Selection

private enum class Decision { TAP, MOVE, SELECT, TABLE, OBJECT, CANCEL }

/** Lo que señaló el primer toque de una serie, tal como estaba la hoja en ese momento. */
private data class TapTarget(val position: DocPosition?, val onText: Boolean)

/** Cuenta los toques seguidos en el mismo sitio. */
private class TapCounter {
    private var time = 0L
    private var position = Offset.Zero
    private var count = 0

    /**
     * Los toques siguientes actúan sobre lo que señaló el primero: entre uno y otro puede
     * abrirse el teclado y moverse la hoja bajo el dedo.
     */
    var first: TapTarget? = null

    /** Si [down] llega a tiempo y lo bastante cerca para ser el siguiente toque de la serie. */
    fun continues(down: PointerInputChange, timeout: Long, slop: Float): Boolean =
        count > 0 && down.uptimeMillis - time <= timeout &&
            (down.position - position).getDistance() <= slop

    fun register(follows: Boolean): Int {
        if (!follows) first = null
        count = if (follows) count % 3 + 1 else 1
        return count
    }

    fun finish(up: Long, at: Offset) {
        time = up
        position = at
    }

    fun reset() {
        count = 0
        first = null
    }
}

/**
 * Gestos de la hoja: tocar (una, dos o tres veces), mantener presionado, arrastrar asas y
 * bordes de tabla, desplazar y pellizcar.
 *
 * [onLongPress] avisa para que el teléfono vibre.
 */
suspend fun PointerInputScope.documentGestures(context: CanvasContext, onLongPress: () -> Unit) {
    val taps = TapCounter()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val viewport = context.viewport
        val mouse = down.type == PointerType.Mouse
        // El botón derecho del ratón abre el menú de lo que hay bajo el puntero.
        if (mouse && currentEvent.buttons.isSecondaryPressed) {
            taps.reset()
            viewport.stop()
            contextClick(context, down.position)
            return@awaitEachGesture
        }
        val follows = taps.continues(
            down,
            viewConfiguration.doubleTapTimeoutMillis,
            GlassTokens.Editor.MultiTapSlop.toPx(),
        )
        val wasMoving = viewport.stop()
        // Un segundo toque completa el doble toque: el asa que apareció con el primero no
        // se lo queda.
        // El punto amarillo de una figura se arrastra de inmediato.
        val adjustGrip = if (follows) null else context.adjustGripAt(down.position, GlassTokens.Editor.ImageGripTouch.toPx())
        if (adjustGrip != null) {
            taps.reset()
            dragAdjust(context, down, adjustGrip)
            if (wasMoving) settle(viewport)
            return@awaitEachGesture
        }
        // Los puntos de la imagen seleccionada se arrastran de inmediato.
        val imageGrip = if (follows) {
            null
        } else {
            context.imageGripAt(down.position, GlassTokens.Editor.ImageGripTouch.toPx())
        }
        if (imageGrip != null) {
            taps.reset()
            dragImage(context, down, imageGrip)
            if (wasMoving) settle(viewport)
            return@awaitEachGesture
        }
        val handle = if (follows) {
            null
        } else {
            context.handleAt(
                down.position,
                radius = GlassTokens.Editor.HandleRadius.toPx(),
                reach = GlassTokens.Editor.HandleTouch.toPx(),
                overlap = GlassTokens.Editor.HandleOverlap.toPx(),
            )
        }
        if (handle != null) {
            taps.reset()
            dragHandle(context, down, handle)
            if (wasMoving) settle(viewport)
            return@awaitEachGesture
        }
        // Un borde de tabla solo se arrastra si el dedo se mueve: tocarlo sigue siendo tocar el texto.
        val table = if (follows) {
            null
        } else {
            context.tableAt(
                down.position,
                offset = GlassTokens.Editor.TableDotOffset.toPx(),
                dotReach = GlassTokens.Editor.TableDotTouch.toPx(),
                lineReach = GlassTokens.Editor.TableLineTouch.toPx(),
            )
        }

        // Una imagen que ya flota se mueve arrastrando su cuerpo, sin tener que mantenerla presionada.
        val body = !follows && context.freeImageBodyAt(down.position)

        var released = down
        // Con el ratón, arrastrar sobre el texto selecciona; sobre una imagen o fuera del texto, desplaza.
        val mouseSelects = mouse && context.imageAt(down.position) == null && context.positionAt(down.position) != null
        // El ratón no tiene pulsación larga: mantener el botón quieto no hace nada.
        val longPress = if (mouse) Long.MAX_VALUE else viewConfiguration.longPressTimeoutMillis
        // withTimeoutOrNull devuelve null cuando se agota el tiempo: es una pulsación larga.
        val decision = withTimeoutOrNull(longPress) {
            var result: Decision? = null
            while (result == null) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                result = when {
                    event.changes.count { it.pressed } > 1 -> Decision.MOVE
                    change == null || change.isConsumed -> Decision.CANCEL
                    change.changedToUp() -> {
                        released = change
                        change.consume()
                        Decision.TAP
                    }
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop ->
                        when {
                            body -> Decision.OBJECT
                            table?.accepts(change.position - down.position) == true -> Decision.TABLE
                            mouseSelects -> Decision.SELECT
                            else -> Decision.MOVE
                        }
                    else -> null
                }
            }
            result
        }

        when (decision) {
            Decision.TAP -> if (wasMoving && !follows) {
                // El toque solo sirvió para frenar la hoja.
                taps.reset()
                settle(viewport)
            } else {
                // La hoja se estaba acomodando sola al cursor tras el toque anterior.
                if (wasMoving) settle(viewport)
                val count = taps.register(follows)
                taps.finish(released.uptimeMillis, down.position)
                val target = taps.first ?: TapTarget(
                    context.positionAt(down.position),
                    context.isOnText(down.position, GlassTokens.Editor.TextTouchSlack.toPx()),
                ).also { taps.first = it }
                if (tap(context, down.position, target, count)) taps.reset()
            }
            Decision.MOVE -> {
                taps.reset()
                moveSheet(context, down)
            }
            Decision.SELECT -> {
                taps.reset()
                mouseSelect(context, down)
                if (wasMoving) settle(viewport)
            }
            Decision.OBJECT -> {
                taps.reset()
                dragObject(context, down)
                if (wasMoving) settle(viewport)
            }
            Decision.TABLE -> {
                taps.reset()
                table?.let { dragTable(context, down, it) }
                if (wasMoving) settle(viewport)
            }
            null -> {
                taps.reset()
                onLongPress()
                // Quien mantiene una imagen quiere moverla; quien mantiene un punto de la tabla, arrastrarlo.
                val picture = context.imageAt(down.position)
                if (picture != null) {
                    if (context.selectedImage()?.second?.position != picture) context.selectImage(picture)
                    context.input.hideKeyboard()
                    dragObject(context, down)
                } else if (table?.onDot == true) {
                    dragTable(context, down, table)
                } else {
                    longPress(context, down)
                }
                if (wasMoving) settle(viewport)
            }
            Decision.CANCEL -> if (wasMoving) settle(viewport)
        }
    }
}

/** Devuelve a su sitio una hoja que se detuvo fuera de los límites. */
private fun settle(viewport: ViewportState) {
    viewport.beginGesture()
    viewport.endGesture(Offset.Zero)
}

/** Devuelve true si la serie de toques termina aquí. */
private fun tap(context: CanvasContext, at: Offset, target: TapTarget, count: Int): Boolean {
    val ui = context.ui
    if (count == 2 && !target.onText) {
        ui.menuVisible = false
        context.viewport.toggleZoom(at)
        return true
    }
    if (count == 1) {
        // Tocar una imagen la selecciona entera: así se le pueden cambiar tamaño y giro.
        context.imageAt(at)?.let { image ->
            // Tocar otra vez una forma ya seleccionada abre sus propiedades: lo que mide y su tamaño exacto.
            val chosen = context.selectedImage()?.second
            if (!ui.viewOnly && chosen != null && chosen.position == image && chosen.image.shape != null) {
                ui.menuVisible = false
                ui.caretHandle = false
                context.input.hideKeyboard()
                ui.shapeProperties()
                return false
            }
            context.selectImage(image)
            // Tocar un objeto abre su propio menú: mover, capas, alinear, ajuste y formato.
            ui.objectMode = ObjectMenuMode.MAIN
            ui.menuVisible = true
            ui.caretHandle = false
            context.input.hideKeyboard()
            return false
        }
    }
    val position = target.position ?: return true
    val selection = context.session.state.selection
    if (count == 1 && selection.isCollapsed && selection.focus == position && ui.caretHandle) {
        // Tocar donde ya está el cursor abre o cierra el menú.
        ui.menuVisible = !ui.menuVisible
    } else {
        context.session.tap(position, count)
        ui.menuVisible = count > 1
        ui.caretHandle = count == 1
    }
    if (!ui.viewOnly) context.input.showKeyboard()
    return false
}

private suspend fun AwaitPointerEventScope.moveSheet(context: CanvasContext, down: PointerInputChange) {
    val viewport = context.viewport
    context.ui.menuVisible = false
    val tracker = VelocityTracker()
    tracker.addPointerInputChange(down)
    var fingers = 1
    viewport.beginGesture()
    var completed = false
    try {
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) break
            if (pressed.size >= 2) {
                viewport.pinch(
                    event.calculateZoom(),
                    event.calculateCentroid(useCurrent = true),
                    event.calculatePan(),
                )
                tracker.resetTracking()
            } else {
                if (fingers != 1) tracker.resetTracking()
                viewport.drag(event.calculatePan())
                tracker.addPointerInputChange(pressed.first())
            }
            fingers = pressed.size
            event.changes.forEach { it.consume() }
        }
        completed = true
    } finally {
        val velocity = if (completed && fingers == 1) {
            val measured = tracker.calculateVelocity()
            Offset(measured.x, measured.y)
        } else {
            Offset.Zero
        }
        viewport.endGesture(velocity)
    }
}

/**
 * Clic derecho: coloca el cursor (o selecciona la imagen) bajo el puntero y abre el menú que
 * corresponde: el de objeto sobre una imagen o figura y el de texto en cualquier otro sitio.
 */
private fun AwaitPointerEventScope.contextClick(context: CanvasContext, at: Offset) {
    val ui = context.ui
    val session = context.session
    context.input.focus()
    val picture = context.imageAt(at)
    if (picture != null) {
        if (context.selectedImage()?.second?.position != picture) context.selectImage(picture)
        ui.objectMode = ObjectMenuMode.MAIN
        ui.caretHandle = false
        ui.menuVisible = true
        context.input.hideKeyboard()
        return
    }
    // Fuera del texto (márgenes, espacios vacíos o el gris de alrededor) el menú es el de la hoja.
    if (!context.isOnText(at, GlassTokens.Editor.TextTouchSlack.toPx())) {
        ui.menuVisible = false
        ui.caretHandle = false
        // Un documento abierto solo para leer no cambia la hoja.
        if (!ui.viewOnly) ui.pageMenu()
        return
    }
    val position = context.positionAt(at) ?: return
    val selection = session.state.selection
    // Un clic derecho dentro de lo seleccionado respeta la selección; fuera de ella, mueve el cursor.
    val inside = !selection.isCollapsed && position >= selection.start && position <= selection.end
    if (!inside) session.tap(position, 1)
    ui.caretHandle = false
    ui.menuVisible = true
}

/** Arrastrar con el ratón: la selección va desde donde se pulsó hasta donde está el puntero. */
private suspend fun AwaitPointerEventScope.mouseSelect(context: CanvasContext, down: PointerInputChange) {
    val ui = context.ui
    val session = context.session
    ui.menuVisible = false
    ui.caretHandle = false
    context.input.focus()
    val anchor = context.positionAt(down.position) ?: return
    session.tap(anchor, 1)
    var pointer = down.position
    var direction = 0
    while (true) {
        // Con el puntero en el borde, la hoja se desplaza sola aunque el ratón esté quieto.
        val event = if (direction == 0) awaitPointerEvent() else withTimeoutOrNull(DragScrollTick) { awaitPointerEvent() }
        if (event == null) {
            val before = context.viewport.offsetY
            context.viewport.scrollBy(direction * GlassTokens.Editor.DragScrollStep.toPx())
            if (context.viewport.offsetY == before) {
                direction = 0
            } else {
                context.positionAt(pointer)?.let { session.select(Selection(anchor, it)) }
            }
            continue
        }
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        change.consume()
        if (!change.pressed) break
        pointer = change.position
        direction = scrollDirection(context, pointer.y)
        val target = context.positionAt(pointer) ?: continue
        session.select(Selection(anchor, target))
    }
    // Al soltar, el menú de texto queda a la mano igual que tras una pulsación larga.
    ui.menuVisible = !session.state.selection.isCollapsed
}

/** Selecciona la palabra bajo el dedo; si se arrastra, la selección se extiende. */
private suspend fun AwaitPointerEventScope.longPress(context: CanvasContext, down: PointerInputChange) {
    val ui = context.ui
    val session = context.session
    ui.menuVisible = false
    ui.caretHandle = false
    context.input.focus()
    val position = context.positionAt(down.position) ?: return
    val selection = session.state.selection
    val inside = !selection.isCollapsed && position >= selection.start && position <= selection.end
    val slack = GlassTokens.Editor.TextTouchSlack.toPx()
    if (!inside) session.tap(position, if (context.isOnText(down.position, slack)) 2 else 1)
    val base = session.state.selection
    var extending = false
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) extending = true
            if (!extending) continue
            val target = context.positionAt(change.position) ?: continue
            session.select(
                when {
                    target < base.start -> Selection(base.end, target)
                    target > base.end -> Selection(base.start, target)
                    else -> base
                },
            )
            context.magnify(target)
        }
    } finally {
        ui.magnifier = Offset.Unspecified
    }
    ui.menuVisible = true
}

private suspend fun AwaitPointerEventScope.dragHandle(
    context: CanvasContext,
    down: PointerInputChange,
    place: HandlePlace,
) {
    val ui = context.ui
    val selection = context.session.state.selection
    val fixed = when (place.handle) {
        Handle.START -> selection.end
        Handle.END -> selection.start
        Handle.CARET -> null
    }
    val drag = HandleDrag(place.handle, fixed, down.position - place.caretMiddle, down.position)
    val menuWasVisible = ui.menuVisible
    ui.menuVisible = false
    ui.drag = drag
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) drag.moved = true
            if (!drag.moved) continue
            drag.pointer = change.position
            context.applyDrag(drag)
        }
    } finally {
        ui.drag = null
        ui.magnifier = Offset.Unspecified
    }
    // Tocar el asa del cursor sin moverla abre o cierra el menú.
    ui.menuVisible = if (!drag.moved && place.handle == Handle.CARET) !menuWasVisible else true
}

private suspend fun AwaitPointerEventScope.dragImage(
    context: CanvasContext,
    down: PointerInputChange,
    drag: ImageDrag,
) {
    val ui = context.ui
    ui.menuVisible = false
    var released = false
    var last = drag
    try {
        while (!released) {
            val event = awaitPointerEvent()
            // Un segundo dedo cancela: sirve para arrepentirse.
            if (event.changes.count { it.pressed } > 1) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            released = !change.pressed
            val delta = change.position - down.position
            if (delta.getDistance() > viewConfiguration.touchSlop) {
                context.moveImageDrag(drag, delta)
                last = ui.imageDrag ?: last
            }
        }
    } finally {
        ui.imageDrag = null
    }
    if (released) context.finishImageDrag(last)
}

/** Arrastra el punto amarillo de una figura; al soltar guarda el ajuste. */
private suspend fun AwaitPointerEventScope.dragAdjust(
    context: CanvasContext,
    down: PointerInputChange,
    drag: AdjustDrag,
) {
    val ui = context.ui
    ui.menuVisible = false
    var released = false
    var last = drag
    try {
        ui.adjustDrag = drag
        while (!released) {
            val event = awaitPointerEvent()
            // Un segundo dedo cancela: sirve para arrepentirse.
            if (event.changes.count { it.pressed } > 1) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            released = !change.pressed
            context.moveAdjustDrag(drag, change.position)
            last = ui.adjustDrag ?: last
        }
    } finally {
        ui.adjustDrag = null
    }
    if (released) context.finishAdjustDrag(last)
}

/** Cada cuántos milisegundos avanza la hoja con el dedo quieto junto a un borde. */
private const val DragScrollTick = 16L

/** Hacia dónde debe correr la hoja con el dedo en [y]: 1 arriba, -1 abajo, 0 quieta. */
private fun AwaitPointerEventScope.scrollDirection(context: CanvasContext, y: Float): Int {
    val band = GlassTokens.Editor.DragScrollBand.toPx()
    return when {
        y < band -> 1
        y > context.viewport.size.height - band -> -1
        else -> 0
    }
}

/**
 * Mueve libremente el objeto seleccionado con el dedo. Si se suelta sin haberse movido solo se
 * abre su menú; si se movió, el menú ofrece dejarlo ahí o alinearlo.
 */
private suspend fun AwaitPointerEventScope.dragObject(context: CanvasContext, down: PointerInputChange) {
    val ui = context.ui
    ui.menuVisible = false
    val (page, fragment) = context.selectedImage() ?: return
    // Una imagen con texto alrededor cambia de párrafo y de lado, y el texto se acomoda en vivo.
    val reanchoring = context.canReanchor()
    var moved = false
    var released = false
    var last: ObjectDrag? = null
    var pointer = down.position
    var scrolled = 0f
    var direction = 0
    try {
        while (!released) {
            val event = if (direction == 0) awaitPointerEvent() else withTimeoutOrNull(DragScrollTick) { awaitPointerEvent() }
            if (event == null) {
                val before = context.viewport.offsetY
                context.viewport.scrollBy(direction * GlassTokens.Editor.DragScrollStep.toPx())
                val step = context.viewport.offsetY - before
                if (step == 0f) {
                    direction = 0
                } else {
                    scrolled -= step
                    val current = ObjectDrag(page, fragment, pointer - down.position + Offset(0f, scrolled))
                    context.moveReanchor(current, pointer)
                    last = current
                }
                continue
            }
            // Un segundo dedo cancela: sirve para arrepentirse.
            if (event.changes.count { it.pressed } > 1) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            released = !change.pressed
            pointer = change.position
            val finger = pointer - down.position
            if (finger.getDistance() > viewConfiguration.touchSlop) moved = true
            direction = if (moved && reanchoring && !released) scrollDirection(context, pointer.y) else 0
            val delta = finger + Offset(0f, scrolled)
            if (moved) {
                val current = ObjectDrag(page, fragment, delta)
                if (reanchoring) context.moveReanchor(current, change.position) else context.moveObjectDrag(current)
                last = current
            }
        }
    } finally {
        // Se conserva lo anotado para que, al soltar, el contorno estirado pueda volver con rebote.
        if (!released || !moved) {
            ui.objectDrag = null
            if (reanchoring) context.cancelReanchor()
        }
    }
    if (!released) return
    if (moved && last != null) {
        if (reanchoring) {
            context.finishReanchor()
            ui.objectDrag = null
        } else {
            context.finishObjectDrag(last)
            context.releaseObjectDrag()
        }
        ui.objectMode = ObjectMenuMode.PLACED
    } else {
        ui.objectMode = ObjectMenuMode.MAIN
    }
    ui.menuVisible = true
}

private suspend fun AwaitPointerEventScope.dragTable(
    context: CanvasContext,
    down: PointerInputChange,
    drag: TableDrag,
) {
    val ui = context.ui
    ui.menuVisible = false
    ui.tableDrag = drag
    // El asa de la esquina superior no cambia medidas: lleva la tabla a otro párrafo y de lado.
    val moving = drag.grip == TableGrip.Move
    var moved = false
    var released = false
    var pointer = down.position
    var direction = 0
    try {
        while (!released) {
            val event = if (direction == 0) awaitPointerEvent() else withTimeoutOrNull(DragScrollTick) { awaitPointerEvent() }
            if (event == null) {
                if (!context.viewport.scrollBy(direction * GlassTokens.Editor.DragScrollStep.toPx())) {
                    direction = 0
                } else {
                    context.moveTableReanchor(drag, pointer, pointer - down.position)
                }
                continue
            }
            // Un segundo dedo cancela: sirve para arrepentirse.
            if (event.changes.count { it.pressed } > 1) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            released = !change.pressed
            pointer = change.position
            val delta = change.position - down.position
            direction = if (moved && moving && !released) scrollDirection(context, pointer.y) else 0
            // Soltar sin haberse movido no cambia nada.
            if (delta.getDistance() > viewConfiguration.touchSlop) moved = true
            if (!moved) continue
            if (moving) context.moveTableReanchor(drag, change.position, delta) else context.moveTableDrag(drag, delta)
        }
    } finally {
        ui.tableDrag = null
        if (moving && !released) context.cancelReanchor()
    }
    if (!released) return
    if (moving) context.finishTableReanchor() else context.finishTableDrag(drag)
}
