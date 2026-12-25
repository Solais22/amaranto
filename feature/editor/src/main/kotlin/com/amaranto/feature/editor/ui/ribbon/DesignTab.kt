package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.model.style.ColorTheme
import com.amaranto.core.model.style.SpacingPreset
import com.amaranto.core.model.style.StyleSet
import com.amaranto.feature.editor.ui.EditorHost

@Composable
internal fun DesignTab(host: EditorHost) {
    val set = host.state("diseno.conjuntoEstilos").value
    RibbonSection("Juego de estilos") {
        RibbonList {
            StyleSet.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = { host.run("diseno.conjuntoEstilos", CommandArgs.Text(option.name)) },
                    selected = option.name == set,
                    swatch = Color(option.headingColor),
                )
            }
        }
    }
    val theme = host.state("diseno.temaColor").value
    RibbonSection("Tema de color") {
        RibbonList {
            ColorTheme.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = { host.run("diseno.temaColor", CommandArgs.Text(option.name)) },
                    selected = option.name == theme,
                    swatch = Color(option.accent),
                )
            }
        }
    }
    val spacing = host.state("diseno.espaciadoParrafo").value
    RibbonSection("Espaciado entre párrafos") {
        RibbonList {
            SpacingPreset.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = { host.run("diseno.espaciadoParrafo", CommandArgs.Text(option.name)) },
                    selected = option.name == spacing,
                    icon = when (option) {
                        SpacingPreset.DEFAULT -> AmarantoIcons.SpacingDefault
                        SpacingPreset.NONE -> AmarantoIcons.SpacingNone
                        SpacingPreset.COMPACT -> AmarantoIcons.SpacingCompact
                        SpacingPreset.OPEN -> AmarantoIcons.SpacingOpen
                        SpacingPreset.RELAXED -> AmarantoIcons.SpacingRelaxed
                        SpacingPreset.DOUBLE -> AmarantoIcons.SpacingDouble
                    },
                )
            }
        }
    }
    val page = host.observe { state.pageSetup.color }
    RibbonSection("Color de página") {
        // Paleta base, «+» para un color propio y los propios ya usados.
        ColorGrid(
            colors = Palettes.page,
            current = page?.toString() ?: "none",
            noneValue = "none",
            automatic = "Sin color",
            custom = host.ui.customColors,
            customTitle = "Color de página",
            singleRow = true,
        ) { host.run("pagina.colorPagina", CommandArgs.Color(it)) }
    }
}
