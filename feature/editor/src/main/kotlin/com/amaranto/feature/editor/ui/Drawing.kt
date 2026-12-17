package com.amaranto.feature.editor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.feature.editor.canvas.ViewportState
import com.amaranto.feature.editor.ui.ribbon.RibbonPill
import com.amaranto.feature.editor.ui.ribbon.RibbonRow
import com.amaranto.feature.editor.ui.ribbon.RibbonSection
import kotlin.math.hypot

enum class InkTool(val label: String) {
    PEN("Pluma"), MARKER("Marcatextos"), LINE("Línea recta"), ERASER("Borrador"), MOVE("Mover hoja")
}

/** Un punto del trazo, en unidades de maquetación desde la esquina de su página. */
data class InkPoint(val x: Float, val y: Float)

data class InkStroke(val page: Int, val points: List<InkPoint>, val color: Int, val width: Float, val alpha: Float) {
    /** Si algún tramo del trazo pasa a menos de [reach] del punto. */
    fun touches(x: Float, y: Float, reach: Float): Boolean {
        val limit = reach + width / 2f
        if (points.size == 1) return hypot(points[0].x - x, points[0].y - y) <= limit
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val length = dx * dx + dy * dy
            val t = if (length == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / length).coerceIn(0f, 1f)
            if (hypot(a.x + t * dx - x, a.y + t * dy - y) <= limit) return true
        }
        return false
    }
}

private val InkColors = listOf(
    0xFF1B1B1F, 0xFF8E2A4A, 0xFFD32F2F, 0xFFF57C00, 0xFFFBC02D, 0xFF388E3C, 0xFF1976D2, 0xFF7B1FA2,
).map { it.toInt() }

private val InkWidths = listOf("Fino" to 4f, "Medio" to 10f, "Grueso" to 20f)

private const val MarkerFactor = 4f
private const val MarkerAlpha = 0.35f
private const val EraserReach = 18f

/** Lo que se está dibujando antes de ponerlo en el documento. */
@Stable
class DrawState {
    var tool by mutableStateOf(InkTool.PEN)
    var color by mutableStateOf(InkColors.first())
    var markerColor by mutableStateOf(0xFFFBC02D.toInt())
    var width by mutableStateOf(InkWidths[1].second)
    var strokes by mutableStateOf<List<InkStroke>>(emptyList())
        private set
    var current by mutableStateOf<InkStroke?>(null)
    var saving by mutableStateOf(false)
    private var past by mutableStateOf<List<List<InkStroke>>>(emptyList())
    private var future by mutableStateOf<List<List<InkStroke>>>(emptyList())

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun remember() {
        past = past + listOf(strokes)
        future = emptyList()
    }

    fun add(stroke: InkStroke) {
        remember()
        strokes = strokes + stroke
    }

    fun erase(page: Int, x: Float, y: Float, reach: Float, first: Boolean): Boolean {
        val left = strokes.filterNot { it.page == page && it.touches(x, y, reach) }
        if (left.size == strokes.size) return false
        if (first) remember()
        strokes = left
        return true
    }

    fun undo() {
        val previous = past.lastOrNull() ?: return
        future = future + listOf(strokes)
        past = past.dropLast(1)
        strokes = previous
    }

    fun redo() {
        val next = future.lastOrNull() ?: return
        past = past + listOf(strokes)
        future = future.dropLast(1)
        strokes = next
    }
}

/** La capa transparente sobre la hoja donde se dibuja con el dedo. */
@Composable
fun DrawLayer(draw: DrawState, viewport: ViewportState) {
    val tool = draw.tool
    val input = if (tool == InkTool.MOVE || draw.saving) {
        Modifier
    } else {
        Modifier.pointerInput(draw, tool) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val start = viewport.toPage(down.position)
                val page = start.page
                var erased = false
                if (tool == InkTool.ERASER) {
                    erased = draw.erase(page, start.x, start.y, EraserReach, first = true)
                } else {
                    val marker = tool == InkTool.MARKER
                    draw.current = InkStroke(
                        page, listOf(InkPoint(start.x, start.y)),
                        if (marker) draw.markerColor else draw.color,
                        if (marker) draw.width * MarkerFactor else draw.width,
                        if (marker) MarkerAlpha else 1f,
                    )
                }
                var cancelled = false
                while (true) {
                    val event = awaitPointerEvent()
                    // Un segundo dedo anula el trazo: casi siempre es un roce.
                    if (event.changes.count { it.pressed } > 1) cancelled = true
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    if (cancelled) continue
                    val at = viewport.toPage(change.position)
                    if (at.page != page) continue
                    if (tool == InkTool.ERASER) {
                        if (draw.erase(page, at.x, at.y, EraserReach, first = !erased)) erased = true
                    } else {
                        val stroke = draw.current ?: break
                        val point = InkPoint(at.x, at.y)
                        draw.current = stroke.copy(
                            points = if (tool == InkTool.LINE) listOf(stroke.points.first(), point) else stroke.points + point,
                        )
                    }
                }
                val done = draw.current
                draw.current = null
                if (!cancelled && done != null) draw.add(done)
            }
        }
    }
    Canvas(Modifier.fillMaxSize().then(input).semantics { contentDescription = "Zona para dibujar" }) {
        for (stroke in draw.strokes + listOfNotNull(draw.current)) {
            val color = Color(stroke.color).copy(alpha = stroke.alpha)
            val width = stroke.width * viewport.scale
            val points = stroke.points.map { viewport.toScreen(stroke.page, it.x, it.y) }
            if (points.size == 1) {
                drawCircle(color, width / 2f, points[0])
            } else {
                val path = Path()
                path.moveTo(points[0].x, points[0].y)
                for (point in points.drop(1)) path.lineTo(point.x, point.y)
                drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

private fun toolIcon(tool: InkTool) = when (tool) {
    InkTool.PEN -> AmarantoIcons.Pen
    InkTool.MARKER -> AmarantoIcons.Highlighter
    InkTool.LINE -> AmarantoIcons.Minus
    InkTool.ERASER -> AmarantoIcons.Eraser
    InkTool.MOVE -> AmarantoIcons.FitContent
}

/** Las herramientas de dibujo, en el lugar de la cinta mientras se dibuja. */
@Composable
fun DrawToolbar(draw: DrawState, onDone: () -> Unit, onCancel: () -> Unit) {
    val palette = LocalGlassPalette.current
    RibbonSection("Dibujar") {
        for (row in InkTool.entries.chunked(3)) {
            RibbonRow {
                for (tool in row) {
                    RibbonPill(tool.label, onClick = { draw.tool = tool }, icon = toolIcon(tool), selected = draw.tool == tool)
                }
            }
        }
        if (draw.tool != InkTool.ERASER && draw.tool != InkTool.MOVE) {
            val marker = draw.tool == InkTool.MARKER
            val chosen = if (marker) draw.markerColor else draw.color
            RibbonRow {
                for (value in InkColors) {
                    Box(
                        Modifier
                            .size(GlassTokens.Size.Icon)
                            .clip(CircleShape)
                            .pressClickable(onClick = { if (marker) draw.markerColor = value else draw.color = value })
                            .semantics { contentDescription = "Color" },
                    ) {
                        Canvas(Modifier.fillMaxSize()) { drawCircle(Color(value)) }
                        if (value == chosen) {
                            Box(Modifier.fillMaxSize().border(GlassTokens.Space.Xxs, palette.content, CircleShape))
                        }
                    }
                }
            }
            RibbonRow {
                for ((label, value) in InkWidths) {
                    RibbonPill(label, onClick = { draw.width = value }, selected = draw.width == value)
                }
            }
        }
        RibbonRow {
            RibbonPill("Deshacer", onClick = draw::undo, icon = AmarantoIcons.Undo, enabled = draw.canUndo)
            RibbonPill("Rehacer", onClick = draw::redo, icon = AmarantoIcons.Redo, enabled = draw.canRedo)
        }
        RibbonRow {
            RibbonPill("Descartar", onClick = onCancel, icon = AmarantoIcons.Close, enabled = !draw.saving)
            RibbonPill(if (draw.saving) "Guardando…" else "Listo", onClick = onDone, icon = AmarantoIcons.Check, enabled = !draw.saving)
        }
    }
}
