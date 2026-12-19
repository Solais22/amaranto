package com.amaranto.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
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

/** Cuántas combinaciones se enseñan en cada fila de la lista; el resto está en el detalle. */
private const val CombosInRow = 2

/**
 * Lista de atajos de teclado y de ratón, por apartados. Tocar uno abre su explicación
 * ([onOpen] recibe su id).
 */
@Composable
fun ShortcutsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val palette = LocalGlassPalette.current
    GlassScaffold(
        title = "Atajos de teclado",
        navigationIcon = { BackButton(onBack) },
    ) {
        item(key = "intro") {
            GlassCard {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        AmarantoIcons.Keyboard,
                        contentDescription = null,
                        modifier = Modifier.size(GlassTokens.Size.IconLarge),
                        tint = palette.contentSecondary,
                    )
                    Text(
                        text = "Conecta un teclado físico por Bluetooth o cable para usar combinaciones " +
                            "rápidas, y un ratón para desplazarte y hacer zoom. En un teclado de Mac, " +
                            "la tecla Cmd o la tecla Control sirven donde dice Ctrl.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.content,
                    )
                }
            }
        }
        ShortcutGroup.entries.forEach { group ->
            val shortcuts = ShortcutCatalog.filter { it.group == group }
            item(key = "grupo-${group.name}") { SectionLabel(group.title) }
            shortcuts.forEach { shortcut ->
                item(key = shortcut.id) {
                    ShortcutRow(shortcut, onClick = { onOpen(shortcut.id) })
                }
            }
        }
    }
}

@Composable
private fun ShortcutRow(shortcut: Shortcut, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    GlassCard(onClick = onClick, description = "${shortcut.title}: ${shortcut.summary}") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            ) {
                Text(shortcut.title, style = MaterialTheme.typography.titleMedium, color = palette.content)
                Text(shortcut.summary, style = MaterialTheme.typography.bodySmall, color = palette.contentSecondary)
                shortcut.combos.take(CombosInRow).forEach { keys -> KeyCombo(keys) }
                val extra = shortcut.combos.size - CombosInRow
                if (extra > 0) {
                    Text(
                        if (extra == 1) "y 1 combinación más" else "y $extra combinaciones más",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentSecondary,
                    )
                }
            }
            ShortcutArt(shortcut, GlassTokens.Size.ShortcutTile, GlassTokens.Size.ShortcutTileIcon)
        }
    }
}
