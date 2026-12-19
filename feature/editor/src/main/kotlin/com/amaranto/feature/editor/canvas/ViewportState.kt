package com.amaranto.feature.editor.canvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.amaranto.core.designsystem.motion.RubberBand
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.GlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.MotionTokens
import com.amaranto.core.layout.CaretBox
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.layout.PageLayout
import com.amaranto.core.layout.PageStack
import com.amaranto.core.layout.ViewportMath
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Velocidad máxima, en píxeles por segundo, con la que se rebota en un borde. */
private const val MaxBounceVelocity = 4_000f

private const val ZoomTolerance = 0.01f

/** Cada paso de Ctrl y + o - acerca o aleja un 10 %. */
private const val ZoomStepFactor = 1.1f

/** Cuánto puede alejarse de los límites el zoom pedido por los dedos, antes de la goma. */
private const val RawZoomSlack = 4f

/** Un punto de la hoja: página y coordenadas dentro de ella, en unidades de maquetación. */
data class PagePoint(val page: Int, val x: Float, val y: Float)

/**
 * Zoom y desplazamiento de las hojas. Los valores que se dibujan son estado de Compose y solo
 * se leen al dibujar: mover o rebotar no vuelve a medir nada.
 */
@Stable
class ViewportState(
    private val scope: CoroutineScope,
    private val decay: DecayAnimationSpec<Float>,
) {
    var zoom by mutableFloatStateOf(1f)
        private set
    var offsetX by mutableFloatStateOf(0f)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set

    /** Hay un dedo moviendo la hoja o una animación en marcha. */
    var moving by mutableStateOf(false)
        private set

    /** Dos dedos están sobre la hoja cambiando el zoom. */
    var pinching by mutableStateOf(false)
        private set

    /** Cuenta los cambios de zoom que terminan o se piden: el indicador reaparece con cada uno. */
    var zoomChanges by mutableIntStateOf(0)
        private set

    var size by mutableStateOf(IntSize.Zero)
        private set

    var stack by mutableStateOf(PageStack(emptyList()))
        private set

    var settings = GlassSettings()

    private var pages: List<PageLayout> = emptyList()
    private var density = Density(1f)
    private var configured = false
    private var fit = 1f

    private var rawX = 0f
    private var rawY = 0f
    private var rawZoom = 1f
    private var focus = Offset.Zero
    private var dragging = false
    private var animation: Job? = null
    private var zoomAnimation: Job? = null
    private var jumpAnimation: Job? = null

    /** Píxeles por unidad de maquetación con el zoom actual. */
    val scale: Float get() = ViewportMath.scale(zoom, density.density)

    private val minZoom: Float get() = ViewportMath.minZoom(fit)

    val zoomPercent: Int get() = ViewportMath.percent(zoom, minZoom)

    private val padding: Float get() = with(density) { GlassTokens.Editor.PagePadding.toPx() }

    private val bottomPadding: Float get() = with(density) { GlassTokens.Editor.PillSpace.toPx() }

    private fun rangeX(scale: Float) = ViewportMath.offsetRange(
        stack.width * scale, size.width.toFloat(), padding, padding, center = true,
    )

    private fun rangeY(scale: Float) = ViewportMath.offsetRange(
        stack.height * scale, size.height.toFloat(), padding, bottomPadding, center = false,
    )

    val ready: Boolean get() = size.width > 0 && size.height > 0 && stack.count > 0

    /** Cuántas unidades de maquetación ocupan [pixels] píxeles con el zoom actual. */
    fun toUnits(pixels: Float): Float = pixels / scale

    /** Se llama cuando cambia la paginación o el tamaño de la ventana. */
    fun configure(layout: DocumentLayout, newSize: IntSize, newDensity: Density) {
        val newStack = PageStack(layout.pages)
        val widthChanged = newSize.width != size.width || newStack.width != stack.width
        val wasFitted = abs(zoom - fit) < ZoomTolerance
        pages = layout.pages
        stack = newStack
        size = newSize
        density = newDensity
        if (!ready) return
        fit = ViewportMath.fitZoom(size.width.toFloat(), stack.width, density.density, padding)
        if (!configured) {
            configured = true
            zoom = fit
            offsetX = rangeX(scale).start
            offsetY = rangeY(scale).endInclusive
            return
        }
        if (dragging) return
        if (widthChanged) {
            stop()
            if (wasFitted) zoom = fit
            zoom = zoom.coerceIn(minZoom, ViewportMath.MaxZoom)
        }
        if (animation?.isActive != true) clamp()
    }

    private fun clamp() {
        offsetX = offsetX.coerceIn(rangeX(scale))
        offsetY = offsetY.coerceIn(rangeY(scale))
    }

    // --- Conversión entre pantalla y hoja ---

    fun toScreen(page: Int, x: Float, y: Float): Offset {
        val current = scale
        return Offset(
            offsetX + (stack.left(page) + x) * current,
            offsetY + (stack.top(page) + y) * current,
        )
    }

    fun toPage(screen: Offset): PagePoint {
        val current = scale
        val x = (screen.x - offsetX) / current
        val y = (screen.y - offsetY) / current
        val page = stack.pageAt(y)
        return PagePoint(page, x - stack.left(page), y - stack.top(page))
    }

    fun visiblePages(): IntRange {
        val current = scale
        return stack.visiblePages(-offsetY / current, (size.height - offsetY) / current)
    }

    /** Página que ocupa el centro de la pantalla. */
    fun currentPage(): Int = if (ready) stack.pageAt((size.height / 2f - offsetY) / scale) else 0

    // --- Gestos ---

    /** Detiene cualquier movimiento. Devuelve true si la hoja estaba en marcha. */
    fun stop(): Boolean {
        val running = animation?.isActive == true
        animation?.cancel()
        animation = null
        if (!dragging) moving = false
        return running
    }

    fun beginGesture() {
        stop()
        dragging = true
        moving = true
        rawX = unstretch(offsetX, rangeX(scale), size.width.toFloat())
        rawY = unstretch(offsetY, rangeY(scale), size.height.toFloat())
        rawZoom = zoom
    }

    fun drag(delta: Offset) {
        val horizontal = rangeX(scale)
        val vertical = rangeY(scale)
        // Una hoja que cabe a lo ancho no se mueve de lado.
        if (horizontal.start < horizontal.endInclusive) rawX += delta.x
        rawY += delta.y
        offsetX = stretch(rawX, horizontal, size.width.toFloat())
        offsetY = stretch(rawY, vertical, size.height.toFloat())
    }

    fun pinch(zoomChange: Float, centroid: Offset, pan: Offset) {
        pinching = true
        val before = scale
        rawZoom = (rawZoom * zoomChange)
            .coerceIn(minZoom / RawZoomSlack, ViewportMath.MaxZoom * RawZoomSlack)
        zoom = if (settings.bounceActive) {
            ViewportMath.rubberZoom(rawZoom, minZoom, ViewportMath.MaxZoom)
        } else {
            rawZoom.coerceIn(minZoom, ViewportMath.MaxZoom).also { rawZoom = it }
        }
        focus = centroid
        offsetX = ViewportMath.zoomOffset(offsetX, centroid.x, before, scale) + pan.x
        offsetY = ViewportMath.zoomOffset(offsetY, centroid.y, before, scale) + pan.y
        rawX = unstretch(offsetX, rangeX(scale), size.width.toFloat())
        rawY = unstretch(offsetY, rangeY(scale), size.height.toFloat())
    }

    /** Al levantar los dedos: inercia, y rebote de lo que se haya pasado de los límites. */
    fun endGesture(velocity: Offset) {
        dragging = false
        val wasPinching = pinching
        if (pinching) {
            pinching = false
            zoomChanges++
        }
        var targetZoom = zoom.coerceIn(minZoom, ViewportMath.MaxZoom)
        // Soltar casi a la medida de la pantalla deja la hoja exactamente ajustada.
        if (wasPinching) targetZoom = ViewportMath.snapZoom(targetZoom, fit)
        if (abs(targetZoom - zoom) > 1e-4f) {
            animateZoom(targetZoom, focus, MotionTokens.BounceDamping)
            return
        }
        animate {
            coroutineScope {
                launch { settle(offsetX, velocity.x, rangeX(scale)) { offsetX = it } }
                launch { settle(offsetY, velocity.y, rangeY(scale)) { offsetY = it } }
            }
        }
    }

    private suspend fun settle(
        start: Float,
        velocity: Float,
        range: ClosedFloatingPointRange<Float>,
        update: (Float) -> Unit,
    ) {
        val value = Animatable(start)
        if (start < range.start || start > range.endInclusive) {
            // Soltado fuera de los límites: vuelve con un resorte.
            value.animateTo(start.coerceIn(range), bounceSpring()) { update(this.value) }
            return
        }
        if (range.start >= range.endInclusive) return
        value.updateBounds(range.start, range.endInclusive)
        val result = value.animateDecay(velocity, decay) { update(this.value) }
        if (result.endReason == AnimationEndReason.BoundReached && settings.bounceActive) {
            val edge = value.value
            Animatable(edge).animateTo(
                targetValue = edge,
                animationSpec = bounceSpring(),
                initialVelocity = result.endState.velocity.coerceIn(-MaxBounceVelocity, MaxBounceVelocity),
            ) { update(this.value) }
        }
    }

    private fun bounceSpring() = settings.motionSpring<Float>(
        damping = if (settings.bounceActive) MotionTokens.BounceDamping else 1f,
    )

    /**
     * Alterna entre la hoja completa y el texto a todo el ancho (sin los márgenes), dejando a
     * la altura del dedo lo que hay en [around].
     */
    fun toggleZoom(around: Offset) {
        if (!ready) return
        if (abs(zoom - fit) < ZoomTolerance) fitText(around) else fitWidth(around)
    }

    /** La misma alternancia, alrededor del centro de la pantalla. */
    fun toggleZoom() = toggleZoom(Offset(size.width / 2f, size.height / 2f))

    fun fitWidth() = fitWidth(Offset(size.width / 2f, size.height / 2f))

    private fun fitWidth(around: Offset) {
        stop()
        animateZoom(fit, around, MotionTokens.GeneralDamping)
    }

    /** Acerca hasta que el ancho del texto de la página tocada llena la pantalla. */
    private fun fitText(around: Offset) {
        stop()
        val page = toPage(around).page
        val setup = pages.getOrNull(page)?.setup ?: return
        val side = with(density) { GlassTokens.Editor.TextFitPadding.toPx() }
        val width = LayoutUnits.fromTwips(setup.contentWidth)
        val target = ViewportMath.fitZoom(size.width.toFloat(), width, density.density, side)
        val left = stack.left(page) + LayoutUnits.fromTwips(setup.margins.start)
        val x = side - left * ViewportMath.scale(target, density.density)
        animateZoom(target, around, MotionTokens.GeneralDamping, x)
    }

    /** Aleja o acerca hasta que la página del centro de la pantalla se ve entera. */
    fun fitPage() {
        if (!ready) return
        stop()
        val index = toPage(Offset(size.width / 2f, size.height / 2f)).page
        val setup = pages.getOrNull(index)?.setup ?: return
        val side = with(density) { GlassTokens.Editor.TextFitPadding.toPx() }
        val tall = ViewportMath.fitZoom(size.height.toFloat(), LayoutUnits.fromTwips(setup.height), density.density, side)
        zoom = minOf(fit, tall).coerceIn(minZoom, ViewportMath.MaxZoom)
        offsetY = -stack.top(index) * scale + side
        clamp()
        rawX = offsetX
        rawY = offsetY
        zoomChanges++
    }

    fun actualSize() {
        stop()
        animateZoom(1f, Offset(size.width / 2f, size.height / 2f), MotionTokens.GeneralDamping)
    }

    /** Lleva el zoom a [percent] por ciento con la animación de siempre. */
    fun zoomTo(percent: Int) {
        if (!ready) return
        stop()
        val target = (percent / 100f).coerceIn(minZoom, ViewportMath.MaxZoom)
        animateZoom(target, Offset(size.width / 2f, size.height / 2f), MotionTokens.GeneralDamping)
    }

    /** Acerca ([direction] 1) o aleja (-1) un paso, como con Ctrl y + o -. */
    fun zoomStep(direction: Int) {
        if (!ready) return
        val percent = (zoom * 100f * if (direction > 0) ZoomStepFactor else 1f / ZoomStepFactor).roundToInt()
        zoomTo(percent)
    }

    /** Pone el zoom en [percent] al instante, para seguir al dedo en el deslizador. */
    fun setZoom(percent: Int) {
        if (!ready) return
        stop()
        val before = scale
        zoom = (percent / 100f).coerceIn(minZoom, ViewportMath.MaxZoom)
        offsetX = ViewportMath.zoomOffset(offsetX, size.width / 2f, before, scale)
        offsetY = ViewportMath.zoomOffset(offsetY, size.height / 2f, before, scale)
        clamp()
        zoomChanges++
    }

    /** [targetX] fija el desplazamiento horizontal final; sin él, [around] no se mueve. */
    private fun animateZoom(target: Float, around: Offset, damping: Float, targetX: Float? = null) {
        zoomChanges++
        val fromZoom = zoom
        val fromX = offsetX
        val fromY = offsetY
        val fromScale = scale
        val toScale = ViewportMath.scale(target, density.density)
        val toX = (targetX ?: ViewportMath.zoomOffset(fromX, around.x, fromScale, toScale))
            .coerceIn(rangeX(toScale))
        val toY = ViewportMath.zoomOffset(fromY, around.y, fromScale, toScale).coerceIn(rangeY(toScale))
        val spec = settings.motionSpring<Float>(
            damping = if (settings.bounceActive) damping else 1f,
            visibilityThreshold = 0.001f,
        )
        animate {
            Animatable(0f, 0.001f).animateTo(1f, spec) {
                val t = value
                zoom = fromZoom + (target - fromZoom) * t
                offsetX = fromX + (toX - fromX) * t
                offsetY = fromY + (toY - fromY) * t
            }
        }
        zoomAnimation = animation
    }

    private fun animate(block: suspend () -> Unit) {
        animation?.cancel()
        moving = true
        animation = scope.launch {
            block()
            moving = false
        }
    }

    // --- Desplazamientos pedidos por el editor ---

    /** Avanza sin salirse de los límites. Devuelve false si ya no se puede más. */
    fun scrollBy(delta: Float): Boolean {
        val next = (offsetY + delta).coerceIn(rangeY(scale))
        val moved = next != offsetY
        offsetY = next
        return moved
    }

    /** Desplaza la hoja lo justo para que el cursor quede a la vista. */
    fun reveal(caret: CaretBox) {
        // Un zoom a medias no se interrumpe: la hoja quedaría con una escala cualquiera.
        if (!ready || dragging || zoomAnimation?.isActive == true || jumpAnimation?.isActive == true) return
        if (caret.page >= stack.count) return
        val top = toScreen(caret.page, caret.x, caret.top)
        val bottom = toScreen(caret.page, caret.x, caret.bottom)
        val margin = with(density) { GlassTokens.Editor.RevealMargin.toPx() }
        val side = with(density) { GlassTokens.Editor.RevealSide.toPx() }
        val targetX = ViewportMath.reveal(offsetX, top.x, top.x, size.width.toFloat(), side)
            .coerceIn(rangeX(scale))
        val targetY = ViewportMath.reveal(offsetY, top.y, bottom.y, size.height.toFloat(), margin)
            .coerceIn(rangeY(scale))
        if (targetX == offsetX && targetY == offsetY) return
        scrollTo(targetX, targetY)
    }

    /** Sube la hoja hasta dejar [caret] cerca del borde de arriba, para ir a un título. */
    fun showAtTop(caret: CaretBox) {
        if (!ready || dragging || caret.page >= stack.count) return
        val top = toScreen(caret.page, caret.x, caret.top)
        val margin = with(density) { GlassTokens.Editor.RevealMargin.toPx() }
        val side = with(density) { GlassTokens.Editor.RevealSide.toPx() }
        val targetX = ViewportMath.reveal(offsetX, top.x, top.x, size.width.toFloat(), side)
            .coerceIn(rangeX(scale))
        val targetY = (offsetY + margin - top.y).coerceIn(rangeY(scale))
        scrollTo(targetX, targetY)
        jumpAnimation = animation
    }

    /** Si [caret] se ve en una hoja de [height] píxeles de alto. */
    fun isVisible(caret: CaretBox, height: Int): Boolean {
        if (!ready || caret.page >= stack.count) return false
        val top = toScreen(caret.page, caret.x, caret.top).y
        val bottom = toScreen(caret.page, caret.x, caret.bottom).y
        return bottom > 0f && top < height
    }

    private fun scrollTo(targetX: Float, targetY: Float) {
        stop()
        val fromX = offsetX
        val fromY = offsetY
        val spec = settings.motionSpring<Float>(
            damping = 1f,
            stiffness = MotionTokens.StiffnessMedium,
            visibilityThreshold = 0.001f,
        )
        animate {
            Animatable(0f, 0.001f).animateTo(1f, spec) {
                offsetX = fromX + (targetX - fromX) * value
                offsetY = fromY + (targetY - fromY) * value
            }
        }
    }

    // --- Goma ---

    private fun stretch(raw: Float, range: ClosedFloatingPointRange<Float>, dimension: Float): Float {
        val inside = raw.coerceIn(range)
        if (raw == inside) return raw
        if (!settings.bounceActive) return inside
        return inside + RubberBand.displacement(raw - inside, dimension)
    }

    private fun unstretch(shown: Float, range: ClosedFloatingPointRange<Float>, dimension: Float): Float {
        val inside = shown.coerceIn(range)
        return if (shown == inside) shown else inside + RubberBand.drag(shown - inside, dimension)
    }
}
