package com.amaranto.feature.editor.ui

import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.MotionTokens
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.model.position.Selection
import com.amaranto.feature.editor.LoadState
import com.amaranto.feature.editor.canvas.CanvasContext
import com.amaranto.feature.editor.canvas.ViewportState
import com.amaranto.feature.editor.canvas.documentGestures
import com.amaranto.feature.editor.canvas.mouseWheel
import com.amaranto.feature.editor.canvas.drawDocument
import com.amaranto.feature.editor.input.documentInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile

/**
 * Las hojas del documento a todo el ancho, el indicador de página y los avisos.
 *
 * [layout] es la última paginación y [revision] cambia con cada edición: ambos se leen al
 * dibujar, así que escribir no vuelve a componer la pantalla.
 */
@Composable
fun DocumentSheet(
    context: CanvasContext,
    layout: State<DocumentLayout?>,
    loadState: LoadState,
    revision: () -> Int,
    focusRequester: FocusRequester,
    ui: EditorUiState,
    onSize: (IntSize) -> Unit,
    sheetModifier: Modifier,
    canvasModifier: Modifier,
    modifier: Modifier = Modifier,
    zoomIndicator: Boolean = true,
) {
    val palette = LocalGlassPalette.current
    val haptics = LocalHapticFeedback.current
    var caretOn by remember { mutableStateOf(false) }
    // Solo interesa saber si ya hay algo que mostrar, no cada paginación.
    val paginating by remember(layout) { derivedStateOf { layout.value == null } }

    // Un objeto soltado más allá de la hoja deja su contorno estirado: vuelve con rebote a donde quedó.
    val glassSettings = LocalGlassSettings.current
    val settling by remember(context) { derivedStateOf { context.ui.objectDrag?.released == true } }
    LaunchedEffect(settling) {
        if (!settling) return@LaunchedEffect
        val start = context.ui.objectDrag ?: return@LaunchedEffect
        animate(0f, 1f, animationSpec = glassSettings.motionSpring<Float>()) { progress, _ ->
            val current = context.ui.objectDrag
            if (current != null && current.released) {
                context.ui.objectDrag = current.copy(shown = start.shown + (start.target - start.shown) * progress)
            }
        }
        if (context.ui.objectDrag?.released == true) context.ui.objectDrag = null
    }

    CaretBlink(ui.documentFocused, revision) { caretOn = it }
    RevealCaret(context, layout, revision)
    AutoScroll(context)

    Box(modifier) {
        Box(
            // Sin marco: la hoja usa todo el ancho. El recorte evita que, al desplazarse, las
            // páginas se dibujen encima de las barras.
            modifier = sheetModifier
                .fillMaxSize()
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            // El orden importa: la entrada de texto y las teclas van antes del foco.
            Spacer(
                Modifier
                    .fillMaxSize()
                    .then(canvasModifier)
                    .onSizeChanged(onSize)
                    .focusRequester(focusRequester)
                    .documentInput(context.input) { ui.documentFocused = it }
                    .onKeyEvent { context.input.handleKey(it.nativeKeyEvent) }
                    .focusable()
                    // La lupa no existe antes de Android 9: allí no hace nada.
                    .magnifier(
                        sourceCenter = { context.ui.magnifier },
                        magnifierCenter = {
                            val at = context.ui.magnifier
                            if (at.isSpecified) {
                                at - Offset(0f, GlassTokens.Editor.MagnifierLift.toPx())
                            } else {
                                Offset.Unspecified
                            }
                        },
                        zoom = GlassTokens.Editor.MagnifierZoom,
                        size = DpSize(GlassTokens.Editor.MagnifierWidth, GlassTokens.Editor.MagnifierHeight),
                        cornerRadius = GlassTokens.Editor.MagnifierHeight / 2,
                        elevation = GlassTokens.Editor.MagnifierElevation,
                    )
                    .pointerInput(context) {
                        documentGestures(context) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    // Sobre la hoja, el puntero del ratón es el de texto.
                    .pointerHoverIcon(PointerIcon.Text)
                    // La rueda del ratón: desplaza, y con Ctrl hace zoom.
                    .pointerInput(context) { mouseWheel(context) }
                    .semantics { contentDescription = "Hoja del documento" }
                    .drawBehind {
                        revision()
                        val current = layout.value ?: return@drawBehind
                        drawDocument(context, current, palette.accent, caretOn)
                    },
            )
            ui.draw?.let { DrawLayer(it, context.viewport) }
            val message = when {
                loadState == LoadState.MISSING -> "Este documento ya no existe"
                loadState == LoadState.UNREADABLE ->
                    "No se pudo leer este documento. Su archivo está dañado o incompleto y no se ha modificado."
                paginating -> "Abriendo…"
                else -> null
            }
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.content,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(GlassTokens.Space.L)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (zoomIndicator) ZoomIndicator(context.viewport)
            Notice(ui.notice)
        }
        PageIndicator(context, Modifier.align(Alignment.BottomEnd))
    }
}

/** El cursor parpadea mientras la hoja tiene el foco y se queda fijo justo tras cada cambio. */
@Composable
private fun CaretBlink(focused: Boolean, revision: () -> Int, show: (Boolean) -> Unit) {
    LaunchedEffect(focused) {
        if (!focused) {
            show(false)
            return@LaunchedEffect
        }
        snapshotFlow { revision() }.collectLatest {
            while (true) {
                show(true)
                delay(MotionTokens.CaretBlinkMillis.toLong())
                show(false)
                delay(MotionTokens.CaretBlinkMillis.toLong())
            }
        }
    }
}

/** Lo que, al cambiar, puede dejar el cursor fuera de la vista. */
private data class CaretSurroundings(
    val selection: Selection,
    val layout: DocumentLayout?,
    val pages: Int,
    val contentHeight: Float,
    val viewHeight: Int,
)

/**
 * Mantiene el cursor a la vista cuando se mueve, cuando cambia el texto o cuando el teclado
 * le quita sitio a la hoja. Si la hoja gana sitio no se mueve: quien se había desplazado
 * para leer sigue donde estaba.
 */
@Composable
private fun RevealCaret(context: CanvasContext, layout: State<DocumentLayout?>, revision: () -> Int) {
    LaunchedEffect(context) {
        var previous: CaretSurroundings? = null
        snapshotFlow {
            revision()
            // Las páginas colocadas y el alto cambian después de paginar: también cuentan.
            CaretSurroundings(
                context.session.state.selection,
                layout.value,
                context.viewport.stack.count,
                context.viewport.stack.height,
                context.viewport.size.height,
            )
        }.collect { now ->
            val before = previous
            previous = now
            val onlyGrew = before != null && now.viewHeight >= before.viewHeight &&
                now.copy(viewHeight = before.viewHeight) == before
            val current = now.layout
            if (onlyGrew || current == null) return@collect
            // Mientras un dedo arrastra, la hoja la mueve el arrastre.
            if (context.ui.drag != null || context.ui.tableDrag != null || context.ui.magnifier.isSpecified) {
                return@collect
            }
            val caret = current.caret(now.selection.focus) ?: return@collect
            // Abrir las herramientas encoge la hoja: quien estaba leyendo en otro sitio
            // no vuelve de golpe al cursor.
            val onlyShrunk = before != null && now.viewHeight < before.viewHeight &&
                now.copy(viewHeight = before.viewHeight) == before
            if (onlyShrunk && !context.viewport.isVisible(caret, before.viewHeight)) return@collect
            context.viewport.reveal(caret)
        }
    }
}

/** Arrastrar un asa hasta el borde desplaza la hoja y sigue seleccionando. */
@Composable
private fun AutoScroll(context: CanvasContext) {
    val density = LocalDensity.current
    val drag = context.ui.drag
    LaunchedEffect(drag, density) {
        if (drag == null) return@LaunchedEffect
        val edge = with(density) { GlassTokens.Editor.AutoScrollEdge.toPx() }
        val step = with(density) { GlassTokens.Editor.AutoScrollStep.toPx() }
        while (true) {
            withFrameNanos { }
            if (!drag.moved) continue
            val y = drag.pointer.y
            val height = context.viewport.size.height
            // Cuanto más cerca del borde (o más allá), más rápido.
            val push = when {
                y < edge -> (edge - y) / edge
                y > height - edge -> (height - edge - y) / edge
                else -> 0f
            }
            if (push != 0f && context.viewport.scrollBy(push.coerceIn(-1f, 1f) * step)) {
                context.applyDrag(drag)
            }
        }
    }
}

@Composable
private fun PageIndicator(context: CanvasContext, modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    val label by remember(context) {
        derivedStateOf {
            val viewport = context.viewport
            if (viewport.ready) "Pág. ${viewport.currentPage() + 1} / ${viewport.stack.count}" else null
        }
    }
    val text = label ?: return
    val settings = LocalGlassSettings.current
    var shown by remember { mutableStateOf(true) }
    // Aparece al desplazarse y se retira poco después, para no tapar el texto.
    LaunchedEffect(context) {
        snapshotFlow { context.viewport.offsetY }.collectLatest {
            shown = true
            delay(MotionTokens.ZoomIndicatorMillis.toLong())
            shown = false
        }
    }
    AnimatedVisibility(
        visible = shown,
        modifier = modifier,
        enter = fadeIn(settings.fadeSpec()),
        exit = fadeOut(settings.fadeSpec()),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = palette.onAccent,
            modifier = Modifier
                .padding(end = GlassTokens.Space.M, bottom = GlassTokens.Space.S)
                .glass(CircleShape, GlassElevation.Card, tint = palette.accent)
                .padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.Xs),
        )
    }
}

/**
 * El porcentaje de zoom: aparece al pellizcar o al pedir otro zoom y se retira solo un poco
 * después. Al tocarlo alterna entre la página completa y el texto a todo el ancho.
 */
@Composable
private fun ZoomIndicator(viewport: ViewportState, modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    val settings = LocalGlassSettings.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(viewport) {
        val atStart = viewport.zoomChanges
        snapshotFlow { viewport.pinching to viewport.zoomChanges }
            // Al abrir el documento no ha cambiado nada todavía.
            .dropWhile { (pinching, changes) -> !pinching && changes == atStart }
            .collectLatest { (pinching, _) ->
                shown = true
                if (!pinching) {
                    delay(MotionTokens.ZoomIndicatorMillis.toLong())
                    shown = false
                }
            }
    }
    AnimatedVisibility(
        visible = shown,
        modifier = modifier,
        enter = fadeIn(settings.fadeSpec()),
        exit = fadeOut(settings.fadeSpec()),
    ) {
        val percent by remember(viewport) { derivedStateOf { viewport.zoomPercent } }
        Box(
            modifier = Modifier
                .shapedPressClickable(
                    CircleShape,
                    onClick = viewport::toggleZoom,
                    onClickLabel = "Alternar entre la página completa y el texto a todo el ancho",
                )
                .sizeIn(minWidth = GlassTokens.Size.Touch, minHeight = GlassTokens.Size.Touch)
                .padding(top = GlassTokens.Space.S),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                text = "$percent %",
                style = MaterialTheme.typography.labelLarge,
                color = palette.content,
                modifier = Modifier
                    .glass(
                        shape = CircleShape,
                        elevation = GlassElevation.Card,
                        tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
                    )
                    .padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.Xs),
            )
        }
    }
}

/** Mensaje breve sobre la hoja. */
@Composable
private fun Notice(message: String?, modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    val settings = LocalGlassSettings.current
    // Se recuerda el último texto para que siga visible mientras se desvanece.
    var last by remember { mutableStateOf("") }
    if (message != null) last = message
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier.padding(GlassTokens.Space.M),
        enter = fadeIn(settings.fadeSpec()),
        exit = fadeOut(settings.fadeSpec()),
    ) {
        Text(
            text = last,
            style = MaterialTheme.typography.labelLarge,
            color = palette.content,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .glass(
                    shape = CircleShape,
                    elevation = GlassElevation.Card,
                    tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
                )
                .padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.S)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
