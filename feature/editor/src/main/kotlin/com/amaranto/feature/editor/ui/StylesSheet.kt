package com.amaranto.feature.editor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.style.canDeleteStyle
import com.amaranto.core.model.style.StyleCatalog
import com.amaranto.core.model.style.StyleType

/**
 * Panel de estilos: todos los que se pueden aplicar, con el actual marcado, y lo necesario para
 * crear un estilo nuevo desde lo que hay seleccionado o actualizar uno con el formato de ahora.
 */
@Composable
fun StylesSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.STYLES,
        title = "Estilos",
        onDismiss = dismiss,
    ) {
        val name = remember { TextFieldState() }
        var message by remember { mutableStateOf<String?>(null) }
        val sheet = host.observe { state.document.styles }
        val paragraphId = host.state("estilo.aplicar").value
        val characterId = host.observe { state.caretFormat()?.styleId }

        fun create(command: String, problem: String) {
            if (host.run(command, CommandArgs.Text(name.text.toString()))) {
                name.edit { replace(0, length, "") }
                message = null
            } else {
                message = problem
            }
        }

        SheetNote("Da formato al texto, escribe un nombre y crea un estilo con ese aspecto.")
        GlassTextField(name, "Nombre del estilo")
        message?.let { SheetNote(it) }
        SheetAction(
            AmarantoIcons.Styles,
            "Crear estilo de párrafo desde este párrafo",
            { create("estilo.crearDeParrafo", "Escribe un nombre para el estilo.") },
        )
        SheetAction(
            AmarantoIcons.Text,
            "Crear estilo de carácter desde la selección",
            { create("estilo.crearDeCaracter", "Escribe un nombre y da formato al texto (negrita, color…) antes de crearlo.") },
        )
        SheetAction(AmarantoIcons.FormatClear, "Quitar el estilo de carácter", { host.run("estilo.quitarCaracter") })

        paragraphId?.let { id -> sheet[id] }?.let { style ->
            SheetAction(
                AmarantoIcons.Save,
                "Actualizar «${style.name}» con el formato de este párrafo",
                { host.run("estilo.redefinir", CommandArgs.Text(style.id)) },
            )
        }
        characterId?.let { id -> sheet[id] }?.let { style ->
            SheetAction(
                AmarantoIcons.Save,
                "Actualizar «${style.name}» con el formato de la selección",
                { host.run("estilo.redefinir", CommandArgs.Text(style.id)) },
            )
        }

        listOfNotNull(paragraphId, characterId).filter(::canDeleteStyle).forEach { id ->
            sheet[id]?.let { style ->
                SheetAction(
                    AmarantoIcons.Close,
                    "Eliminar el estilo «${style.name}»",
                    { host.run("estilo.eliminar", CommandArgs.Text(style.id)) },
                )
            }
        }

        SheetNote("Estilos de párrafo")
        StyleCatalog.available(sheet, StyleType.PARAGRAPH).forEach { style ->
            SheetAction(
                AmarantoIcons.Styles,
                style.name,
                { host.run("estilo.aplicar", CommandArgs.Text(style.id)) },
                selected = style.id == paragraphId,
            )
        }
        SheetNote("Estilos de carácter")
        StyleCatalog.available(sheet, StyleType.CHARACTER).forEach { style ->
            SheetAction(
                AmarantoIcons.Text,
                style.name,
                { host.run("estilo.aplicar", CommandArgs.Text(style.id)) },
                selected = style.id == characterId,
            )
        }
    }
}
