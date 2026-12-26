package com.amaranto.feature.editor.ui.ribbon

import com.amaranto.feature.editor.canvas.ViewMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.amaranto.core.designsystem.components.GlassSlider
import com.amaranto.core.designsystem.components.ToggleRow
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.layout.ViewportMath
import com.amaranto.feature.editor.ui.BarButton
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost
import kotlin.math.roundToInt

/** Pasos del deslizador de zoom: suficientes para que no se note a saltos. */
private const val SliderSteps = 1000

@Composable
internal fun ViewTab(
    host: EditorHost,
    zoomIndicator: Boolean,
    onZoomIndicator: (Boolean) -> Unit,
) {
    ZoomSection(host)
    ToggleRow(
        title = "Mostrar indicador de zoom",
        checked = zoomIndicator,
        onCheckedChange = onZoomIndicator,
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S),
    )
    ToggleRow(
        title = "Mostrar regla en centímetros",
        checked = host.context.ui.ruler,
        onCheckedChange = { host.context.ui.ruler = it },
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S),
    )
    ToggleRow(
        title = "Marcas de formato",
        checked = host.context.ui.marks,
        onCheckedChange = { host.context.ui.marks = it },
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S),
    )
    ToggleRow(
        title = "Mostrar cuadrícula",
        checked = host.context.ui.grid,
        onCheckedChange = { host.context.ui.grid = it },
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S),
    )
    ToggleRow(
        title = "Imprimir la cuadrícula",
        checked = host.context.ui.printGrid,
        onCheckedChange = { host.context.ui.printGrid = it },
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S),
    )
    if (host.context.ui.grid || host.context.ui.printGrid) {
        RibbonSection("Cuadrícula") {
            RibbonList {
                for ((label, twips) in listOf("Milimétrico: 1 mm" to 57, "Cada cuadro: 0,25 cm" to 142, "Cada cuadro: 0,5 cm" to 283, "Cada cuadro: 1 cm" to 567)) {
                    RibbonPill(
                        label,
                        icon = AmarantoIcons.Grid,
                        onClick = { host.context.ui.gridStep = twips },
                        selected = host.context.ui.gridStep == twips,
                        description = "En la hoja a tamaño real; cada centímetro entero va con una línea más fuerte",
                    )
                }
                if (host.context.ui.printGrid) {
                    for ((index, ink) in com.amaranto.feature.editor.export.PaperGrid.Inks.withIndex()) {
                        RibbonPill(
                            "Impresa en ${ink.name.lowercase()}",
                            icon = AmarantoIcons.Swatch,
                            onClick = { host.context.ui.printInk = index },
                            selected = host.context.ui.printInk == index,
                            description = "El color de las líneas al imprimir o exportar",
                        )
                    }
                }
            }
        }
    }
    RibbonSection("Modos") {
        RibbonList {
            RibbonPill(
                "Modo lectura",
                onClick = { host.enter(ViewMode.READING) },
                icon = AmarantoIcons.Reading,
                description = "Lee sin editar: se esconden las herramientas y el teclado",
            )
            RibbonPill(
                "Modo enfoque",
                onClick = { host.enter(ViewMode.FOCUS) },
                icon = AmarantoIcons.Focus,
                description = "Escribe sin distracciones: solo destaca el párrafo donde estás",
            )
        }
    }
    RibbonSection("Navegación") {
        RibbonList {
            RibbonPill(
                "Panel de navegación",
                onClick = { host.ui.dialog = EditorDialog.OUTLINE },
                icon = AmarantoIcons.NavPane,
            )
            RibbonPill(
                "Panel de selección",
                onClick = { host.ui.dialog = EditorDialog.OBJECTS },
                icon = AmarantoIcons.SelectionPane,
                description = "Ver todas las imágenes, figuras y tablas, y agruparlas",
            )
        }
    }
}

@Composable
private fun ZoomSection(host: EditorHost) {
    val viewport = host.context.viewport
    // La lectura es estado de Compose: solo esta sección se recompone al cambiar el zoom.
    val percent = host.observe("zoom") { viewport.zoomPercent }
    fun position(value: Int) = (ViewportMath.sliderFraction(value) * SliderSteps).roundToInt()

    RibbonSection("Zoom") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarButton(
                AmarantoIcons.Minus,
                "Alejar",
                onClick = { viewport.zoomTo(ViewportMath.step(percent, -1)) },
            )
            GlassSlider(
                value = position(percent),
                range = 0..SliderSteps,
                onValueChange = { viewport.setZoom(ViewportMath.sliderPercent(it.toFloat() / SliderSteps)) },
                description = "Zoom",
                modifier = Modifier.weight(1f),
                valueText = { "${ViewportMath.sliderPercent(it.toFloat() / SliderSteps)} %" },
            )
            BarButton(
                AmarantoIcons.Plus,
                "Acercar",
                onClick = { viewport.zoomTo(ViewportMath.step(percent, 1)) },
            )
            Text(
                text = "$percent %",
                style = MaterialTheme.typography.labelLarge,
                color = LocalGlassPalette.current.content,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier
                    .widthIn(min = GlassTokens.Size.Touch)
                    .padding(end = GlassTokens.Space.Xs),
            )
        }
        RibbonList {
            RibbonPill("Ajustar al ancho", onClick = viewport::fitWidth, icon = AmarantoIcons.FitWidth)
            RibbonPill("Una página", onClick = viewport::fitPage, icon = AmarantoIcons.BlankPage)
            RibbonPill("Tamaño real", onClick = viewport::actualSize, icon = AmarantoIcons.ActualSize)
        }
    }
}
