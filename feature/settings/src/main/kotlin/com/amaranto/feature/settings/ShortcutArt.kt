package com.amaranto.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Colores de un cuadro: de arriba a abajo del degradado y el de la tinta del dibujo. */
private class TileColors(val top: Color, val bottom: Color, val ink: Color)

private val Tiles = listOf(
    TileColors(Color(0xFFFFE3EC), Color(0xFFFFC9DA), Color(0xFFB03A66)),
    TileColors(Color(0xFFD9F3E6), Color(0xFFB8E6CF), Color(0xFF2E7D58)),
    TileColors(Color(0xFFFFF0CF), Color(0xFFFFE0A0), Color(0xFF9A6B10)),
    TileColors(Color(0xFFE6DEFF), Color(0xFFCFC3FA), Color(0xFF5B4BB0)),
    TileColors(Color(0xFFD8ECFF), Color(0xFFB7D9FA), Color(0xFF2F68A8)),
)

private const val CornerDivisor = 5
private const val SparkleAlpha = 0.45f

/** El dibujo de un atajo: un cuadro de color con su icono y unos destellos. */
@Composable
internal fun ShortcutArt(shortcut: Shortcut, side: Dp, iconSize: Dp, modifier: Modifier = Modifier) {
    val colors = Tiles[shortcut.tile % Tiles.size]
    Box(
        modifier = modifier
            .size(side)
            .clip(RoundedCornerShape(side / CornerDivisor))
            .background(Brush.verticalGradient(listOf(colors.top, colors.bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val unit = this.size.minDimension
            val tint = colors.ink.copy(alpha = SparkleAlpha)
            sparkle(Offset(this.size.width * 0.2f, this.size.height * 0.22f), unit * 0.08f, tint)
            sparkle(Offset(this.size.width * 0.82f, this.size.height * 0.28f), unit * 0.055f, tint)
            sparkle(Offset(this.size.width * 0.76f, this.size.height * 0.8f), unit * 0.07f, tint)
        }
        Icon(shortcut.icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = colors.ink)
    }
}

/** Un destello de cuatro puntas. */
private fun DrawScope.sparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

/** Una tecla dibujada. */
@Composable
internal fun KeyCap(label: String) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .heightIn(min = GlassTokens.Size.KeyCap)
            .widthIn(min = GlassTokens.Size.KeyCap)
            .glass(RoundedCornerShape(GlassTokens.Radius.GroupInner), GlassElevation.Flat)
            .padding(horizontal = GlassTokens.Space.S),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = palette.content, maxLines = 1)
    }
}

/** Una combinación de teclas: cada tecla en su cuadro y un «+» entre ellas. */
@Composable
internal fun KeyCombo(keys: List<String>, modifier: Modifier = Modifier) {
    val secondary = LocalGlassPalette.current.contentSecondary
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        keys.forEachIndexed { index, key ->
            if (index > 0) Text("+", style = MaterialTheme.typography.bodyMedium, color = secondary)
            KeyCap(key)
        }
    }
}
