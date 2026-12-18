package com.amaranto.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.feature.editor.media.PageFinder
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.ImageMeasures
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.page.Measures

/** Proporciones que se ofrecen para recortar el centro de una foto. */
private val Ratios = listOf("1:1" to (1 to 1), "4:3" to (4 to 3), "3:4" to (3 to 4), "16:9" to (16 to 9), "3:2" to (3 to 2))

/** Tamaños de foto impresa, en centímetros: ancho por alto. */
private val PrintSizes = listOf(
    "10×15" to (10.0 to 15.0),
    "13×18" to (13.0 to 18.0),
    "9×13" to (9.0 to 13.0),
    "Carné 2,5×3" to (2.5 to 3.0),
)

private const val NoFit = "Esa medida no cabe en la imagen"

/** Medir, recortar por centímetros y dar un tamaño exacto a la imagen seleccionada. */
@Composable
fun ImageSizeSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.IMAGE_SIZE,
        title = "Medidas de la imagen (cm)",
        onDismiss = dismiss,
    ) {
        val image: Image? = host.session.state.selectedPicture
        if (image == null) {
            SheetNote("Selecciona una imagen")
            return@GlassSheet
        }
        var error by remember { mutableStateOf<String?>(null) }
        val apply = { shape: CommandArgs.ImageShape? ->
            if (shape == null) {
                error = NoFit
            } else {
                host.run("imagen.deformar", shape)
                dismiss()
            }
        }
        if (image.shape != null) SheetNote("Las figuras no se recortan: se estiran")
        SheetNote("Ahora mide ${Measures.cmText(image.width)} × ${Measures.cmText(image.height)} cm")

        val width = remember { field(image.width) }
        val height = remember { field(image.height) }
        MeasureRow("Ancho", width, "Alto", height)
        SheetAction(AmarantoIcons.Check, "Poner este tamaño", {
            val w = width.twips(image.width)
            val h = height.twips(image.height)
            if (w == null || h == null) error = BadNumber else apply(ImageMeasures.resize(image, w, h))
        })

        SheetNote("Ajustar al ancho")
        val setup = host.session.state.pageSetup
        val textWidth = setup.size.width - setup.margins.start - setup.margins.end
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            for ((label, parts) in listOf("Todo el texto" to 1, "Mitad" to 2, "Un tercio" to 3)) {
                GlassChip(label, selected = false, onClick = { apply(ImageMeasures.fitWidth(image, textWidth / parts)) })
            }
        }

        SheetNote("Tamaño de foto impresa (recorta el centro)")
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            for ((label, size) in PrintSizes) {
                GlassChip(label, selected = false, onClick = {
                    apply(ImageMeasures.fill(image, Measures.twipsFromCm(size.first), Measures.twipsFromCm(size.second)))
                })
            }
        }

        SheetNote("Ángulo de giro (grados)")
        val angle = remember { TextFieldState("${image.rotationDegrees}") }
        GlassTextField(angle, "Ángulo", keyboardType = KeyboardType.Number)
        SheetNote("Ahora está a ${image.rotationDegrees}°")
        SheetAction(AmarantoIcons.RotateReset, "Girar a este ángulo", {
            val target = angle.text.toString().trim().replace(',', '.').toDoubleOrNull()
            if (target == null) {
                error = "Escribe los grados, por ejemplo 15"
            } else {
                host.run("imagen.girar", CommandArgs.Number(target.toInt() - image.rotationDegrees))
                dismiss()
            }
        })

        SheetNote("Detectar la hoja en la foto y recortar lo que sobra")
        SheetAction(AmarantoIcons.Scan, "Detectar y recortar la hoja", {
            val whole = ImageMeasures.uncrop(image)
            val page = host.context.images.bitmapBlocking(image.mediaId)?.let(PageFinder::crop)
            val shape = if (whole == null || page == null) null else ImageMeasures.cropTo(image, page)
            if (shape == null) error = "No se distingue una hoja en esta foto" else apply(shape)
        })

        SheetNote("Quitar de cada lado")
        val left = remember { TextFieldState("0") }
        val top = remember { TextFieldState("0") }
        val right = remember { TextFieldState("0") }
        val bottom = remember { TextFieldState("0") }
        MeasureRow("Izquierda", left, "Derecha", right)
        MeasureRow("Arriba", top, "Abajo", bottom)
        SheetAction(AmarantoIcons.CropTool, "Recortar estas medidas", {
            val l = Measures.parseCm(left.text.toString())
            val t = Measures.parseCm(top.text.toString())
            val r = Measures.parseCm(right.text.toString())
            val b = Measures.parseCm(bottom.text.toString())
            if (l == null || t == null || r == null || b == null) error = BadNumber else apply(ImageMeasures.trim(image, l, t, r, b))
        })

        SheetNote("Recortar el centro a una proporción")
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            for ((label, ratio) in Ratios) {
                GlassChip(label, selected = false, onClick = { apply(ImageMeasures.toAspect(image, ratio.first, ratio.second)) })
            }
        }
        SheetAction(AmarantoIcons.RotateReset, "Quitar el recorte", { apply(ImageMeasures.uncrop(image)) })
        SheetError(error)
    }
}
