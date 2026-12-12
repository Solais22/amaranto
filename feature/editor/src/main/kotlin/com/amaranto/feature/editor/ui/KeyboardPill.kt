package com.amaranto.feature.editor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.contentMaxWidth
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.style.StyleType
import com.amaranto.feature.editor.ui.ribbon.HighlightPage
import com.amaranto.feature.editor.ui.ribbon.PillTray
import com.amaranto.feature.editor.ui.ribbon.RibbonPill
import com.amaranto.feature.editor.ui.ribbon.RibbonRow
import com.amaranto.feature.editor.ui.ribbon.RibbonTab
import com.amaranto.feature.editor.ui.ribbon.SymbolGrid
import com.amaranto.feature.editor.ui.ribbon.TextColorPage

/** Un botón de la píldora; recibe el sitio que le toca. */
private typealias PillItem = @Composable (Modifier) -> Unit

/**
 * La píldora sobre el teclado: las herramientas más usadas, en páginas que se pasan con el
 * dedo, y "Más", que esconde el teclado y abre la cinta. Algunas despliegan encima una
 * bandeja para elegir sin cerrar el teclado.
 */
@Composable
fun KeyboardPill(host: EditorHost, onMore: () -> Unit, onHideKeyboard: () -> Unit) {
    val ribbon = host.ui.ribbon
    val settings = LocalGlassSettings.current
    val items = pillItems(host)
    // La bandeja se recuerda para que no se vacíe mientras se cierra.
    var lastTray by remember { mutableStateOf(PillTray.STYLES) }
    ribbon.tray?.let { lastTray = it }

    Column(
        modifier = Modifier
            .widthIn(max = contentMaxWidth())
            .fillMaxWidth()
            .padding(horizontal = GlassTokens.Space.S)
            .padding(bottom = GlassTokens.Space.Xs),
        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = ribbon.tray != null,
            enter = expandVertically(
                settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
            ) + fadeIn(settings.fadeSpec()),
            exit = shrinkVertically(
                settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
            ) + fadeOut(settings.fadeSpec()),
        ) {
            Tray(host, lastTray)
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                // Pasar de página desde la orilla no debe disparar el gesto Atrás.
                .systemGestureExclusion()
                .glass(CircleShape, GlassElevation.Card)
                .padding(horizontal = GlassTokens.Space.Xs),
        ) {
            // Dos huecos son de "Más" y "Ocultar teclado"; el resto, de la página.
            val perPage = ((maxWidth - GlassTokens.Size.Touch * 2) / GlassTokens.Size.Touch)
                .toInt()
                .coerceAtLeast(1)
            val pages = items.chunked(perPage)
            val pager = rememberPagerState { pages.size }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { page ->
                        Row {
                            val share = Modifier.weight(1f)
                            pages[page].forEach { item -> item(share) }
                            // La última página conserva el ancho de cada botón.
                            repeat(perPage - pages[page].size) { Box(share) }
                        }
                    }
                    PageDots(current = pager.currentPage, count = pages.size)
                }
                BarButton(AmarantoIcons.Grid, "Más herramientas", onClick = onMore)
                BarButton(AmarantoIcons.KeyboardHide, "Ocultar teclado", onClick = onHideKeyboard)
            }
        }
    }
}

/** Las herramientas de la píldora, en orden de uso. */
private fun pillItems(host: EditorHost): List<PillItem> {
    fun command(id: String, icon: ImageVector, name: String, toggles: Boolean = true): PillItem = { modifier ->
        CommandButton(host.session, host.revision, id, icon, name, modifier, toggles)
    }
    fun tray(tray: PillTray, icon: ImageVector, name: String): PillItem = { modifier ->
        BarButton(
            icon,
            name,
            onClick = {
                // El menú de selección taparía la bandeja.
                host.context.ui.menuVisible = false
                host.ui.ribbon.toggleTray(tray)
            },
            modifier = modifier,
            toggle = if (host.ui.ribbon.tray == tray) ToggleState.MIXED else null,
        )
    }
    val table: PillItem = { modifier ->
        BarButton(
            AmarantoIcons.Table,
            "Tabla",
            // Elegir filas y columnas necesita la cinta.
            onClick = {
                host.context.input.hideKeyboard()
                host.ui.ribbon.open(RibbonTab.INSERT)
            },
            modifier = modifier,
        )
    }
    return listOf(
        command("formato.negrita", AmarantoIcons.Bold, "Negrita"),
        command("formato.cursiva", AmarantoIcons.Italic, "Cursiva"),
        command("formato.subrayado", AmarantoIcons.Underline, "Subrayado"),
        tray(PillTray.TEXT_COLOR, AmarantoIcons.TextColor, "Color de letra"),
        tray(PillTray.HIGHLIGHT, AmarantoIcons.Highlighter, "Resaltado"),
        command("parrafo.vinetas", AmarantoIcons.BulletList, "Viñetas"),
        command("parrafo.numeracion", AmarantoIcons.NumberedList, "Numeración"),
        command("parrafo.reducirSangria", AmarantoIcons.IndentDecrease, "Disminuir sangría", toggles = false),
        command("parrafo.aumentarSangria", AmarantoIcons.IndentIncrease, "Aumentar sangría", toggles = false),
        tray(PillTray.STYLES, AmarantoIcons.Styles, "Estilos"),
        tray(PillTray.ALIGNMENT, AmarantoIcons.AlignStart, "Alineación"),
        table,
        command("insertar.saltoPagina", AmarantoIcons.PageBreak, "Salto de página", toggles = false),
        tray(PillTray.SYMBOLS, AmarantoIcons.Symbol, "Símbolo"),
        command("edicion.rehacer", AmarantoIcons.Redo, "Rehacer", toggles = false),
    )
}

@Composable
private fun Tray(host: EditorHost, tray: PillTray) {
    val close = { host.ui.ribbon.tray = null }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(GlassTokens.Radius.Bar), GlassElevation.Card)
            .heightIn(max = GlassTokens.Editor.TrayMaxHeight)
            .verticalScroll(rememberScrollState())
            .padding(GlassTokens.Space.S),
    ) {
        when (tray) {
            PillTray.TEXT_COLOR -> TextColorPage(host, close, singleRow = true)
            PillTray.HIGHLIGHT -> HighlightPage(host, close, singleRow = true)
            PillTray.SYMBOLS -> SymbolGrid(host)
            PillTray.STYLES -> StyleTray(host)
            PillTray.ALIGNMENT -> RibbonRow {
                val session = host.session
                val revision = host.revision
                CommandButton(session, revision, "parrafo.alinearIzquierda", AmarantoIcons.AlignStart, "Alinear a la izquierda")
                CommandButton(session, revision, "parrafo.centrar", AmarantoIcons.AlignCenter, "Centrar")
                CommandButton(session, revision, "parrafo.alinearDerecha", AmarantoIcons.AlignEnd, "Alinear a la derecha")
                CommandButton(session, revision, "parrafo.justificar", AmarantoIcons.Justify, "Justificar")
            }
        }
    }
}

@Composable
private fun StyleTray(host: EditorHost) {
    val current = host.state("estilo.aplicar").value
    val styles = host.observe {
        state.document.styles.styles.values
            .filter { it.type == StyleType.PARAGRAPH }
            .map { it.id to it.name }
    }
    RibbonRow {
        styles.forEach { (id, name) ->
            RibbonPill(
                label = name,
                onClick = { host.run("estilo.aplicar", CommandArgs.Text(id)) },
                selected = id == current,
            )
        }
    }
}

/** Un punto por página; el relleno dice en cuál se está. */
@Composable
private fun PageDots(current: Int, count: Int) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .padding(bottom = GlassTokens.Space.Xxs)
            .semantics { contentDescription = "Página ${current + 1} de $count de la barra" },
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
    ) {
        repeat(count) { index ->
            Box(
                Modifier
                    .size(GlassTokens.Space.Xs)
                    .background(if (index == current) palette.accent else palette.divider, CircleShape),
            )
        }
    }
}
