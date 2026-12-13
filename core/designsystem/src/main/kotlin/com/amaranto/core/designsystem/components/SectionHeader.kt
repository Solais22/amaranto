package com.amaranto.core.designsystem.components

import androidx.compose.foundation.shape.CircleShape
import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Título de sección con una acción opcional a la derecha ("Ver todo"). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (actionLabel != null) {
            Box(
                modifier = Modifier
                    .shapedPressClickable(CircleShape, onClick = onAction, onClickLabel = "$actionLabel: $title")
                    .heightIn(min = GlassTokens.Size.Touch)
                    .padding(start = GlassTokens.Space.M),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalGlassPalette.current.contentSecondary,
                )
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun SectionHeaderPreview() = GlassPreview {
    SectionHeader(title = "Recientes", actionLabel = "Ver todo")
}
