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

/** Pregunta qué hacer con los cambios al salir de un documento que se editó. */
@Composable
fun ExitDialog(
    visible: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    GlassDialog(visible = visible, title = "Se realizaron modificaciones", onDismiss = onCancel) {
        Text(
            text = "Se realizaron modificaciones en el documento antes de salir. ¿Desea guardarlas?",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.contentSecondary,
            textAlign = TextAlign.Center,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
        ) {
            GlassButton("Guardar", onSave, Modifier.fillMaxWidth(), primary = true)
            GlassButton("No guardar", onDiscard, Modifier.fillMaxWidth())
            GlassButton("Cancelar", onCancel, Modifier.fillMaxWidth())
        }
    }
}
