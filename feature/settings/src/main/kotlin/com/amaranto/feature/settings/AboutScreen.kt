package com.amaranto.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassAvatar
import com.amaranto.core.designsystem.components.GlassCard
import com.amaranto.core.designsystem.components.GlassDivider
import com.amaranto.core.designsystem.components.GlassScaffold
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.data.preferences.AccentChoice

private data class Credit(val name: String, val role: String)

private val Credits = listOf(
    Credit("Amaranto", "Diseño y desarrollo de la app"),
    Credit("WordCraft (storytold)", "Referencia de qué funciones existen en un procesador de textos; el código y los nombres son propios"),
)

/** Bibliotecas incluidas en la app. Todas se publican con la licencia Apache 2.0. */
private val Libraries = listOf(
    "Kotlin y kotlinx.coroutines" to "JetBrains",
    "Jetpack Compose y Material 3" to "Android Open Source Project",
    "AndroidX (Activity, Lifecycle, Navigation, DataStore)" to "Android Open Source Project",
    "Dagger y Hilt" to "Google",
    "Haze" to "Chris Banes",
)

/** El logo del color de [accent]. */
private fun logoFor(accent: AccentChoice): Int = when (accent) {
    AccentChoice.Red -> R.drawable.logo_amaranto_red
    AccentChoice.Orange -> R.drawable.logo_amaranto_orange
    AccentChoice.Green -> R.drawable.logo_amaranto_green
    AccentChoice.Sky -> R.drawable.logo_amaranto_sky
    AccentChoice.Violet -> R.drawable.logo_amaranto_violet
    AccentChoice.Purple -> R.drawable.logo_amaranto_purple
    AccentChoice.Pink -> R.drawable.logo_amaranto_pink
}

@Composable
fun AboutScreen(
    versionName: String,
    onBack: () -> Unit,
    appearanceModel: AppearanceViewModel = hiltViewModel(),
) {
    // El logo toma el color de acento elegido, como el icono de la app.
    val appearance by appearanceModel.appearance.collectAsStateWithLifecycle()
    val accent = appearance?.accent ?: AccentChoice.Violet
    var showLicense by rememberSaveable { mutableStateOf(false) }
    val secondary = LocalGlassPalette.current.contentSecondary

    GlassScaffold(
        title = "Acerca de",
        navigationIcon = { BackButton(onBack) },
        overlay = {
            GlassSheet(
                visible = showLicense,
                title = "Licencia Apache 2.0",
                onDismiss = { showLicense = false },
            ) {
                LicenseText()
            }
        },
    ) {
        item(key = "version") {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
                ) {
                    Image(
                        painter = painterResource(logoFor(accent)),
                        contentDescription = "Icono de Amaranto",
                        modifier = Modifier.size(GlassTokens.Size.AboutLogo),
                    )
                    Column {
                        Text("Amaranto", style = MaterialTheme.typography.titleLarge)
                        Text("Versión $versionName", style = MaterialTheme.typography.bodyMedium, color = secondary)
                    }
                }
            }
        }
        item(key = "rotulo-creditos") { SectionLabel("Créditos") }
        Credits.forEach { credit ->
            item(key = credit.name) { CreditCard(credit) }
        }
        item(key = "rotulo-gracias") { SectionLabel("Agradecimientos") }
        item(key = "gracias") {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    text = "Gracias a quienes prueban Amaranto y a las comunidades que mantienen " +
                        "las bibliotecas de código abierto que usa.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        item(key = "rotulo-licencias") { SectionLabel("Licencias de código abierto") }
        item(key = "licencias") {
            GlassCard(Modifier.fillMaxWidth()) {
                Libraries.forEachIndexed { index, (library, author) ->
                    if (index > 0) GlassDivider()
                    Column(Modifier.padding(vertical = GlassTokens.Space.S)) {
                        Text(library, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$author · Apache 2.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondary,
                        )
                    }
                }
            }
        }
        item(key = "texto-licencia") {
            SheetAction(
                icon = AmarantoIcons.Document,
                label = "Leer la licencia Apache 2.0",
                onClick = { showLicense = true },
            )
        }
    }
}

@Composable
private fun CreditCard(credit: Credit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.M),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassAvatar(name = credit.name, description = "Avatar de ${credit.name}")
            Column(Modifier.weight(1f)) {
                Text(credit.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = credit.role,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalGlassPalette.current.contentSecondary,
                )
            }
        }
    }
}

@Composable
private fun LicenseText() {
    val resources = LocalResources.current
    val text = remember(resources) {
        resources.openRawResource(R.raw.licencia_apache_2).bufferedReader().use { it.readText() }
    }
    Text(text, style = MaterialTheme.typography.bodySmall)
}
