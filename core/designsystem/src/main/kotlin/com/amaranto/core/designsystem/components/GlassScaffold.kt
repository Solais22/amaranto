package com.amaranto.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.glass.BackdropConsumer
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.backdropSource
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.glass.rememberBackdropState
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens

/**
 * Estructura común de las pantallas: fondo, lista con rebote, título grande que se
 * contrae de forma continua y barra superior que gana desenfoque poco a poco.
 *
 * [header] sustituye al encabezado estándar. [overlay] es el lugar de las hojas.
 */
@Composable
fun GlassScaffold(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    overlay: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val settings = LocalGlassSettings.current
    val backdrop = rememberBackdropState()
    val distance = with(LocalDensity.current) { GlassTokens.Scroll.TitleCollapseDistance.toPx() }
    val collapse = remember(listState, distance) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / distance).coerceIn(0f, 1f)
            }
        }
    }
    val collapsed by remember(collapse) { derivedStateOf { collapse.value > GlassTokens.Fraction.TitleCollapsedAt } }

    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomBars = LocalBottomBarPadding.current

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .backdropSource(backdrop),
        ) {
            GlassBackground(Modifier.matchParentSize())
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = GlassTokens.Size.MaxContentWidth)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = GlassTokens.Space.M,
                    end = GlassTokens.Space.M,
                    top = statusBar + GlassTokens.Space.M,
                    bottom = navigationBar + bottomBars + GlassTokens.Space.L,
                ),
                verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
            ) {
                item(key = "encabezado", contentType = "encabezado") {
                    Box(
                        Modifier.graphicsLayer {
                            val fraction = collapse.value
                            // Se apaga a mitad de camino: así no convive con la barra que aparece.
                            alpha = (1f - fraction * HeaderFadeSpeed).coerceAtLeast(0f)
                            scaleX = 1f - fraction * GlassTokens.Fraction.TitleShrink
                            scaleY = 1f - fraction * GlassTokens.Fraction.TitleShrink
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                    ) {
                        if (header != null) {
                            header()
                        } else {
                            LargeHeader(title, navigationIcon, actions)
                        }
                    }
                }
                content()
            }
        }

        BackdropConsumer(backdrop) {
            CollapsedBar(
                title = title,
                collapse = collapse,
                showContent = collapsed,
                navigationIcon = navigationIcon,
                actions = actions,
                enterSpec = settings.fadeSpec(),
            )
            Box(Modifier.fillMaxSize()) { overlay() }
        }
    }
}

@Composable
private fun LargeHeader(
    title: String,
    navigationIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.M)) {
        navigationIcon?.invoke()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            actions()
        }
    }
}

@Composable
private fun CollapsedBar(
    title: String,
    collapse: State<Float>,
    showContent: Boolean,
    navigationIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    enterSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float>,
) {
    Box(Modifier.fillMaxWidth()) {
        // El fondo desenfocado aparece en proporción al desplazamiento.
        Box(
            Modifier
                .matchParentSize()
                // Más ancha que la pantalla por los dos lados: las esquinas redondeadas quedan fuera
                // y no dejan una punta en el borde al desplazar.
                .layout { measurable, constraints ->
                    val extra = GlassTokens.Radius.Bar.roundToPx()
                    val width = constraints.maxWidth + 2 * extra
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
                }
                // El vidrio entra solo en la segunda mitad: antes dejaba un recuadro tenue sobre los botones.
                .graphicsLayer { alpha = ((collapse.value - BarFadeStart) / (1f - BarFadeStart)).coerceIn(0f, 1f) }
                .glass(
                    shape = RoundedCornerShape(
                        bottomStart = GlassTokens.Radius.Bar,
                        bottomEnd = GlassTokens.Radius.Bar,
                    ),
                    elevation = GlassElevation.Floating,
                ),
        )
        Box(
            Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(GlassTokens.Size.TopBar),
        ) {
            AnimatedVisibility(
                visible = showContent,
                enter = fadeIn(enterSpec),
                exit = fadeOut(enterSpec),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = GlassTokens.Space.M),
                    horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    navigationIcon?.invoke()
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    actions()
                }
            }
        }
    }
}

/** El encabezado grande se apaga al doble de ritmo que el desplazamiento. */
private const val HeaderFadeSpeed = 2f

/** Desde qué punto del desplazamiento empieza a verse el vidrio de la barra superior. */
private const val BarFadeStart = 0.5f
