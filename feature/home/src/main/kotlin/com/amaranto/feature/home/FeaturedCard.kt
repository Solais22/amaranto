package com.amaranto.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import com.amaranto.core.designsystem.components.DocumentThumbnail
import com.amaranto.core.designsystem.components.GlassBadge
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.documentSharedKey
import com.amaranto.core.designsystem.motion.sharedDocument
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.ui.tint
import com.amaranto.data.model.DocumentSummary

internal const val FeaturedOrigin = "inicio-destacado"

/** Tarjeta "Sugerido": marco de vidrio con degradado y una hoja ilustrada. */
@Composable
internal fun FeaturedCard(
    document: DocumentSummary,
    detail: String,
    pinned: Boolean,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.sharedDocument(documentSharedKey(FeaturedOrigin, document.id)),
        shape = RoundedCornerShape(GlassTokens.Radius.CardLarge),
        onClick = onOpen,
        contentPadding = PaddingValues(GlassTokens.Space.S),
    ) {
        // El degradado es siempre oscuro: el texto va en blanco en cualquier tema.
        CompositionLocalProvider(LocalContentColor provides GlassTokens.Colors.OnDark) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            listOf(
                                LocalGlassPalette.current.featuredStart,
                                LocalGlassPalette.current.featuredEnd,
                            ),
                        ),
                        shape = RoundedCornerShape(GlassTokens.Size.FeaturedInnerRadius),
                    )
                    .heightIn(min = GlassTokens.Size.FeaturedMinHeight)
                    .padding(GlassTokens.Space.M),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassBadge(if (pinned) "Fijado" else "Sugerido", color = GlassTokens.Colors.OnDark)
                        GlassIconButton(
                            icon = AmarantoIcons.More,
                            description = "Opciones del sugerido",
                            onClick = onMenu,
                            size = GlassTokens.Size.RoundButtonSmall,
                            elevation = GlassElevation.Flat,
                        )
                    }
                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = GlassTokens.Space.M),
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassTokens.Colors.OnDark.copy(alpha = GlassTokens.Alpha.ContentSecondary),
                        modifier = Modifier.padding(top = GlassTokens.Space.S),
                    )
                    GlassIconButton(
                        icon = AmarantoIcons.Reading,
                        description = "Abrir ${document.title}",
                        onClick = onOpen,
                        accented = true,
                        elevation = GlassElevation.Flat,
                    )
                }
                PaperIllustration(document)
            }
        }
    }
}

@Composable
private fun PaperIllustration(document: DocumentSummary) {
    val paper = DpSize(GlassTokens.Size.FeaturedPaperWidth, GlassTokens.Size.FeaturedPaperHeight)
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(GlassTokens.Size.FeaturedHalo)
                .background(
                    GlassTokens.Colors.GlassWhite.copy(alpha = GlassTokens.Alpha.FeaturedHalo),
                    CircleShape,
                ),
        )
        Box(
            Modifier
                .offset(x = GlassTokens.Space.M, y = -GlassTokens.Space.M)
                .size(paper)
                .background(
                    GlassTokens.Colors.GlassWhite.copy(alpha = GlassTokens.Alpha.PaperGhost),
                    RoundedCornerShape(GlassTokens.Radius.Thumbnail),
                ),
        )
        DocumentThumbnail(document.color.tint, size = paper)
    }
}
