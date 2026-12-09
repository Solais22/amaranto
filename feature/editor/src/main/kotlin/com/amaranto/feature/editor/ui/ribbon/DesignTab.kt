package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Composable
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.model.style.SpacingPreset
import com.amaranto.core.model.style.StyleSet
import com.amaranto.feature.editor.ui.EditorHost

@Composable
internal fun DesignTab(host: EditorHost) {
    val set = host.state("diseno.conjuntoEstilos").value
    RibbonSection("Juego de estilos") {
        RibbonRow {
            StyleSet.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = { host.run("diseno.conjuntoEstilos", CommandArgs.Text(option.name)) },
                    selected = option.name == set,
                    icon = AmarantoIcons.StyleSet,
                )
            }
        }
    }
    val spacing = host.state("diseno.espaciadoParrafo").value
    RibbonSection("Espaciado entre párrafos") {
        RibbonRow {
            SpacingPreset.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = { host.run("diseno.espaciadoParrafo", CommandArgs.Text(option.name)) },
                    selected = option.name == spacing,
                    icon = AmarantoIcons.ParagraphSpacing,
                )
            }
        }
    }
    val page = host.observe { state.pageSetup.color }
    RibbonSection("Color de página") {
        RibbonRow {
            Swatch(null, "Sin color", selected = page == null) {
                host.run("pagina.colorPagina", CommandArgs.Color(null))
            }
            Palettes.page.forEach { color ->
                Swatch(color.argb, color.name, selected = page == color.argb) {
                    host.run("pagina.colorPagina", CommandArgs.Color(color.argb))
                }
            }
        }
    }
}
