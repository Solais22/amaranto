package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.ShapeKind
import com.amaranto.feature.editor.ui.EditorHost

/** Cuánto cambia el ancho o el alto con cada toque: un 10 %. */
private const val SizeStepPercent = 10

/**
 * Pestaña «Figura»: reúne todo lo que se puede cambiar de la figura o imagen seleccionada.
 * Una figura muestra además su forma, relleno, contorno y grosor; ambas, el tamaño, el orden,
 * el ajuste del texto, la posición, el brillo y el giro.
 */
@Composable
internal fun FigureTab(host: EditorHost) {
    val spec = host.observe<ShapeSpec?> { state.selectedPicture?.shape }
    if (spec != null) ShapeFormatSection(host, spec)
    SizeSection(host)
    RotationSection(host)
    OrderSection(host)
    ImageToolsSection(host)
    RibbonSection("Accesibilidad") {
        RibbonList {
            RibbonPill(
                "Texto alternativo",
                onClick = { host.ui.dialog = com.amaranto.feature.editor.ui.EditorDialog.ALT_TEXT },
                description = "Describir la imagen o figura para lectores de pantalla",
                icon = AmarantoIcons.AltText,
            )
        }
    }
}

@Composable
private fun ShapeFormatSection(host: EditorHost, spec: ShapeSpec) {
    RibbonSection("Forma") {
        RibbonList {
            RibbonPill(
                "Cambiar de forma",
                icon = AmarantoIcons.ShapeStar,
                onClick = { host.ui.openShapeChange() },
                description = "Cambiar a otra forma de la galería sin perder el tamaño ni el color",
            )
            RibbonPill(
                "Degradado y texto",
                icon = AmarantoIcons.Swatch,
                onClick = { host.ui.dialog = com.amaranto.feature.editor.ui.EditorDialog.SHAPE_STYLE },
                description = "Degradados, contorno con guiones o puntos, sombra y texto dentro de la forma",
            )
            RibbonPill(
                "Propiedades",
                icon = AmarantoIcons.Ruler,
                onClick = { host.ui.dialog = com.amaranto.feature.editor.ui.EditorDialog.SHAPE_PROPERTIES },
                description = "Ver lo que mide la forma (diámetro, perímetro, área) y darle un tamaño exacto en centímetros",
            )
        }
        RibbonList {
            RibbonPill(
                "Contorno",
                icon = AmarantoIcons.StrokeColor,
                iconTint = if (spec.strokeWidth > 0) Color(spec.stroke) else null,
                onClick = { host.ui.ribbon.show(RibbonPage.SHAPE_STROKE) },
                description = "Color del contorno de la figura",
            )
            RibbonPill(
                "Relleno",
                icon = AmarantoIcons.Swatch,
                iconTint = spec.fill?.let { Color(it) },
                onClick = { host.ui.ribbon.show(RibbonPage.SHAPE_FILL) },
                description = "Color de relleno de la figura; un color propio puede ser translúcido",
            )
            RibbonPill(
                "Sin relleno",
                icon = AmarantoIcons.LineNone,
                onClick = { host.restyle(spec.copy(fill = null)) },
                selected = spec.fill == null,
                description = "Dejar la figura transparente por dentro",
            )
            RibbonPill(
                "Sin contorno",
                icon = AmarantoIcons.BoxPlain,
                onClick = { host.restyle(spec.copy(strokeWidth = 0)) },
                selected = spec.strokeWidth == 0,
                description = "Quitar la línea alrededor de la figura",
            )
        }
        RibbonRow {
            Stepper(
                name = "grosor del contorno",
                value = "${spec.strokeWidth / 2}",
                onLess = { host.restyle(spec.copy(strokeWidth = maxOf(0, spec.strokeWidth - 4))) },
                onMore = { host.restyle(spec.copy(strokeWidth = minOf(ShapeSpec.MaxStroke, spec.strokeWidth + 4))) },
            )
        }
    }
}

/** Giro libre de 15° en 15° y vuelta a la posición original. */
@Composable
private fun RotationSection(host: EditorHost) {
    val degrees = host.observe<Int?> { state.selectedPicture?.rotationDegrees } ?: return
    RibbonSection("Giro") {
        RibbonRow {
            Stepper(
                name = "giro",
                value = "$degrees°",
                onLess = { host.run("imagen.girar", CommandArgs.Number(-RotationStep)) },
                onMore = { host.run("imagen.girar", CommandArgs.Number(RotationStep)) },
            )
            RibbonPill(
                "Sin giro",
                onClick = { host.run("imagen.girar", CommandArgs.Number(-degrees)) },
                enabled = degrees != 0,
                description = "Devolver el objeto a su posición original",
                icon = AmarantoIcons.RotateReset,
            )
        }
    }
}

/** Grados que gira cada toque del giro libre. */
private const val RotationStep = 15

/** Ancho y alto por separado, de 10 % en 10 %, y tamaño proporcional o al ancho de la hoja. */
@Composable
private fun SizeSection(host: EditorHost) {
    val size = host.observe<Pair<Int, Int>?> { state.selectedPicture?.let { it.width to it.height } } ?: return
    val isPhoto = host.observe { state.selectedPicture?.shape == null }
    RibbonSection("Tamaño") {
        RibbonRow {
            Stepper(
                name = "ancho",
                value = "${size.first}",
                onLess = { resize(host, -SizeStepPercent, 0) },
                onMore = { resize(host, SizeStepPercent, 0) },
            )
            Stepper(
                name = "alto",
                value = "${size.second}",
                onLess = { resize(host, 0, -SizeStepPercent) },
                onMore = { resize(host, 0, SizeStepPercent) },
            )
        }
        if (isPhoto) {
            val cropping = host.context.ui.cropMode
            RibbonList {
                RibbonPill(
                    "Recortar",
                    icon = AmarantoIcons.CropTool,
                    onClick = { host.context.ui.cropMode = !cropping },
                    selected = cropping,
                    description = "Con el recorte activo, arrastrar un lado de la foto la recorta; sin él, la estira",
                )
                RibbonPill(
                    "Medidas en centímetros",
                    icon = AmarantoIcons.Ruler,
                    onClick = { host.ui.dialog = com.amaranto.feature.editor.ui.EditorDialog.IMAGE_SIZE },
                    description = "Recortar por centímetros, a una proporción o dar un tamaño exacto",
                )
            }
        }
    }
}

private fun resize(host: EditorHost, widthPercent: Int, heightPercent: Int) {
    val image: Image = host.session.state.selectedPicture ?: return
    val width = image.width + image.width * widthPercent / 100
    val height = image.height + image.height * heightPercent / 100
    host.run("imagen.deformar", CommandArgs.ImageShape(width, height, image.crop))
}

@Composable
private fun OrderSection(host: EditorHost) {
    RibbonSection("Orden") {
        RibbonList {
            RibbonPill(
                "Traer al frente",
                icon = AmarantoIcons.BringFront,
                onClick = { host.run("imagen.alFrente") },
                description = "Poner la figura delante del texto",
            )
            RibbonPill(
                "Enviar atrás",
                icon = AmarantoIcons.SendBack,
                onClick = { host.run("imagen.alFondo") },
                description = "Poner la figura detrás del texto",
            )
        }
        RibbonList {
            RibbonPill(
                "Subir una capa",
                icon = AmarantoIcons.Forward,
                onClick = { host.run("imagen.capaArriba") },
                description = "Poner el objeto encima de otros objetos sueltos",
            )
            RibbonPill(
                "Bajar una capa",
                icon = AmarantoIcons.Backward,
                onClick = { host.run("imagen.capaAbajo") },
                description = "Poner el objeto debajo de otros objetos sueltos",
            )
        }
    }
}

internal fun shapeIcon(kind: ShapeKind) = when (kind) {
    ShapeKind.RECTANGLE -> AmarantoIcons.ShapeRectangle
    ShapeKind.CIRCLE, ShapeKind.OVAL -> AmarantoIcons.ShapeOval
    ShapeKind.TRIANGLE -> AmarantoIcons.ShapeTriangle
    ShapeKind.LINE -> AmarantoIcons.ShapeLine
    ShapeKind.ARROW -> AmarantoIcons.ShapeArrow
    else -> AmarantoIcons.ShapeStar
}
