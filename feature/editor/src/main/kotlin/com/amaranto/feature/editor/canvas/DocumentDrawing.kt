package com.amaranto.feature.editor.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.layout.BreakFragment
import com.amaranto.core.layout.CellFragment
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.ImageFragment
import com.amaranto.core.layout.LayoutPoint
import com.amaranto.core.layout.LayoutRect
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.layout.PageLayout
import com.amaranto.core.layout.TableGrip
import com.amaranto.core.layout.TextFragment
import com.amaranto.core.layout.TextRole
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import kotlin.math.min
import com.amaranto.core.layout.ImageGeometry
import com.amaranto.feature.editor.media.ImageStore
import com.amaranto.feature.editor.media.drawImageFragment
import com.amaranto.feature.editor.text.AndroidMeasuredParagraph

/** Los grosores de borde de Word van en octavos de punto. */
private const val EighthsPerPoint = 8f

private val LayoutRect.topLeft: Offset get() = Offset(left, top)
private val LayoutRect.size: Size get() = Size(width, height)

/** Dibuja las hojas visibles (y una más a cada lado), la selección, el cursor y las asas. */
fun DrawScope.drawDocument(context: CanvasContext, layout: DocumentLayout, accent: Color, caretOn: Boolean) {
    val viewport = context.viewport
    if (!viewport.ready) return
    val scale = viewport.scale
    val session = context.session
    val selection = session.state.selection
    val composing = session.composingRange
    val last = minOf(viewport.stack.count, layout.pages.size) - 1

    for (index in viewport.visiblePages()) {
        if (index > last) break
        val origin = viewport.toScreen(index, 0f, 0f)
        val selected = if (selection.isCollapsed) {
            emptyList()
        } else {
            layout.selectionRects(index, selection.start, selection.end)
        }
        val underlined = composing?.let { range: DocRange -> layout.selectionRects(index, range.start, range.end) }
            .orEmpty()
        withTransform({
            translate(origin.x, origin.y)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawPage(layout.pages[index], index, scale, accent, context.images, context.ui.imageDrag, context.ui.adjustDrag)
            // Encima del texto y translúcida: así se ve también sobre un texto resaltado.
            for (rect in selected) {
                drawRect(accent.copy(alpha = GlassTokens.Editor.SelectionAlpha), rect.topLeft, rect.size)
            }
            if (context.ui.marks) drawMarks(layout.pages[index], accent)
            if (context.ui.grid) drawSheetGrid(layout.pages[index], scale, context.ui.gridStep)
            if (context.ui.ruler) drawSheetRuler(layout.pages[index], scale)
            drawGrammarWaves(context, layout, index, scale)
            if (context.ui.mode == ViewMode.FOCUS) drawFocusDim(context, layout, index)
            val stroke = GlassTokens.Editor.ComposingStroke.toPx() / scale
            for (rect in underlined) {
                drawLine(
                    GlassTokens.Colors.PaperInk,
                    Offset(rect.left, rect.bottom - stroke),
                    Offset(rect.right, rect.bottom - stroke),
                    strokeWidth = stroke,
                )
            }
        }
    }

    // En «Solo lectura» no hay puntos que arrastrar: ni de tablas ni de imágenes.
    if (!context.ui.viewOnly) {
        drawTableControls(context, accent)
        drawImageControls(context, accent)
    }

    if (selection.isCollapsed && caretOn && !session.editor.cannotEdit) {
        context.caretOnScreen(selection.focus)?.let { (top, bottom) ->
            drawLine(accent, top, bottom, strokeWidth = GlassTokens.Editor.CaretWidth.toPx())
        }
    }
    val radius = GlassTokens.Editor.HandleRadius.toPx()
    for (place in context.handles(radius)) {
        // El trazo une cada asa con su extremo de la selección.
        if (place.handle != Handle.CARET) {
            drawLine(accent, place.caretTop, place.caretBottom, strokeWidth = GlassTokens.Editor.CaretWidth.toPx())
        }
        drawCircle(accent, radius, place.center)
        drawCircle(
            GlassTokens.Colors.Paper,
            radius,
            place.center,
            style = Stroke(GlassTokens.Editor.CaretWidth.toPx()),
        )
    }
}

/** Twips de un centímetro: las líneas de cada centímetro entero se marcan más fuerte. */
private const val CentimeterTwips = 567

/** Marcas de una regla en el borde de arriba y de la izquierda: cada medio cm, más larga cada cm y cada 5. */
/** Ancho mínimo en píxeles de un centímetro para escribirle su número a la regla. */
private const val RulerNumberMinPixels = 26f

private fun DrawScope.drawSheetRuler(page: PageLayout, scale: Float) {
    val width = LayoutUnits.fromTwips(page.setup.width)
    val height = LayoutUnits.fromTwips(page.setup.height)
    val half = LayoutUnits.fromTwips(CentimeterTwips) / 2f
    val stroke = GlassTokens.Editor.GridStroke.toPx() / scale * 1.5f
    val color = GlassTokens.Colors.PaperInk.copy(alpha = 0.55f)
    val unit = LayoutUnits.fromTwips(CentimeterTwips) * 0.3f
    // Los números de cada centímetro solo se escriben si caben con el zoom actual.
    val numbered = LayoutUnits.fromTwips(CentimeterTwips) * scale > RulerNumberMinPixels
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.argb(150, 40, 40, 40)
        textSize = unit * 1.1f
        textAlign = android.graphics.Paint.Align.CENTER
    }
    var index = 1
    while (index * half < maxOf(width, height)) {
        val length = when {
            index % 10 == 0 -> unit * 2.2f
            index % 2 == 0 -> unit * 1.4f
            else -> unit
        }
        val at = index * half
        if (index % 2 == 0 && numbered) {
            val label = (index / 2).toString()
            drawContext.canvas.nativeCanvas.drawText(label, at, length + paint.textSize, paint)
            drawContext.canvas.nativeCanvas.drawText(label, length + paint.textSize * 0.2f, at + paint.textSize * 0.35f, paint)
        }
        if (at < width) drawLine(color, Offset(at, 0f), Offset(at, length), strokeWidth = stroke)
        if (at < height) drawLine(color, Offset(0f, at), Offset(length, at), strokeWidth = stroke)
        index++
    }
}

private fun DrawScope.drawSheetGrid(page: PageLayout, scale: Float, stepTwips: Int) {
    val width = LayoutUnits.fromTwips(page.setup.width)
    val height = LayoutUnits.fromTwips(page.setup.height)
    val step = LayoutUnits.fromTwips(stepTwips)
    val perCentimeter = (CentimeterTwips.toFloat() / stepTwips).let { Math.round(it).coerceAtLeast(1) }
    val strong = GlassTokens.Colors.PaperInk.copy(alpha = GlassTokens.Editor.GridAlpha * 2.2f)
    val stroke = GlassTokens.Editor.GridStroke.toPx() / scale
    val color = GlassTokens.Colors.PaperInk.copy(alpha = GlassTokens.Editor.GridAlpha)
    var index = 1
    var x = step
    while (x < width) {
        val major = index % perCentimeter == 0
        drawLine(if (major) strong else color, Offset(x, 0f), Offset(x, height), strokeWidth = if (major) stroke * 2f else stroke)
        index++
        x = step * index
    }
    index = 1
    var y = step
    while (y < height) {
        val major = index % perCentimeter == 0
        drawLine(if (major) strong else color, Offset(0f, y), Offset(width, y), strokeWidth = if (major) stroke * 2f else stroke)
        index++
        y = step * index
    }
}

/**
 * Subraya en azul, con una línea ondulada, las dudas de gramática de los párrafos que tocan la
 * hoja [page]. Solo cuentan las dudas de un párrafo que no ha cambiado desde que se revisó.
 */
private fun DrawScope.drawGrammarWaves(context: CanvasContext, layout: DocumentLayout, page: Int, scale: Float) {
    val marks = context.grammar
    if (marks.byBlock.isEmpty()) return
    val sheet = layout.pages[page]
    val first = sheet.firstBlock
    val last = sheet.lastBlock
    if (first > last) return
    val document = context.session.state.document
    for (block in first..last) {
        if (marks.byBlock[block] == null) continue
        val paragraph = document.blocks.getOrNull(block) as? Paragraph ?: continue
        for (issue in marks.current(block, paragraph)) {
            val rects = layout.selectionRects(page, DocPosition(block, issue.start), DocPosition(block, issue.end))
            for (rect in rects) drawWave(rect, scale)
        }
    }
}

/**
 * En modo enfoque atenúa toda la hoja menos el párrafo donde está el cursor. Si el cursor está
 * en una tabla o en un objeto, no atenúa nada.
 */
private fun DrawScope.drawFocusDim(context: CanvasContext, layout: DocumentLayout, page: Int) {
    val focus = context.session.state.selection.focus
    if (focus.cell != null) return
    val paragraph = context.session.state.document.blocks.getOrNull(focus.blockIndex) as? Paragraph ?: return
    val lines = layout.selectionRects(page, DocPosition(focus.blockIndex, 0), DocPosition(focus.blockIndex, paragraph.length))
    val sheet = layout.pages[page]
    val clear = Path()
    for (rect in lines) clear.addRect(androidx.compose.ui.geometry.Rect(rect.left, rect.top, rect.right, rect.bottom))
    clipPath(clear, ClipOp.Difference) {
        drawRect(
            GlassTokens.Colors.Paper.copy(alpha = GlassTokens.Editor.FocusDimAlpha),
            Offset.Zero,
            Size(sheet.width, sheet.height),
        )
    }
}

/** Una línea en zigzag suave bajo [rect], con medidas que no cambian al hacer zoom. */
private fun DrawScope.drawWave(rect: LayoutRect, scale: Float) {
    val stroke = GlassTokens.Editor.GrammarStroke.toPx() / scale
    val half = GlassTokens.Editor.GrammarWaveLength.toPx() / scale / 2f
    val amplitude = GlassTokens.Editor.GrammarAmplitude.toPx() / scale
    val baseline = rect.bottom - amplitude - stroke
    val path = Path()
    path.moveTo(rect.left, baseline)
    var x = rect.left
    var up = true
    while (x < rect.right) {
        x = min(x + half, rect.right)
        path.lineTo(x, if (up) baseline - amplitude else baseline + amplitude)
        up = !up
    }
    drawPath(path, GlassTokens.Colors.GrammarWave, style = Stroke(width = stroke))
}

/**
 * Los puntos de la tabla donde está el cursor: sobre cada línea vertical, junto a cada fila y
 * en la esquina. Mientras se arrastra uno, se ve a trazos cómo va a quedar la tabla.
 */
/** Los puntos de la imagen seleccionada, o el contorno de cómo quedaría mientras se arrastra. */
private fun DrawScope.drawImageControls(context: CanvasContext, accent: Color) {
    val viewport = context.viewport
    if (!viewport.ready) return
    val drag = context.ui.imageDrag
    val move = context.ui.objectDrag
    val (page, fragment) = when {
        drag != null -> drag.page to drag.fragment
        move != null -> move.page to move.fragment
        else -> context.selectedImage() ?: return
    }
    if (page !in viewport.visiblePages() || page >= viewport.stack.count) return
    if (move != null) {
        // El contorno acompaña al dedo; el objeto se coloca al soltar.
        val bounds = fragment.bounds
        val corner = viewport.toScreen(page, bounds.left, bounds.top) + move.shown
        val far = viewport.toScreen(page, bounds.right, bounds.bottom) + move.shown
        drawRect(accent, corner, androidx.compose.ui.geometry.Size(far.x - corner.x, far.y - corner.y), style = Stroke(GlassTokens.Editor.CaretWidth.toPx()))
        return
    }
    val radius = GlassTokens.Editor.ImageGripRadius.toPx()
    val stroke = GlassTokens.Editor.CaretWidth.toPx()
    val box = drag?.preview ?: fragment.bounds
    if (drag != null) {
        val corner = viewport.toScreen(page, box.left, box.top)
        val far = viewport.toScreen(page, box.right, box.bottom)
        drawRect(accent, corner, androidx.compose.ui.geometry.Size(far.x - corner.x, far.y - corner.y), style = Stroke(stroke))
        return
    }
    for ((_, point) in ImageGeometry.points(box, cropAllowed = fragment.image.rotationDegrees == 0)) {
        val center = viewport.toScreen(page, point.x, point.y)
        drawCircle(accent, radius, center)
        drawCircle(GlassTokens.Colors.Paper, radius, center, style = Stroke(stroke))
    }
    // El punto amarillo de una figura con esquinas o puntas ajustables.
    val adjusting = context.ui.adjustDrag
    val handle = context.adjustHandleOf(fragment, adjusting?.takeIf { it.page == page }?.value)
    if (handle != null) {
        val center = viewport.toScreen(page, handle.x, handle.y)
        drawCircle(GlassTokens.Colors.ShapeAdjust, radius, center)
        drawCircle(GlassTokens.Colors.Paper, radius, center, style = Stroke(stroke))
    }
}

private fun DrawScope.drawTableControls(context: CanvasContext, accent: Color) {
    val viewport = context.viewport
    val drag = context.ui.tableDrag
    val geometry = drag?.geometry ?: context.activeTable() ?: return
    val offset = viewport.toUnits(GlassTokens.Editor.TableDotOffset.toPx())
    val radius = GlassTokens.Editor.TableDotRadius.toPx()
    for (page in viewport.visiblePages()) {
        if (page >= viewport.stack.count) break
        if (drag != null) {
            // Al mover la tabla no hay guía: la vista previa del documento ya enseña dónde queda.
            if (drag.grip == TableGrip.Move) continue
            drawTableGuide(context, drag, page, accent)
            continue
        }
        for ((grip, point) in geometry.dots(page, offset)) {
            val center = viewport.toScreen(page, point.x, point.y)
            if (grip == TableGrip.Move) {
                drawTableMoveHandle(center, radius, accent)
            } else {
                drawTableDot(center, radius, accent, square = grip == TableGrip.Corner)
            }
        }
    }
}

private fun DrawScope.drawTableGuide(context: CanvasContext, drag: TableDrag, page: Int, accent: Color) {
    val rows = drag.geometry.rowsOn(page)
    if (rows.isEmpty()) return
    val viewport = context.viewport
    val resize = drag.resize
    val lines = rows.runningFold(rows.first().top) { y, box -> y + resize.heights[box.row] }
    val left = resize.edges.first()
    val right = resize.edges.last()
    val stroke = GlassTokens.Editor.TableGuideStroke.toPx()
    val dash = GlassTokens.Editor.TableGuideDash.toPx()
    val effect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))
    fun guide(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
        accent,
        viewport.toScreen(page, x1, y1),
        viewport.toScreen(page, x2, y2),
        strokeWidth = stroke,
        pathEffect = effect,
    )
    for (x in resize.edges) guide(x, lines.first(), x, lines.last())
    for (y in lines) guide(left, y, right, y)

    // El punto que se arrastra acompaña a su línea.
    val offset = viewport.toUnits(GlassTokens.Editor.TableDotOffset.toPx())
    val radius = GlassTokens.Editor.TableDotRadius.toPx() * GlassTokens.Editor.TableDotGrabbed
    val point = when (val grip = drag.grip) {
        is TableGrip.Column -> LayoutPoint(resize.edges[grip.line], lines.first() - offset)
        is TableGrip.Row -> {
            val index = rows.indexOfFirst { it.row == grip.row }
            if (index < 0) return
            LayoutPoint(left - offset, lines[index + 1])
        }
        TableGrip.Move -> return
        TableGrip.Corner -> {
            if (rows.last().row != drag.geometry.table.rows.lastIndex) return
            LayoutPoint(right + offset, lines.last() + offset)
        }
    }
    val center = viewport.toScreen(page, point.x, point.y)
    drawTableDot(center, radius, accent, square = drag.grip == TableGrip.Corner)
}

/** El asa de mover: un cuadro con una cruz. */
private fun DrawScope.drawTableMoveHandle(center: Offset, radius: Float, accent: Color) {
    drawTableDot(center, radius, accent, square = true)
    val arm = radius * 2 / 3
    val stroke = GlassTokens.Editor.TableGuideStroke.toPx()
    drawLine(GlassTokens.Colors.Paper, center - Offset(arm, 0f), center + Offset(arm, 0f), strokeWidth = stroke)
    drawLine(GlassTokens.Colors.Paper, center - Offset(0f, arm), center + Offset(0f, arm), strokeWidth = stroke)
}

private fun DrawScope.drawTableDot(center: Offset, radius: Float, accent: Color, square: Boolean) {
    val edge = Stroke(GlassTokens.Editor.TableGuideStroke.toPx())
    if (square) {
        val corner = Offset(center.x - radius, center.y - radius)
        val size = Size(radius * 2, radius * 2)
        val round = CornerRadius(radius / 2, radius / 2)
        drawRoundRect(accent, corner, size, round)
        drawRoundRect(GlassTokens.Colors.Paper, corner, size, round, style = edge)
    } else {
        drawCircle(accent, radius, center)
        drawCircle(GlassTokens.Colors.Paper, radius, center, style = edge)
    }
}

/** Una hoja en sus propias unidades; [scale] convierte medidas de pantalla a esas unidades. */
private fun DrawScope.drawPage(
    page: PageLayout,
    pageIndex: Int,
    scale: Float,
    accent: Color,
    images: ImageStore,
    resizing: ImageDrag?,
    adjusting: AdjustDrag? = null,
) {
    val corner = GlassTokens.Editor.PageCorner.toPx() / scale
    // La hoja siempre es opaca para que el texto se lea bien.
    drawRoundRect(
        page.setup.color?.let { Color(it) } ?: GlassTokens.Colors.Paper,
        size = Size(page.width, page.height),
        cornerRadius = CornerRadius(corner, corner),
    )
    // El dibujo del papel (rayas, cuadros, puntos) va sobre el color y bajo todo lo demás.
    drawContext.canvas.nativeCanvas.let { com.amaranto.feature.editor.export.PaperPattern.draw(it, page.setup, page.width, page.height) }
    // La marca de agua va detrás del contenido.
    page.setup.watermark?.let { drawWatermark(it, page.width, page.height) }
    for (fragment in page.fragments) {
        when (fragment) {
            is CellFragment -> drawCell(fragment)
            is TextFragment -> drawText(fragment)
            is ImageFragment -> {
                // Una figura se dibuja en vectores: las que vienen de Word no tienen imagen detrás.
                val bitmap = if (fragment.image.shape != null) null else images.bitmap(fragment.image.mediaId)
                if (bitmap != null || fragment.image.shape != null) {
                    // Mientras se arrastra un punto, la imagen o figura se ve ya con su nuevo tamaño.
                    val live = resizing?.takeIf { it.page == pageIndex && it.fragment.position == fragment.position }?.preview
                    // Con el punto amarillo en el dedo, la figura se ve ya con su esquina o punta nueva.
                    val shown = adjusting?.takeIf { it.page == pageIndex && it.fragment.position == fragment.position }
                        ?.let { move ->
                            val spec = fragment.image.shape ?: return@let fragment
                            ImageFragment(fragment.position, fragment.image.copy(shape = spec.copy(adjust = move.value)), fragment.bounds)
                        } ?: fragment
                    drawIntoCanvas { it.nativeCanvas.drawImageFragment(shown, live ?: fragment.bounds, bitmap) }
                } else {
                    // Una imagen que no se pudo leer se muestra como un hueco.
                    val bounds = fragment.bounds
                    drawRect(
                        accent.copy(alpha = GlassTokens.Editor.PlaceholderAlpha),
                        bounds.topLeft,
                        bounds.size,
                    )
                    drawRect(accent, bounds.topLeft, bounds.size, style = Stroke(LayoutUnits.PerPoint.toFloat()))
                }
            }
            is BreakFragment -> {
                val bounds = fragment.bounds
                val middle = (bounds.top + bounds.bottom) / 2
                val dash = LayoutUnits.PerPoint * 3f
                drawLine(
                    accent,
                    Offset(bounds.left, middle),
                    Offset(bounds.right, middle),
                    strokeWidth = LayoutUnits.PerPoint / 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
                )
            }
        }
    }
    if (page.setup.lineNumbers) drawLineNumbers(page)
    page.setup.pageBorder?.let { drawPageBorder(it, page.width, page.height) }
}

/** Texto grande e inclinado en el centro de la hoja, apenas visible. */
private fun DrawScope.drawWatermark(text: String, width: Float, height: Float) {
    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = GlassTokens.Colors.PaperInk.copy(alpha = GlassTokens.Editor.WatermarkAlpha).toArgb()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textAlign = android.graphics.Paint.Align.CENTER
        }
        // Se mide con un tamaño de referencia y se ajusta para que el texto quepa en la hoja.
        val reference = LayoutUnits.PerPoint * 100f
        paint.textSize = reference
        val measured = paint.measureText(text).coerceAtLeast(1f)
        paint.textSize = minOf(
            reference * (width * GlassTokens.Editor.WatermarkWidthFraction) / measured,
            LayoutUnits.PerPoint * GlassTokens.Editor.WatermarkMaxSize,
        )
        val native = canvas.nativeCanvas
        native.save()
        native.rotate(GlassTokens.Editor.WatermarkAngle, width / 2f, height / 2f)
        // La línea base baja un tercio de la letra para que el texto quede centrado en vertical.
        native.drawText(text, width / 2f, height / 2f + paint.textSize / 3f, paint)
        native.restore()
    }
}

/** Las marcas de formato: · espacio, ° espacio de no separación, → tabulador, ↵ salto de línea y ¶ párrafo. */
private fun DrawScope.drawMarks(page: PageLayout, accent: Color) {
    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = accent.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
        }
        for (fragment in page.fragments) {
            if (fragment !is TextFragment) continue
            val points = fragment.text.codePoints().toArray()
            for (line in fragment.firstLine..fragment.lastLine) {
                val metrics = fragment.measured.lines[line]
                val baseline = fragment.paragraphTop + metrics.baseline
                paint.textSize = (metrics.bottom - metrics.top) * 0.6f
                for (offset in metrics.start until minOf(metrics.end, points.size)) {
                    val mark = when (points[offset]) {
                        ' '.code -> "·"
                        0x00A0 -> "°"
                        '\t'.code -> "→"
                        '\n'.code -> "↵"
                        else -> continue
                    }
                    var x = fragment.x + fragment.measured.caretX(line, offset)
                    // Los huecos anchos llevan la marca en el centro; si la línea se parte ahí, al final.
                    if (offset + 1 < metrics.end && points[offset] != '\n'.code) {
                        x = (x + fragment.x + fragment.measured.caretX(line, offset + 1)) / 2f
                    }
                    canvas.nativeCanvas.drawText(mark, x, baseline, paint)
                }
                if (line == fragment.measured.lines.lastIndex) {
                    val end = fragment.x + fragment.measured.caretX(line, points.size)
                    canvas.nativeCanvas.drawText("¶", end + paint.textSize * 0.35f, baseline, paint)
                }
            }
        }
    }
}

/** Numera las líneas del cuerpo en el margen izquierdo; la cuenta empieza en 1 en cada hoja. */
private fun DrawScope.drawLineNumbers(page: PageLayout) {
    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = GlassTokens.Colors.PaperInk.copy(alpha = GlassTokens.Editor.LineNumberAlpha).toArgb()
            textSize = LayoutUnits.PerPoint * GlassTokens.Editor.LineNumberSize
            textAlign = android.graphics.Paint.Align.RIGHT
        }
        val right = LayoutUnits.fromTwips(page.setup.margins.start) - LayoutUnits.PerPoint * GlassTokens.Editor.LineNumberGap
        var number = 0
        for (fragment in page.fragments) {
            if (fragment !is TextFragment || fragment.role != TextRole.BODY) continue
            for (line in fragment.firstLine..fragment.lastLine) {
                number++
                val metrics = fragment.measured.lines[line]
                // El número se apoya en la línea base de la línea que numera.
                canvas.nativeCanvas.drawText(number.toString(), right, fragment.paragraphTop + metrics.baseline, paint)
            }
        }
    }
}

/** Marco de la hoja, a una distancia fija del canto. */
private fun DrawScope.drawPageBorder(border: Border, width: Float, height: Float) {
    if (border.style == BorderStyle.NONE) return
    val inset = LayoutUnits.PerPoint * GlassTokens.Editor.PageBorderInset
    drawRect(
        color = border.color?.let { Color(it) } ?: GlassTokens.Colors.PaperInk,
        topLeft = Offset(inset, inset),
        size = Size(width - inset * 2, height - inset * 2),
        style = Stroke(LayoutUnits.PerPoint * border.widthEighthPoints / 8f),
    )
}

/** Fondo y marco de un párrafo; el marco se abre arriba o abajo si el párrafo sigue en otra página. */
private fun DrawScope.drawParagraphBox(fragment: TextFragment) {
    val pad = LayoutUnits.PerPoint * 2f
    val left = fragment.bounds.left - pad
    val right = fragment.bounds.right + pad
    val top = fragment.bounds.top - (if (fragment.isStart) pad else 0f)
    val bottom = fragment.bounds.bottom + (if (fragment.isEnd) pad else 0f)
    fragment.shading?.let { drawRect(Color(it), Offset(left, top), Size(right - left, bottom - top)) }
    val border = fragment.border ?: return
    if (fragment.isStart && border.has(Border.TOP)) drawBorder(border, Offset(left, top), Offset(right, top))
    if (fragment.isEnd && border.has(Border.BOTTOM)) drawBorder(border.bottom ?: border, Offset(left, bottom), Offset(right, bottom))
    if (border.has(Border.START)) drawBorder(border, Offset(left, top), Offset(left, bottom))
    if (border.has(Border.END)) drawBorder(border, Offset(right, top), Offset(right, bottom))
}

private fun DrawScope.drawText(fragment: TextFragment) {
    val measured = fragment.measured as? AndroidMeasuredParagraph ?: return
    drawParagraphBox(fragment)
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.translate(fragment.x, fragment.paragraphTop)
        measured.draw(native, fragment.firstLine, fragment.lastLine)
        native.restore()
    }
}

private fun DrawScope.drawCell(cell: CellFragment) {
    if (cell.corners.isRound) {
        // Esquina de una tabla redondeada: fondo y bordes siguen la curva.
        drawIntoCanvas { com.amaranto.feature.editor.media.RoundedCell.draw(it.nativeCanvas, cell, GlassTokens.Colors.PaperInk.toArgb()) }
        return
    }
    val bounds = cell.bounds
    cell.shading?.let { drawRect(Color(it), bounds.topLeft, bounds.size) }
    val topRight = Offset(bounds.right, bounds.top)
    val bottomLeft = Offset(bounds.left, bounds.bottom)
    val bottomRight = Offset(bounds.right, bounds.bottom)
    cell.top?.let { drawBorder(it, bounds.topLeft, topRight) }
    cell.bottom?.let { drawBorder(it, bottomLeft, bottomRight) }
    drawBorder(cell.start, bounds.topLeft, bottomLeft)
    drawBorder(cell.end, topRight, bottomRight)
}

private fun DrawScope.drawBorder(border: Border, from: Offset, to: Offset) {
    if (border.style == BorderStyle.NONE) return
    val width = border.widthEighthPoints * LayoutUnits.PerPoint / EighthsPerPoint
    val dash = LayoutUnits.PerPoint * 3f
    drawLine(
        color = border.color?.let { Color(it) } ?: GlassTokens.Colors.PaperInk,
        start = from,
        end = to,
        strokeWidth = width,
        pathEffect = if (border.style == BorderStyle.DASHED) {
            PathEffect.dashPathEffect(floatArrayOf(dash, dash))
        } else {
            null
        },
    )
}
