package com.amaranto.feature.editor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.ImageMeasures
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeCategory
import com.amaranto.core.model.block.ShapeGeometry
import com.amaranto.core.model.block.ShapeKind
import com.amaranto.core.model.block.ShapeMeasures
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.page.Measures
import com.amaranto.feature.editor.ui.ribbon.RibbonPage
import com.amaranto.feature.editor.ui.ribbon.RibbonTab

/** Cuántas formas caben en cada fila de la galería. */
private const val GalleryColumns = 5

/** Anchos con que se puede insertar una forma, en centímetros; null es su tamaño normal. */
private val InsertWidths = listOf<Double?>(null, 1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)

/** Medidas rápidas, en centímetros, para una forma ya puesta. */
private val QuickSizes = listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)

/** La forma de [kind] dibujada pequeña, con su contorno y un relleno suave. */
@Composable
fun ShapePreview(kind: ShapeKind, color: Color, modifier: Modifier = Modifier) {
    val ratio = (kind.form.widthCm / kind.form.heightCm).toFloat()
    Canvas(modifier) {
        val margin = size.minDimension * PreviewMargin
        val room = androidx.compose.ui.geometry.Size(size.width - 2 * margin, size.height - 2 * margin)
        // La forma conserva sus proporciones de nacimiento dentro de la celda.
        val width = if (ratio >= room.width / room.height) room.width else room.height * ratio
        val height = width / ratio
        val left = (size.width - width) / 2f
        val top = (size.height - height) / 2f
        val paths = ShapeGeometry.outline(kind, width, height, head = minOf(width, height) * PreviewHead)
        val body = Path().apply { fillType = PathFillType.EvenOdd }
        fun add(target: Path, points: List<com.amaranto.core.model.block.ShapePoint>, closed: Boolean) {
            points.forEachIndexed { index, p ->
                if (index == 0) target.moveTo(left + p.x, top + p.y) else target.lineTo(left + p.x, top + p.y)
            }
            if (closed) target.close()
        }
        for (path in paths) if (path.isBody) add(body, path.points, true)
        val line = Stroke(GlassTokens.Stroke.IconBold.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (!kind.isLine) drawPath(body, color.copy(alpha = GlassTokens.Alpha.SelectedGlow))
        drawPath(body, color, style = line)
        for (path in paths) {
            if (path.isBody) continue
            drawPath(Path().also { add(it, path.points, path.closed) }, color, style = line)
        }
    }
}

private const val PreviewMargin = 0.12f
private const val PreviewHead = 0.25f

/**
 * La galería de formas, por grupos y con la forma dibujada en cada casilla. Sirve para insertar una
 * nueva (con el ancho que se elija) o, si se abrió desde una forma puesta, para cambiarla por otra
 * sin tocar su tamaño.
 */
@Composable
fun ShapeGallerySheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    val selected = host.observe<ShapeSpec?> { state.selectedPicture?.shape }
    val changing = ui.shapeGalleryChanges && selected != null
    val spec = if (changing) selected!! else ui.shapeDefaults
    val palette = LocalGlassPalette.current
    GlassSheet(
        visible = ui.dialog == EditorDialog.SHAPES,
        title = if (changing) "Cambiar de forma" else "Formas",
        onDismiss = dismiss,
    ) {
        if (!changing) {
            SheetNote("Ancho al insertar (el diámetro, en un círculo)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            ) {
                for (width in InsertWidths.take(InsertWidths.size / 2 + 1)) {
                    GlassChip(widthLabel(width), selected = ui.shapeInsertCm == width, onClick = { ui.shapeInsertCm = width })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            ) {
                for (width in InsertWidths.drop(InsertWidths.size / 2 + 1)) {
                    GlassChip(widthLabel(width), selected = ui.shapeInsertCm == width, onClick = { ui.shapeInsertCm = width })
                }
            }
        } else {
            SheetNote("La forma cambia y conserva su tamaño y su color")
        }
        for (category in ShapeCategory.entries) {
            SheetNote(category.label)
            for (row in ShapeKind.inCategory(category).chunked(GalleryColumns)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = GlassTokens.Space.S),
                    horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
                ) {
                    for (kind in row) {
                        val chosen = changing && spec.kind == kind.name
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(GlassTokens.Radius.GroupInner))
                                .then(
                                    if (chosen) {
                                        Modifier.border(BorderStroke(GlassTokens.Stroke.SwatchRing, palette.accent), RoundedCornerShape(GlassTokens.Radius.GroupInner))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(onClickLabel = if (changing) "Cambiar a ${kind.label.lowercase()}" else "Insertar ${kind.label.lowercase()}") {
                                    if (changing) {
                                        ui.restyleShape(spec.copy(kind = kind.name))
                                    } else {
                                        ui.insertShape(spec.copy(kind = kind.name), ui.shapeInsertCm)
                                    }
                                    dismiss()
                                }
                                .semantics { contentDescription = kind.label },
                        ) {
                            ShapePreview(kind, palette.content, Modifier.matchParentSize().padding(GlassTokens.Space.Xs))
                        }
                    }
                    // Las filas cortas se completan para que las casillas tengan el mismo ancho.
                    repeat(GalleryColumns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun widthLabel(width: Double?) = if (width == null) "Normal" else "${ShapeMeasures.text(width)} cm"

/**
 * Las propiedades de la forma seleccionada: qué mide en la vida real (diámetro y circunferencia
 * en un círculo, perímetro y área en las demás), y campos para darle un tamaño exacto en
 * centímetros, con o sin mantener las proporciones.
 */
@Composable
fun ShapePropertiesSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.SHAPE_PROPERTIES,
        title = "Propiedades de la forma",
        onDismiss = dismiss,
    ) {
        val image: Image? = host.session.state.selectedPicture
        val spec = image?.shape
        if (image == null || spec == null) {
            SheetNote("Selecciona una forma")
            return@GlassSheet
        }
        val kind = ShapeKind.named(spec.kind)
        var error by remember { mutableStateOf<String?>(null) }
        var keepRatio by remember { mutableStateOf(true) }
        val single = kind == ShapeKind.CIRCLE || kind == ShapeKind.SQUARE || kind == ShapeKind.FLOW_CONNECTOR

        SheetNote(kind.label)
        for (line in ShapeMeasures.describe(kind, image.width, image.height)) {
            SheetNote("${line.label}: ${line.value}")
        }
        if (image.rotationDegrees != 0) SheetNote("Girada ${image.rotationDegrees}°")

        val apply = { width: Int, height: Int ->
            val shape = ImageMeasures.resize(image, width, height)
            if (shape == null) {
                error = "Esa medida es demasiado pequeña"
            } else {
                error = null
                host.run("imagen.deformar", shape)
            }
        }

        // Los campos se vuelven a crear cuando la forma cambia de medida, para que muestren lo nuevo.
        val width = remember(image.width, image.height) { field(image.width) }
        val height = remember(image.width, image.height) { field(image.height) }
        if (single) {
            SheetNote(if (kind == ShapeKind.SQUARE) "Lado (cm)" else "Diámetro (cm)")
            GlassTextField(width, if (kind == ShapeKind.SQUARE) "Lado" else "Diámetro", keyboardType = KeyboardType.Decimal)
            SheetAction(AmarantoIcons.Check, "Poner esta medida", {
                val side = width.twips(image.width)
                if (side == null) error = BadNumber else apply(side, side)
            })
        } else {
            SheetNote("Tamaño exacto (cm)")
            MeasureRow("Ancho", width, "Alto", height)
            GlassChip(
                label = if (keepRatio) "Mantener proporciones: sí" else "Mantener proporciones: no",
                selected = keepRatio,
                onClick = { keepRatio = !keepRatio },
            )
            SheetAction(AmarantoIcons.Check, "Poner este tamaño", {
                val w = width.twips(image.width)
                val h = height.twips(image.height)
                if (w == null || h == null) {
                    error = BadNumber
                } else if (keepRatio && w != image.width && h == image.height) {
                    apply(w, maxOf(1, (w.toLong() * image.height / image.width).toInt()))
                } else if (keepRatio && h != image.height && w == image.width) {
                    apply(maxOf(1, (h.toLong() * image.width / image.height).toInt()), h)
                } else {
                    apply(w, h)
                }
            })
            if (kind == ShapeKind.OVAL || kind == ShapeKind.RECTANGLE) {
                SheetAction(AmarantoIcons.Check, if (kind == ShapeKind.OVAL) "Hacerlo círculo (igualar alto al ancho)" else "Hacerlo cuadrado (igualar alto al ancho)", {
                    apply(image.width, image.width)
                })
            }
        }

        SheetNote(if (single) "Medidas rápidas" else "Ancho rápido, con sus proporciones")
        for (group in QuickSizes.chunked(QuickSizes.size / 2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                for (cm in group) {
                    GlassChip("${ShapeMeasures.text(cm)} cm", selected = false, onClick = {
                        val w = Measures.twipsFromCm(cm)
                        val h = if (single || !keepRatio) w else maxOf(1, (w.toLong() * image.height / image.width).toInt())
                        apply(w, if (single) w else h)
                    })
                }
            }
        }

        SheetAction(AmarantoIcons.Edit, "Cambiar de forma", { ui.openShapeChange() })
        SheetAction(AmarantoIcons.Swatch, "Degradado, sombra y texto", { ui.dialog = EditorDialog.SHAPE_STYLE })
        SheetAction(AmarantoIcons.Swatch, "Contorno y relleno", {
            dismiss()
            ui.ribbon.open(RibbonTab.FIGURE, onPage = RibbonPage.SHAPE_STROKE)
        })
        SheetAction(AmarantoIcons.RotateReset, "Girar 90°", { host.run("imagen.girar", CommandArgs.Number(90)) })
        SheetError(error)
    }
}
