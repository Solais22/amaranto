package com.amaranto.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SettingsRow
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.components.groupShape
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.staggeredAppear
import com.amaranto.core.designsystem.tokens.GlassTokens

private enum class SettingsSheet { None, Name, Support }

private data class Entry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

/**
 * Raíz de Ajustes. [onOpenLab] es nulo en las versiones publicadas: el laboratorio de
 * movimiento solo existe en las compilaciones de depuración.
 */
@Composable
fun SettingsScreen(
    onOpenAppearance: () -> Unit,
    onOpenEditing: () -> Unit,
    onOpenShortcuts: () -> Unit,
    onOpenSaving: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLab: (() -> Unit)?,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(SettingsSheet.None) }
    val name = rememberTextFieldState()

    val groups = buildList {
        add(
            listOf(
                Entry(AmarantoIcons.Palette, "Apariencia", "Estilo, colores y animaciones", onOpenAppearance),
                Entry(AmarantoIcons.Text, "Edición", "Autocorrección, idioma y ortografía", onOpenEditing),
                Entry(AmarantoIcons.Keyboard, "Atajos de teclado", "Combinaciones para teclado y ratón", onOpenShortcuts),
            ),
        )
        add(
            listOf(
                Entry(AmarantoIcons.Save, "Guardado y archivos", "Guardado automático y formatos", onOpenSaving),
                Entry(
                    AmarantoIcons.Cloud,
                    "Copia de seguridad y restauración",
                    "Protege tus documentos",
                    onOpenBackup,
                ),
            ),
        )
        add(
            listOf(
                Entry(AmarantoIcons.Logs, "Registros", "Actividad y errores de la app", onOpenLogs),
                Entry(AmarantoIcons.Star, "Novedades", "Lo nuevo de cada versión y buscar actualizaciones", onOpenWhatsNew),
                Entry(AmarantoIcons.Info, "Acerca de", "Versión, créditos y licencias", onOpenAbout),
            ),
        )
        if (onOpenLab != null) {
            add(
                listOf(
                    Entry(
                        AmarantoIcons.Chart,
                        "Laboratorio de movimiento",
                        "Solo en depuración: rebote, píldora y deslizadores",
                        onOpenLab,
                    ),
                ),
            )
        }
    }

    GlassScaffold(
        title = "Ajustes",
        overlay = {
            GlassSheet(
                visible = sheet == SettingsSheet.Name,
                title = "Tu nombre",
                onDismiss = { sheet = SettingsSheet.None },
            ) {
                val save: () -> Unit = {
                    val newName = name.text.toString()
                    if (newName.isNotBlank()) {
                        viewModel.rename(newName)
                        sheet = SettingsSheet.None
                    }
                }
                GlassTextField(
                    state = name,
                    placeholder = "Nombre",
                    imeAction = ImeAction.Done,
                    onImeAction = save,
                    modifier = Modifier.fillMaxWidth(),
                )
                SheetAction(AmarantoIcons.Check, "Guardar", onClick = save)
            }
            GlassSheet(
                visible = sheet == SettingsSheet.Support,
                title = "Apoya el desarrollo",
                onDismiss = { sheet = SettingsSheet.None },
            ) {
                Text(
                    text = "Aún no hay un canal de apoyo configurado.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        },
    ) {
        profile?.let { current ->
            item(key = "perfil") {
                ProfileCard(
                    name = current.name,
                    onEdit = {
                        name.setTextAndPlaceCursorAtEnd(current.name)
                        sheet = SettingsSheet.Name
                    },
                )
            }
        }
        groups.forEachIndexed { groupIndex, entries ->
            item(key = "grupo-$groupIndex") {
                Column(
                    modifier = Modifier.staggeredAppear(groupIndex),
                    verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
                ) {
                    entries.forEachIndexed { index, entry ->
                        SettingsRow(
                            icon = entry.icon,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            shape = groupShape(index, entries.size),
                            onClick = entry.onClick,
                        )
                    }
                }
            }
        }
        if (profile?.supportBarDismissed == false) {
            item(key = "apoyo") {
                SupportBar(
                    onClick = { sheet = SettingsSheet.Support },
                    onDismiss = viewModel::dismissSupportBar,
                )
            }
        }
    }
}
