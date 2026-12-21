package com.amaranto.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.layout.LayoutRect
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.layout.ShapeAdjustGeometry
import com.amaranto.core.model.block.ShapeAdjust
import com.amaranto.core.model.block.ShapeDash
import com.amaranto.core.model.block.ShapeKind
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.feature.editor.media.ShapeUnit
import kotlin.math.roundToInt
import com.amaranto.core.model.block.ShapePaint
import com.amaranto.feature.editor.ui.ribbon.RibbonPage
import com.amaranto.feature.editor.ui.ribbon.RibbonTab
import com.amaranto.feature.editor.ui.ribbon.restyle
import com.amaranto.feature.editor.ui.ribbon.shapeTarget

/** Direcciones del degradado, con una flecha que dice hacia dónde va el segundo color. */
private val Angles = listOf(
    0 to "→ 0°", 45 to "↘ 45°", 90 to "↓ 90°", 135 to "↙ 135°",
    180 to "← 180°", 225 to "↖ 225°", 270 to "↑ 270°", 315 to "↗ 315°",
)

/**
 * El estilo de la forma que no cabe en la cinta: degradados (ya hechos o con un segundo color
 * propio) y su dirección, el trazo continuo, con guiones o con puntos, la sombra y el texto
 * de dentro. Sin forma seleccionada cambia el estilo con que se dibujará la próxima.
 */
@Composable
fun ShapeStyleSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.SHAPE_STYLE,
        title = "Estilo de la forma",
        onDismiss = dismiss,
    ) {
        val spec = host.shapeTarget()
        SheetNote("Degradados")
        for (group in ShapePaint.Presets.chunked(PresetsPerRow)) {
            Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                for (preset in group) {
                    GlassChip(
                        label = preset.label,
                        selected = spec.fill == preset.start && spec.fillEnd == preset.end &&
                            spec.middle == preset.middle && spec.radial == preset.radial,
                        onClick = {
                            host.restyle(
                                spec.copy(
                                    fill = preset.start, fillEnd = preset.end, gradientAngle = preset.angle,
                                    middle = preset.middle, radial = preset.radial,
                                ),
                            )
                        },
                    )
                }
            }
        }
        GlassChip(
            label = "Sin degradado",
            selected = spec.fillEnd == null,
            onClick = { host.restyle(spec.copy(fillEnd = null, middle = emptyList(), radial = false)) },
        )
        SheetAction(AmarantoIcons.Swatch, "Segundo color del degradado", {
            dismiss()
            ui.ribbon.open(RibbonTab.FIGURE, onPage = RibbonPage.SHAPE_FILL_END)
        })
        if (spec.fillEnd != null) {
            SheetNote("Colores del degradado: ${spec.gradientColors.size} de ${ShapeSpec.MaxMiddle + 2}")
            if (spec.middle.size < ShapeSpec.MaxMiddle) {
                SheetAction(AmarantoIcons.Swatch, "Añadir color intermedio", {
                    dismiss()
                    ui.ribbon.open(RibbonTab.FIGURE, onPage = RibbonPage.SHAPE_FILL_MID)
                })
            }
            if (spec.middle.isNotEmpty()) {
                SheetAction(AmarantoIcons.LineNone, "Quitar el último color intermedio", { host.restyle(spec.copy(middle = spec.middle.dropLast(1))) })
            }
            SheetAction(AmarantoIcons.Swatch, "Invertir los colores", { host.restyle(ShapePaint.reversed(spec)) })
            SheetNote("Tipo de degradado")
            Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                GlassChip("Lineal", selected = !spec.radial, onClick = { host.restyle(spec.copy(radial = false)) })
                GlassChip("Radial", selected = spec.radial, onClick = { host.restyle(spec.copy(radial = true)) })
            }
            if (!spec.radial) {
                SheetNote("Dirección del degradado: ${spec.gradientAngle}°")
                for (group in Angles.chunked(AnglesPerRow)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                        for ((angle, label) in group) {
                            GlassChip(label, selected = spec.gradientAngle == angle, onClick = { host.restyle(spec.copy(gradientAngle = angle)) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                    GlassChip("Girar −${AngleStep}°", selected = false, onClick = { host.restyle(spec.copy(gradientAngle = ShapePaint.turned(spec.gradientAngle, -AngleStep))) })
                    GlassChip("Girar +${AngleStep}°", selected = false, onClick = { host.restyle(spec.copy(gradientAngle = ShapePaint.turned(spec.gradientAngle, AngleStep))) })
                }
            }
        }

        val picture = host.session.state.selectedPicture
        val kind = ShapeKind.named(spec.kind)
        if (picture?.shape != null && ShapeAdjust.has(kind)) {
            val noun = when (ShapeAdjust.role(kind)) {
                ShapeAdjust.Role.CORNER -> "Esquinas"
                ShapeAdjust.Role.STAR -> "Puntas"
                else -> "Grosor"
            }
            val bounds = LayoutRect(0f, 0f, LayoutUnits.fromTwips(picture.width), LayoutUnits.fromTwips(picture.height))
            val value = ShapeAdjustGeometry.valueOf(picture, bounds, ShapeUnit) ?: ShapeAdjust.default(kind)
            SheetNote(noun + ": ${(value * 100).roundToInt()} %  (también con el punto amarillo)")
            Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                GlassChip("−", selected = false, onClick = { host.restyle(spec.copy(adjust = ShapeAdjust.clamp(kind, value - ShapeAdjust.Step))) })
                GlassChip("+", selected = false, onClick = { host.restyle(spec.copy(adjust = ShapeAdjust.clamp(kind, value + ShapeAdjust.Step))) })
                GlassChip("Restablecer", selected = spec.adjust == null, onClick = { host.restyle(spec.copy(adjust = null)) })
            }
        }

        SheetNote("Contorno")
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            GlassChip("Continuo", selected = spec.dash == ShapeDash.SOLID, onClick = { host.restyle(spec.copy(dash = ShapeDash.SOLID)) })
            GlassChip("Guiones", selected = spec.dash == ShapeDash.DASHED, onClick = { host.restyle(spec.copy(dash = ShapeDash.DASHED)) })
            GlassChip("Puntos", selected = spec.dash == ShapeDash.DOTTED, onClick = { host.restyle(spec.copy(dash = ShapeDash.DOTTED)) })
        }
        GlassChip(
            label = if (spec.shadow) "Sombra: sí" else "Sombra: no",
            selected = spec.shadow,
            onClick = { host.restyle(spec.copy(shadow = !spec.shadow)) },
        )

        SheetNote("Texto dentro de la forma")
        val text = remember(spec.label) { TextFieldState(spec.label) }
        GlassTextField(text, "Escribe el texto")
        SheetAction(AmarantoIcons.Check, "Poner el texto", { host.restyle(spec.copy(label = text.text.toString().trim().take(ShapeSpecMaxLabel))) })
        if (spec.label.isNotEmpty()) {
            SheetAction(AmarantoIcons.LineNone, "Quitar el texto", { host.restyle(spec.copy(label = "")) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            GlassChip("Automático", selected = spec.labelColor == null, onClick = { host.restyle(spec.copy(labelColor = null)) })
            GlassChip("Negro", selected = spec.labelColor == ShapePaint.Black, onClick = { host.restyle(spec.copy(labelColor = ShapePaint.Black)) })
            GlassChip("Blanco", selected = spec.labelColor == ShapePaint.White, onClick = { host.restyle(spec.copy(labelColor = ShapePaint.White)) })
        }
    }
}

private const val PresetsPerRow = 4
private const val AnglesPerRow = 4
private const val AngleStep = 15
private const val ShapeSpecMaxLabel = com.amaranto.core.model.block.ShapeSpec.MaxLabel
