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

/** Antes de editar un documento que llegó de otra app: se trabaja con la copia y el original no cambia. */
@Composable
fun OriginalDialog(
    visible: Boolean,
    onEditCopy: () -> Unit,
    onCancel: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    GlassDialog(visible = visible, title = "Editar una copia", onDismiss = onCancel) {
        Text(
            text = "Este documento se abrió desde otra app. Amaranto guardó una copia y es la que se edita: tu archivo original no se modifica nunca. Si quieres conservar también esta versión sin cambios, duplícala antes desde la lista de documentos.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.contentSecondary,
            textAlign = TextAlign.Center,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
        ) {
            GlassButton("Editar la copia", onEditCopy, Modifier.fillMaxWidth(), primary = true)
            GlassButton("Ahora no", onCancel, Modifier.fillMaxWidth())
        }
    }
}
