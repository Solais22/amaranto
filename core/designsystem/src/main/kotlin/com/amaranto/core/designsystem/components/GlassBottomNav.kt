package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.themeSnapSpec
import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.MotionTokens
import kotlin.math.abs

data class GlassNavItem(val label: String, val icon: ImageVector)

/** Velocidad (posiciones por segundo) a la que la píldora alcanza su estiramiento máximo. */
private const val FullStretchVelocity = 10f

/**
 * Barra inferior flotante. La píldora de acento se desliza con un resorte, se estira
 * mientras viaja y el icono elegido da un pequeño salto.
 */
@Composable
fun GlassBottomNav(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val settings = LocalGlassSettings.current
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val position = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, settings.speed, settings.animationsRemoved) {
        position.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = settings.motionSpring(damping = MotionTokens.PillDamping),
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(GlassTokens.Radius.Bar), GlassElevation.Floating)
            .padding(GlassTokens.Space.S - GlassTokens.Space.Xxs)
            .height(GlassTokens.Size.NavItemHeight)
            .selectableGroup()
            // La posición se lee al dibujar: la animación no recompone la barra.
            .drawBehind {
                if (items.isEmpty()) return@drawBehind
                val itemWidth = size.width / items.size
                val speed = (abs(position.velocity) / FullStretchVelocity).coerceAtMost(1f)
                val width = itemWidth * (1f + speed * MotionTokens.PillMaxStretch)
                val ltrCenter = (position.value + 0.5f) * itemWidth
                val center = if (rightToLeft) size.width - ltrCenter else ltrCenter
                val corner = CornerRadius(size.height / 2f)
                val glow = GlassTokens.Space.Xs.toPx()

                drawRoundRect(
                    color = palette.accent.copy(alpha = GlassTokens.Alpha.SelectedGlow / 2f),
                    topLeft = Offset(center - width / 2f - glow, -glow / 2f),
                    size = Size(width + glow * 2f, size.height + glow),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = palette.accent,
                    topLeft = Offset(center - width / 2f, 0f),
                    size = Size(width, size.height),
                    cornerRadius = corner,
                )
            },
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            NavItem(
                item = item,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NavItem(
    item: GlassNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val settings = LocalGlassSettings.current
    val pop = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }
    var pops by remember { mutableIntStateOf(0) }

    LaunchedEffect(selected) {
        if (selected && !wasSelected) pops++
        wasSelected = selected
    }
    LaunchedEffect(pops) {
        if (pops == 0) return@LaunchedEffect
        val spec = settings.motionSpring<Float>(
            damping = MotionTokens.PillDamping,
            stiffness = MotionTokens.StiffnessMedium,
        )
        pop.animateTo(MotionTokens.IconPopPeak, spec)
        pop.animateTo(1f, spec)
    }

    val color by animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.contentSecondary,
        animationSpec = themeSnapSpec(settings.fadeSpec()),
        label = "navegacion",
    )

    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressClickable(onClick = onClick, role = Role.Tab, interactionSource = source, showRipple = false)
            .semantics { this.selected = selected }
            .height(GlassTokens.Size.NavItemHeight)
            .shapedRipple(source, RoundedCornerShape(GlassTokens.Radius.Bar)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            modifier = Modifier
                .size(GlassTokens.Size.Icon)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
            tint = color,
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@LightDarkPreviews
@Composable
private fun GlassBottomNavPreview() = GlassPreview {
    GlassBottomNav(
        items = listOf(
            GlassNavItem("Inicio", AmarantoIcons.Home),
            GlassNavItem("Biblioteca", AmarantoIcons.Grid),
            GlassNavItem("Plantillas", AmarantoIcons.Document),
            GlassNavItem("Ajustes", AmarantoIcons.Settings),
        ),
        selectedIndex = 0,
        onSelect = {},
    )
}
