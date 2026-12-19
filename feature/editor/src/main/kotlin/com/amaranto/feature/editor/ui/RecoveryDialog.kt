package com.amaranto.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.amaranto.core.designsystem.components.GlassButton
import com.amaranto.core.designsystem.components.GlassDialog
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens

/** Ofrece recuperar lo escrito la última vez, que no llegó a guardarse. */
@Composable
fun RecoveryDialog(
    visible: Boolean,
    onRestore: () -> Unit,
    onDiscard: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    GlassDialog(visible = visible, title = "Cambios sin guardar", onDismiss = onDiscard) {
        Text(
            text = "La última vez saliste sin guardar cambios en este documento. ¿Quieres recuperarlos?",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.contentSecondary,
            textAlign = TextAlign.Center,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
        ) {
            GlassButton("Recuperar", onRestore, Modifier.fillMaxWidth(), primary = true)
            GlassButton("Descartar", onDiscard, Modifier.fillMaxWidth())
        }
    }
}
