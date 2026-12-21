package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.model.style.Fonts
import com.amaranto.core.model.text.DateTexts
import com.amaranto.feature.editor.ui.CustomColors
import com.amaranto.feature.editor.ui.EditorHost
import java.time.LocalDateTime

/** Qué hacer tras elegir: la cinta vuelve a la pestaña; la bandeja de la píldora se cierra. */
@Composable
internal fun FontPage(host: EditorHost, onDone: () -> Unit) {
    val current = host.state("formato.tipoLetra").value
    Fonts.offered.forEach { font ->
        SheetAction(
            icon = AmarantoIcons.Text,
            label = font,
            selected = font == current,
            onClick = {
                host.run("formato.tipoLetra", CommandArgs.Text(font))
                onDone()
            },
        )
    }
    Text(
        text = "Calibri se dibuja con Carlito y Arial con Arimo, que miden lo mismo. Las " +
            "demás usan una letra del teléfono parecida. El nombre elegido se guarda en el documento.",
        style = MaterialTheme.typography.bodySmall,
        color = LocalGlassPalette.current.contentSecondary,
    )
}

/**
 * Paleta para un comando de color. [automatic] nombra la opción sin color y [current] es el
 * color que tiene ahora lo seleccionado. Con [singleRow] las muestras van en una sola fila
 * que se desplaza, para que sobre el teclado quede sitio para la hoja. Después de la paleta
 * van «+» (editar un color propio) y los colores propios ya usados, para volver a ponerlos.
 */
@Composable
internal fun ColorGrid(
    colors: List<NamedColor>,
    current: String?,
    noneValue: String,
    automatic: String,
    custom: CustomColors,
    customTitle: String,
    singleRow: Boolean = false,
    allowAlpha: Boolean = false,
    onPick: (Int?) -> Unit,
) {
    val swatches: @Composable () -> Unit = {
        Swatch(null, automatic, selected = current == noneValue) { onPick(null) }
        colors.forEach { color ->
            Swatch(color.argb, color.name, selected = current == color.argb.toString()) { onPick(color.argb) }
        }
        Swatch(null, "Crear un color propio", selected = false, icon = AmarantoIcons.Plus) {
            val start = current?.toIntOrNull() ?: colors.firstOrNull()?.argb ?: 0xFF8E2A4A.toInt()
            custom.edit(customTitle, start, allowAlpha) { onPick(it) }
        }
        custom.saved.forEach { argb ->
            Swatch(argb, "Mi color #%06X".format(argb and 0x00FFFFFF), selected = current == argb.toString()) {
                custom.remember(argb)
                onPick(argb)
            }
        }
    }
    if (singleRow) {
        RibbonRow { swatches() }
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
        ) {
            swatches()
        }
    }
}

@Composable
internal fun TextColorPage(host: EditorHost, onDone: () -> Unit, singleRow: Boolean = false) {
    val current = host.state("formato.colorLetra").value
    ColorGrid(Palettes.text, current, noneValue = "auto", automatic = "Color automático", host.ui.customColors, "Color de letra", singleRow = singleRow) {
        host.run("formato.colorLetra", CommandArgs.Color(it))
        onDone()
    }
}

@Composable
internal fun HighlightPage(host: EditorHost, onDone: () -> Unit, singleRow: Boolean = false) {
    val current = host.state("formato.resaltado").value
    ColorGrid(Palettes.highlight, current, noneValue = "none", automatic = "Sin resaltado", host.ui.customColors, "Color de resaltado", singleRow = singleRow) {
        host.run("formato.resaltado", CommandArgs.Color(it))
        onDone()
    }
}

@Composable
internal fun CellShadingPage(host: EditorHost, onDone: () -> Unit) {
    ColorGrid(Palettes.highlight + Palettes.page, current = null, noneValue = "none", automatic = "Sin color", host.ui.customColors, "Color de celda") {
        host.run("tabla.sombreadoCelda", CommandArgs.Color(it))
        onDone()
    }
}

@Composable
internal fun ParagraphShadingPage(host: EditorHost, onDone: () -> Unit) {
    ColorGrid(Palettes.highlight + Palettes.page, current = null, noneValue = "none", automatic = "Sin color", host.ui.customColors, "Color del párrafo") {
        host.run("parrafo.sombreado", CommandArgs.Color(it))
        onDone()
    }
}

@Composable
internal fun BorderColorPage(host: EditorHost, onDone: () -> Unit) {
    ColorGrid(Palettes.highlight + Palettes.page, current = null, noneValue = "none", automatic = "Automático", host.ui.customColors, "Color de borde") {
        host.ui.ribbon.borderColor = it
        onDone()
    }
}

/** Escribe [text] donde está el cursor, como si se tecleara. */
private fun EditorHost.type(text: String) {
    run("edicion.escribirTexto", CommandArgs.Text(text))
}

@Composable
internal fun SymbolGrid(host: EditorHost) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xxs),
    ) {
        // El panel sigue abierto: es habitual poner varios símbolos seguidos.
        Palettes.symbols.forEach { symbol ->
            RibbonPill(symbol, onClick = { host.type(symbol) })
        }
    }
}

@Composable
internal fun DatePage(host: EditorHost, onDone: () -> Unit) {
    val options = remember { DateTexts.options(LocalDateTime.now()) }
    options.forEach { text ->
        SheetAction(
            icon = AmarantoIcons.Calendar,
            label = text,
            onClick = {
                host.type(text)
                onDone()
            },
        )
    }
}

/** Color del contorno de la forma seleccionada (o de la próxima forma). */
@Composable
internal fun ShapeStrokePage(host: EditorHost, onDone: () -> Unit) {
    val spec = host.shapeTarget()
    ColorGrid(
        Palettes.text, current = spec.stroke.toString(), noneValue = "none", automatic = "Sin contorno",
        custom = host.ui.customColors, customTitle = "Color del contorno",
    ) { picked ->
        host.restyle(if (picked == null) spec.copy(strokeWidth = 0) else spec.copy(stroke = picked, strokeWidth = maxOf(spec.strokeWidth, 4)))
        onDone()
    }
}

/** Relleno de la forma: un color (con opacidad si se crea uno propio) o transparente. */
@Composable
internal fun ShapeFillPage(host: EditorHost, onDone: () -> Unit) {
    val spec = host.shapeTarget()
    ColorGrid(
        Palettes.text + Palettes.highlight, current = spec.fill?.toString() ?: "none", noneValue = "none",
        automatic = "Transparente", custom = host.ui.customColors, customTitle = "Color de relleno", allowAlpha = true,
    ) { picked ->
        host.restyle(spec.copy(fill = picked))
        onDone()
    }
}

/** El segundo color del degradado de la forma; sin color, el relleno vuelve a ser liso. */
@Composable
internal fun ShapeGradientEndPage(host: EditorHost, onDone: () -> Unit) {
    val spec = host.shapeTarget()
    ColorGrid(
        Palettes.text + Palettes.highlight, current = spec.fillEnd?.toString() ?: "none", noneValue = "none",
        automatic = "Sin degradado", custom = host.ui.customColors, customTitle = "Segundo color", allowAlpha = true,
    ) { picked ->
        // Sin relleno no hay de dónde partir: el degradado arranca en blanco.
        host.restyle(spec.copy(fill = if (picked == null) spec.fill else spec.fill ?: WhiteFill, fillEnd = picked))
        onDone()
    }
}

/** Añade un color entre el primero y el último del degradado, hasta el máximo que admite. */
@Composable
internal fun ShapeGradientMidPage(host: EditorHost, onDone: () -> Unit) {
    val spec = host.shapeTarget()
    ColorGrid(
        Palettes.text + Palettes.highlight, current = "none", noneValue = "none",
        automatic = "Cancelar", custom = host.ui.customColors, customTitle = "Color intermedio", allowAlpha = true,
    ) { picked ->
        if (picked != null && spec.fillEnd != null && spec.middle.size < com.amaranto.core.model.block.ShapeSpec.MaxMiddle) {
            host.restyle(spec.copy(middle = spec.middle + picked))
        }
        onDone()
    }
}

private const val WhiteFill = 0xFFFFFFFF.toInt()

/** La forma seleccionada o, si no hay ninguna, el estilo con que se dibujará la próxima. */
internal fun EditorHost.shapeTarget(): com.amaranto.core.model.block.ShapeSpec =
    session.state.selectedPicture?.shape ?: ui.shapeDefaults

/** Aplica [spec] a la forma seleccionada; sin forma seleccionada, cambia el estilo por defecto. */
internal fun EditorHost.restyle(spec: com.amaranto.core.model.block.ShapeSpec) {
    if (session.state.selectedPicture?.shape != null) ui.restyleShape(spec) else ui.shapeDefaults = spec
}
