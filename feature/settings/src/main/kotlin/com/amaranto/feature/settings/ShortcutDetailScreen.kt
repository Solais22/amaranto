package com.amaranto.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Qué hace un atajo y cómo se usa, con su dibujo, sus teclas, un consejo y sus variaciones. */
@Composable
fun ShortcutDetailScreen(id: String, onBack: () -> Unit) {
    val palette = LocalGlassPalette.current
    val shortcut = shortcutById(id)
    GlassScaffold(
        title = shortcut?.title ?: "Atajo",
        navigationIcon = { BackButton(onBack) },
    ) {
        if (shortcut == null) {
            item(key = "falta") {
                Text(
                    "Este atajo ya no existe.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.content,
                )
            }
            return@GlassScaffold
        }
        item(key = "dibujo") {
            GlassCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
                ) {
                    ShortcutArt(shortcut, GlassTokens.Size.ShortcutHero, GlassTokens.Size.ShortcutHeroIcon)
                    Text(
                        shortcut.summary,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.content,
                    )
                    shortcut.combos.forEach { keys -> KeyCombo(keys) }
                }
            }
        }
        item(key = "que") {
            Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
                SectionLabel("¿Qué hace este atajo?")
                Text(
                    shortcut.what,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.content,
                )
            }
        }
        item(key = "como") {
            Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
                SectionLabel("Cómo funciona")
                shortcut.steps.forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
                        Text(
                            "${index + 1}.",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.accent,
                        )
                        Text(step, style = MaterialTheme.typography.bodyLarge, color = palette.content)
                    }
                }
            }
        }
        item(key = "consejo") {
            Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
                SectionLabel("Consejo útil")
                GlassCard {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            AmarantoIcons.Info,
                            contentDescription = null,
                            modifier = Modifier.size(GlassTokens.Size.IconLarge),
                            tint = palette.accent,
                        )
                        Text(shortcut.tip, style = MaterialTheme.typography.bodyMedium, color = palette.content)
                    }
                }
            }
        }
        if (shortcut.variations.isNotEmpty()) {
            item(key = "variaciones") {
                Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S)) {
                    SectionLabel("Variaciones")
                    shortcut.variations.forEach { variation ->
                        Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                            KeyCombo(variation.keys)
                            Text(
                                variation.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.contentSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
