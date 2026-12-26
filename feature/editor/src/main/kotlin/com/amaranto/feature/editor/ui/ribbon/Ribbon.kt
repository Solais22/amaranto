package com.amaranto.feature.editor.ui.ribbon

import kotlin.math.roundToInt
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.min
import com.amaranto.core.designsystem.components.GlassChip
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.contentMaxWidth
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.feature.editor.ui.BarButton
import com.amaranto.feature.editor.ui.EditorHost

/**
 * La cinta de herramientas: las pestañas y, debajo, el panel de la pestaña abierta. El panel
 * se desplaza hacia abajo; en Inicio, la letra y su formato se quedan fijos arriba.
 */
@Composable
fun Ribbon(
    host: EditorHost,
    zoomIndicator: Boolean,
    onZoomIndicator: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ribbon = host.ui.ribbon
    // La pestaña «Figura» existe solo mientras hay una figura o imagen seleccionada.
    val figure = host.observe { state.selectedPicture != null }
    LaunchedEffect(figure) {
        if (figure) {
            // Al seleccionar una figura con el panel abierto, se pasa a sus herramientas.
            if (ribbon.expanded && ribbon.tab != RibbonTab.FIGURE && ribbon.page == null) ribbon.open(RibbonTab.FIGURE)
        } else {
            ribbon.leave(RibbonTab.FIGURE)
            host.context.ui.cropMode = false
        }
    }
    // Y la pestaña «Tabla», mientras el cursor está dentro de una tabla.
    val inTable = host.state("tabla.eliminar").enabled
    val tabScroll = rememberScrollState()
    var tabRowCenter by remember { mutableFloatStateOf(Float.NaN) }
    // Las pestañas contextuales van primero y, al aparecer, la fila vuelve al principio.
    LaunchedEffect(figure, inTable) {
        if (figure || inTable) tabScroll.animateScrollTo(0)
    }
    LaunchedEffect(inTable) {
        if (inTable) {
            if (ribbon.expanded && ribbon.tab != RibbonTab.TABLE && ribbon.page == null) ribbon.open(RibbonTab.TABLE)
        } else {
            ribbon.leave(RibbonTab.TABLE)
        }
    }
    val settings = LocalGlassSettings.current
    // El centro de cada pestaña y el borde izquierdo del panel, en la ventana: de ahí sale dónde apunta la flecha.
    val tabCenters = remember { mutableStateMapOf<RibbonTab, Float>() }
    var panelLeft by remember { mutableFloatStateOf(Float.NaN) }
    // En una pantalla baja (apaisada) el panel no puede comerse la hoja.
    val window = LocalWindowInfo.current.containerSize
    val maxHeight = with(LocalDensity.current) {
        min(GlassTokens.Editor.RibbonMaxHeight, (window.height * GlassTokens.Fraction.RibbonMaxHeight).toDp())
    }

    // Deslizar hacia abajo recoge las herramientas; hacia arriba abre la pestaña elegida (Inicio si no hay).
    val swipe = with(LocalDensity.current) { GlassTokens.Editor.RibbonSwipe.toPx() }
    val leftover = remember(ribbon, swipe) {
        object : NestedScrollConnection {
            var pulled = 0f

            // Lo que el panel no pudo desplazar (ya está arriba del todo) cuenta como deslizamiento de la cinta.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && ribbon.expanded && available.y > 0f) {
                    pulled += available.y
                    if (pulled >= swipe) {
                        pulled = 0f
                        ribbon.collapse()
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }
    Column(
        modifier = modifier
            .widthIn(max = contentMaxWidth())
            .fillMaxWidth()
            .nestedScroll(leftover)
            .pointerInput(ribbon, swipe) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragCancel = { total = 0f },
                    onDragEnd = {
                        if (total >= swipe && ribbon.expanded) {
                            ribbon.collapse()
                        } else if (total <= -swipe && !ribbon.expanded) {
                            ribbon.open(ribbon.tab)
                        }
                        total = 0f
                    },
                    onVerticalDrag = { _, delta -> total += delta },
                )
            }
            .padding(bottom = GlassTokens.Space.S),
        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    // Deslizar las pestañas desde la orilla no debe disparar el gesto Atrás.
                    .systemGestureExclusion()
                    .onGloballyPositioned { tabRowCenter = it.boundsInWindow().center.x }
                    .fadeSides(tabScroll)
                    .horizontalScroll(tabScroll)
                    // El margen va dentro: al deslizar, las pestañas llegan a la orilla.
                    .padding(horizontal = GlassTokens.Space.S, vertical = GlassTokens.Space.Xs),
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            ) {
                (listOf(RibbonTab.TABLE, RibbonTab.FIGURE) + RibbonTab.entries.filter { it != RibbonTab.TABLE && it != RibbonTab.FIGURE })
                    .filter { (it != RibbonTab.FIGURE || figure) && (it != RibbonTab.TABLE || inTable) }
                    .forEach { tab ->
                    val chosen = tab == ribbon.tab && ribbon.expanded
                    // La pestaña abierta se centra, lejos de los bordes difuminados.
                    LaunchedEffect(chosen) {
                        if (chosen) {
                            // Un cuadro de espera: al abrirse aparece la flecha y cambia el ancho.
                            withFrameNanos { }
                            val center = tabCenters[tab]
                            if (center != null && !tabRowCenter.isNaN()) {
                                tabScroll.animateScrollTo((tabScroll.value + center - tabRowCenter).roundToInt())
                            }
                        }
                    }
                    GlassChip(
                        label = tab.label,
                        selected = chosen,
                        onClick = { ribbon.select(tab) },
                        modifier = Modifier
                            .onGloballyPositioned { tabCenters[tab] = it.boundsInWindow().center.x },
                    )
                }
            }
            // Junto a las pestañas no le quita una fila al panel.
            if (ribbon.expanded) {
                BarButton(AmarantoIcons.ChevronDown, "Recoger las herramientas", onClick = ribbon::collapse)
            }
        }
        AnimatedVisibility(
            visible = ribbon.expanded,
            enter = expandVertically(
                settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
            ) + fadeIn(settings.fadeSpec()),
            exit = shrinkVertically(
                settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
            ) + fadeOut(settings.fadeSpec()),
        ) {
            val density = LocalDensity.current
            val bubble = RibbonBubbleShape(
                cornerRadius = with(density) { GlassTokens.Radius.Card.toPx() },
                pointerWidth = with(density) { GlassTokens.Editor.RibbonPointerWidth.toPx() },
                pointerHeight = with(density) { GlassTokens.Editor.RibbonPointerHeight.toPx() },
                // Sin medir todavía la pestaña o el panel, el globo va sin flecha.
                anchorX = (tabCenters[ribbon.tab] ?: Float.NaN) - panelLeft,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GlassTokens.Space.S)
                    .onGloballyPositioned { panelLeft = it.boundsInWindow().left }
                    .glass(bubble, GlassElevation.Card)
                    .padding(
                        start = GlassTokens.Space.S,
                        top = GlassTokens.Space.S + GlassTokens.Editor.RibbonPointerHeight,
                        end = GlassTokens.Space.S,
                        bottom = GlassTokens.Space.S,
                    )
                    // El panel mide lo que sus opciones, hasta un tope; el cambio de alto se anima.
                    .animateContentSize(settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold))
                    .heightIn(max = maxHeight + GlassTokens.Size.Touch),
            ) {
                val page = ribbon.page
                // El menú de la pestaña empieza en su primer nivel cada vez que se cambia de pestaña.
                val menu = remember(ribbon.tab) { RibbonMenu(active = ribbon.tab.hasMenu()) }
                val pinned = page == null && ribbon.tab == RibbonTab.HOME
                val submenu = page == null && menu.active && menu.openId != null
                if (page != null) PageHeader(page.title, onBack = ribbon::closePage)
                if (submenu) PageHeader(menu.openTitle, onBack = menu::close)
                if (pinned) HomePinned(host)
                // Cada pestaña y cada subpágina empiezan arriba.
                key(ribbon.tab, page, menu.openId) {
                    val content = rememberScrollState()
                    Column(
                        modifier = Modifier
                            // Se queda con lo que dejen la cabecera o las filas fijas.
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .fadeBottom(content)
                            .verticalScroll(content),
                        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
                    ) {
                        if (page != null) {
                            PageContent(host, page)
                        } else {
                            CompositionLocalProvider(LocalRibbonMenu provides menu) {
                                TabContent(host, ribbon.tab, zoomIndicator, onZoomIndicator)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** En una subpágina, su nombre y cómo volver. */
@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(AmarantoIcons.Back, "Volver", onClick = onBack)
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = LocalGlassPalette.current.content,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = GlassTokens.Space.S)
                .semantics { heading() },
        )
    }
}

@Composable
private fun TabContent(
    host: EditorHost,
    tab: RibbonTab,
    zoomIndicator: Boolean,
    onZoomIndicator: (Boolean) -> Unit,
) {
    when (tab) {
        RibbonTab.HOME -> HomeTab(host)
        RibbonTab.INSERT -> InsertTab(host)
        RibbonTab.DESIGN -> DesignTab(host)
        RibbonTab.LAYOUT -> LayoutTab(host)
        RibbonTab.REVIEW -> ReviewTab(host)
        RibbonTab.VIEW -> ViewTab(host, zoomIndicator, onZoomIndicator)
        RibbonTab.FIGURE -> FigureTab(host)
        RibbonTab.TABLE -> TableTab(host)
    }
}

@Composable
private fun PageContent(host: EditorHost, page: RibbonPage) {
    val done: () -> Unit = host.ui.ribbon::closePage
    when (page) {
        RibbonPage.FONT -> FontPage(host, done)
        RibbonPage.TEXT_COLOR -> TextColorPage(host, done)
        RibbonPage.HIGHLIGHT -> HighlightPage(host, done)
        RibbonPage.CELL_SHADING -> CellShadingPage(host, done)
        RibbonPage.PARAGRAPH_SHADING -> ParagraphShadingPage(host, done)
        RibbonPage.BORDER_COLOR -> BorderColorPage(host, done)
        RibbonPage.SHAPE_STROKE -> ShapeStrokePage(host, done)
        RibbonPage.SHAPE_FILL -> ShapeFillPage(host, done)
        RibbonPage.SHAPE_FILL_END -> ShapeGradientEndPage(host, done)
        RibbonPage.SHAPE_FILL_MID -> ShapeGradientMidPage(host, done)
        RibbonPage.TABLE_STYLES -> TableStylesPage(host)
        RibbonPage.SYMBOLS -> SymbolGrid(host)
        RibbonPage.DATE -> DatePage(host, done)
    }
}
