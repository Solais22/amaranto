package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.engine.layout.pageBorderLevel
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.engine.layout.watermark
import com.amaranto.core.model.page.MarginPreset
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Measures
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.PaperPreset
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost

/** Medio centímetro, aproximadamente: el paso de las sangrías izquierda y derecha. */
private const val IndentStep = 283
private const val MaxIndent = 31680

/** Aviso cuando una medida deja la hoja sin sitio para escribir. */
internal const val NoRoomNotice = "No cabe: la hoja se quedaría sin sitio para escribir"

private fun describe(margins: Margins) = "Superior ${Measures.cmText(margins.top)} · " +
    "inferior ${Measures.cmText(margins.bottom)} · izquierdo ${Measures.cmText(margins.start)} · " +
    "derecho ${Measures.cmText(margins.end)} cm"

private fun describe(size: PageSize) =
    "${Measures.cmText(size.width)} × ${Measures.cmText(size.height)} cm"

/** Texto pequeño que dice el valor puesto ahora. */
@Composable
private fun CurrentValue(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = LocalGlassPalette.current.contentSecondary,
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S),
    )
}

@Composable
internal fun LayoutTab(host: EditorHost) {
    SheetsPanel(host)
    MarginsSection(host)
    RibbonSection("Orientación") {
        RibbonList {
            RibbonPill(
                "Vertical",
                onClick = { if (!host.run("pagina.vertical")) host.notifyIfOff("pagina.vertical") },
                icon = AmarantoIcons.Portrait,
                selected = host.state("pagina.vertical").toggle == ToggleState.ON,
            )
            RibbonPill(
                "Horizontal",
                onClick = { if (!host.run("pagina.horizontal")) host.notifyIfOff("pagina.horizontal") },
                icon = AmarantoIcons.Landscape,
                selected = host.state("pagina.horizontal").toggle == ToggleState.ON,
            )
        }
    }
    RibbonSection("Márgenes simétricos") {
        RibbonList {
            RibbonPill(
                "Márgenes simétricos",
                onClick = { host.run("pagina.margenesSimetricos") },
                icon = AmarantoIcons.MirrorMargins,
                selected = host.state("pagina.margenesSimetricos").toggle == ToggleState.ON,
                description = "Como en un libro: en las hojas pares se intercambian el margen izquierdo y el derecho",
            )
        }
    }
    ColumnsSection(host)
    PageDecorationSection(host)
    PaperSection(host)
    RibbonSection("Saltos") {
        RibbonList {
            RibbonPill(
                "Salto de página",
                onClick = { host.run("insertar.saltoPagina") },
                icon = AmarantoIcons.PageBreak,
                enabled = host.state("insertar.saltoPagina").enabled,
            )
        }
    }
    IndentSection(host)
    SpacingSection(host)
}

/** Si una orientación no se pudo poner es porque los márgenes no caben girados. */
private fun EditorHost.notifyIfOff(command: String) {
    if (session.editor.commandState(command).toggle != ToggleState.ON) ui.notify(NoRoomNotice)
}

@Composable
private fun MarginsSection(host: EditorHost) {
    val margins = host.observe { state.pageSetup.margins }
    val preset = MarginPreset.of(margins)
    RibbonSection("Márgenes") {
        RibbonList {
            MarginPreset.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = {
                        val changed = host.run("pagina.margenes", CommandArgs.PageMargins(option.margins))
                        if (!changed && host.session.state.pageSetup.margins != option.margins) {
                            host.ui.notify(NoRoomNotice)
                        }
                    },
                    selected = option == preset,
                    icon = marginIcon(option),
                )
            }
            RibbonPill(
                "Personalizados",
                onClick = { host.ui.dialog = EditorDialog.MARGINS },
                selected = preset == null,
                icon = AmarantoIcons.Edit,
            )
        }
        CurrentValue(describe(margins))
    }
}

@Composable
private fun PaperSection(host: EditorHost) {
    val size = host.observe { state.pageSetup.size }
    val preset = PaperPreset.of(size)
    RibbonSection("Tamaño") {
        RibbonList {
            PaperPreset.entries.forEach { option ->
                RibbonPill(
                    label = option.label,
                    onClick = {
                        val args = CommandArgs.Size(option.size.width, option.size.height)
                        val changed = host.run("pagina.tamanoPagina", args)
                        if (!changed && host.session.state.pageSetup.size != option.size) {
                            host.ui.notify(NoRoomNotice)
                        }
                    },
                    selected = option == preset,
                    description = "${option.label}, ${option.dimensions}",
                    icon = AmarantoIcons.PageSize,
                )
            }
            RibbonPill(
                "Personalizado",
                onClick = { host.ui.dialog = EditorDialog.PAPER },
                selected = preset == null,
                icon = AmarantoIcons.Edit,
            )
        }
        CurrentValue(describe(size))
    }
}

@Composable
private fun IndentSection(host: EditorHost) {
    val start = host.state("parrafo.sangriaIzquierda").value?.toIntOrNull()
    val end = host.state("parrafo.sangriaDerecha").value?.toIntOrNull()
    fun change(command: String, current: Int?, direction: Int) {
        val next = ((current ?: 0) + direction * IndentStep).coerceIn(0, MaxIndent)
        host.run(command, CommandArgs.Number(next))
    }
    fun text(twips: Int?) = twips?.let { "${Measures.cmText(it)} cm" } ?: "–"
    RibbonSection("Sangría izquierda y derecha") {
        RibbonRow {
            Stepper(
                name = "sangría izquierda",
                value = text(start),
                onLess = { change("parrafo.sangriaIzquierda", start, -1) },
                onMore = { change("parrafo.sangriaIzquierda", start, 1) },
            )
            RibbonDivider()
            Stepper(
                name = "sangría derecha",
                value = text(end),
                onLess = { change("parrafo.sangriaDerecha", end, -1) },
                onMore = { change("parrafo.sangriaDerecha", end, 1) },
            )
        }
    }
}

/** Marca de agua y borde de la hoja. */
@Composable
private fun PageDecorationSection(host: EditorHost) {
    val level = host.observe { state.pageBorderLevel }
    val watermark = host.observe { state.watermark }
    RibbonSection("Marca y borde") {
        RibbonList {
            RibbonPill(
                "Marca de agua",
                onClick = { host.ui.dialog = EditorDialog.WATERMARK },
                icon = AmarantoIcons.Watermark,
                selected = watermark != null,
                description = "Texto en diagonal detrás de cada hoja",
            )
            RibbonPill(
                "Guiones",
                onClick = { host.run("pagina.guiones") },
                icon = AmarantoIcons.Hyphen,
                selected = host.state("pagina.guiones").toggle == ToggleState.ON,
                description = "Parte las palabras largas con guion al final de la línea",
            )
            RibbonPill(
                "Números de línea",
                onClick = { host.run("pagina.numerosLinea") },
                icon = AmarantoIcons.LineNumbers,
                selected = host.state("pagina.numerosLinea").toggle == ToggleState.ON,
                description = "Numera las líneas en el margen, desde 1 en cada hoja",
            )
            RibbonDivider()
            listOf(
                Triple("Contenido arriba", "pagina.verticalArriba", "El contenido empieza arriba de la hoja"),
                Triple("Contenido centrado", "pagina.verticalCentro", "El contenido queda centrado entre el margen de arriba y el de abajo"),
                Triple("Contenido abajo", "pagina.verticalAbajo", "El contenido se pega al margen de abajo"),
            ).forEach { (name, command, help) ->
                RibbonPill(
                    name,
                    icon = when (command) {
                        "pagina.verticalArriba" -> AmarantoIcons.VTop
                        "pagina.verticalCentro" -> AmarantoIcons.VCenter
                        else -> AmarantoIcons.VBottom
                    },
                    onClick = { host.run(command) },
                    selected = host.state(command).toggle == ToggleState.ON,
                    description = help,
                )
            }
            RibbonDivider()
            listOf(
                Triple("Papel liso", "pagina.fondoLiso", "Hoja sin dibujo de fondo"),
                Triple("Papel rayado", "pagina.fondoRayado", "Líneas horizontales como en un cuaderno"),
                Triple("Papel cuadriculado", "pagina.fondoCuadriculado", "Cuadros de medio centímetro"),
                Triple("Papel de puntos", "pagina.fondoPuntos", "Puntos cada medio centímetro"),
                Triple("Papel milimétrico", "pagina.fondoMilimetrico", "Milímetros, con una línea marcada cada centímetro"),
            ).forEach { (name, command, help) ->
                RibbonPill(
                    name,
                    icon = when (command) {
                        "pagina.fondoLiso" -> AmarantoIcons.PaperPlain
                        "pagina.fondoRayado" -> AmarantoIcons.PaperRuled
                        "pagina.fondoCuadriculado" -> AmarantoIcons.PaperGridIcon
                        "pagina.fondoPuntos" -> AmarantoIcons.PaperDots
                        else -> AmarantoIcons.PaperMillimeter
                    },
                    onClick = { host.run(command) },
                    selected = host.state(command).toggle == ToggleState.ON,
                    description = help,
                )
            }
            RibbonDivider()
            listOf("Sin borde", "Borde fino", "Borde medio", "Borde grueso").forEachIndexed { index, name ->
                RibbonPill(
                    name,
                    icon = listOf(AmarantoIcons.BorderNone, AmarantoIcons.BorderThin, AmarantoIcons.BorderMedium, AmarantoIcons.BorderThick)[index],
                    onClick = { host.run("pagina.bordePagina", CommandArgs.Number(index)) },
                    selected = level == index,
                    description = "Marco alrededor de la hoja",
                )
            }
        }
    }
}

@Composable
private fun ColumnsSection(host: EditorHost) {
    val columns = host.observe { state.pageSetup.columns }
    RibbonSection("Columnas") {
        RibbonList {
            for (count in 1..3) {
                RibbonPill(
                    if (count == 1) "Una columna" else "$count columnas",
                    onClick = { if (!host.run("pagina.columnas", CommandArgs.Number(count))) host.ui.notify("Las columnas no caben en esta hoja") },
                    selected = columns == count,
                    description = "El texto de esta sección se reparte en $count columna(s)",
                    icon = when (count) { 1 -> AmarantoIcons.Columns1; 2 -> AmarantoIcons.Columns2; else -> AmarantoIcons.Columns3 },
                )
            }
        }
    }
}

/** El icono de cada margen predefinido: estrecho, normal o ancho. */
internal fun marginIcon(option: MarginPreset) = when (option) {
    MarginPreset.NARROW -> AmarantoIcons.PadNarrow
    MarginPreset.NORMAL, MarginPreset.MODERATE -> AmarantoIcons.PadNormal
    MarginPreset.WIDE -> AmarantoIcons.PadWide
}
