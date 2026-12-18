package com.amaranto.feature.editor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.text.Equations

/** Escribir una ecuación con el teclado normal y ver cómo queda antes de insertarla. */
@Composable
fun EquationSheet(host: EditorHost) {
    val ui = host.ui
    GlassSheet(
        visible = ui.dialog == EditorDialog.EQUATION,
        title = "Insertar ecuación",
        onDismiss = { ui.dialog = null },
    ) {
        val field = remember { TextFieldState() }
        GlassTextField(field, "Ej. x^2 + sqrt(9) <= pi")
        for (row in Keys.chunked(5)) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(com.amaranto.core.designsystem.tokens.GlassTokens.Space.Xs),
            ) {
                for (key in row) {
                    com.amaranto.core.designsystem.components.GlassChip(key, selected = false, onClick = { field.edit { append(key) } })
                }
            }
        }
        val result = Equations.format(field.text.toString())
        if (result.isBlank()) {
            SheetNote("Potencia: x^2 · Subíndice: H_2O · Raíz: sqrt · Griegas: pi, alfa, beta · Signos: <=, >=, !=, +-, ->")
        } else {
            SheetNote("Queda así:  $result")
            SheetAction(AmarantoIcons.Check, "Insertar", {
                host.run("edicion.escribirTexto", CommandArgs.Text(result))
                ui.dialog = null
            })
        }
    }
}

/** Signos de uso común que se agregan con un toque al final de la ecuación. */
private val Keys = listOf("π", "√", "∑", "∫", "∞", "±", "×", "÷", "≤", "≥", "≠", "≈", "°", "²", "³", "½", "α", "β", "θ", "Δ")
