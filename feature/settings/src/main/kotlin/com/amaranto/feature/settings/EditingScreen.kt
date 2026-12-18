package com.amaranto.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassDivider
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.components.ToggleRow
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.data.preferences.SpellLanguage

@Composable
fun EditingScreen(
    onBack: () -> Unit,
    viewModel: EditingViewModel = hiltViewModel(),
) {
    val editing by viewModel.editing.collectAsStateWithLifecycle()
    val secondary = LocalGlassPalette.current.contentSecondary

    GlassScaffold(
        title = "Edición",
        navigationIcon = { BackButton(onBack) },
    ) {
        val current = editing ?: return@GlassScaffold
        item(key = "escritura") {
            GlassCard {
                ToggleRow(
                    title = "Autocorrección",
                    checked = current.autocorrect,
                    onCheckedChange = { value -> viewModel.update { it.copy(autocorrect = value) } },
                )
                GlassDivider()
                ToggleRow(
                    title = "Escritura inteligente (comillas curvas, raya, …)",
                    checked = current.smartTyping,
                    onCheckedChange = { value -> viewModel.update { it.copy(smartTyping = value) } },
                )
                GlassDivider()
                ToggleRow(
                    title = "Corrector ortográfico sin conexión",
                    checked = current.offlineSpellCheck,
                    onCheckedChange = { value ->
                        viewModel.update { it.copy(offlineSpellCheck = value) }
                    },
                )
            }
        }
        item(key = "guardado") {
            GlassCard {
                ToggleRow(
                    title = "Guardar a mano",
                    checked = current.manualSave,
                    onCheckedChange = { value -> viewModel.update { it.copy(manualSave = value) } },
                )
            }
        }
        item(key = "nota-guardado") {
            Text(
                text = "Con «Guardar a mano» el documento no se escribe mientras editas: se guarda con " +
                    "Ctrl+S o al elegir «Guardar» al salir. Si Android cierra la app antes, los cambios " +
                    "sin guardar se pierden.",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
        item(key = "rotulo-idioma") { SectionLabel("Idioma del documento") }
        SpellLanguage.entries.forEach { language ->
            item(key = language.name) {
                SheetAction(
                    icon = AmarantoIcons.Text,
                    label = language.label,
                    selected = current.language == language,
                    onClick = { viewModel.update { it.copy(language = language) } },
                )
            }
        }
        item(key = "nota") {
            Text(
                text = "La autocorrección arregla erratas comunes, las dos mayúsculas iniciales y la " +
                    "mayúscula al empezar una oración, según el idioma del documento.",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
    }
}
