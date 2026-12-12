package com.amaranto.core.designsystem.components

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Mini barra "Continuar editando" que flota sobre la barra inferior. */
@Composable
fun GlassMiniBar(
    title: String,
    tint: DocumentTint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "Continuar editando",
) {
    val palette = LocalGlassPalette.current
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick, onClickLabel = subtitle, interactionSource = source, showRipple = false)
            .glass(RoundedCornerShape(GlassTokens.Radius.Bar), GlassElevation.Floating)
            .shapedRipple(source, RoundedCornerShape(GlassTokens.Radius.Bar))
            .heightIn(min = GlassTokens.Size.MiniBarHeight)
            .padding(horizontal = GlassTokens.Space.M, vertical = GlassTokens.Space.Xs),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DocumentThumbnail(tint)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentSecondary,
                maxLines = 1,
            )
        }
        GlassIconButton(
            icon = AmarantoIcons.Edit,
            description = "Continuar editando $title",
            onClick = onClick,
            accented = true,
            size = GlassTokens.Size.RoundButtonSmall,
            elevation = GlassElevation.Flat,
        )
    }
}

@LightDarkPreviews
@Composable
private fun GlassMiniBarPreview() = GlassPreview {
    GlassMiniBar(title = "Informe final", tint = DocumentTint.Blue, onClick = {})
}
