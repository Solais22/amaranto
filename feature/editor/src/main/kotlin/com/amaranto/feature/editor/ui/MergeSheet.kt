package com.amaranto.feature.editor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.ImeAction
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.merge.DataTable
import com.amaranto.core.model.merge.EnvelopeSize
import com.amaranto.core.model.merge.Labels
import com.amaranto.core.model.merge.MailMerge
import com.amaranto.core.model.merge.MergeFields
import com.amaranto.core.model.merge.MergeJob
import com.amaranto.core.model.page.PageSize

/** Cuántos caracteres de la vista previa se enseñan. */
private const val PreviewLength = 400

/**
 * Combinar correspondencia: el documento abierto es la plantilla, con campos como «Nombre»; los datos
 * vienen de un archivo .csv y el resultado es un documento nuevo de cartas, etiquetas o sobres.
 */
@Composable
fun MergeSheet(host: EditorHost) {
    val ui = host.ui
    GlassSheet(
        visible = ui.dialog == EditorDialog.MERGE,
        title = "Combinar correspondencia",
        onDismiss = { ui.dialog = null },
    ) {
        SheetNote("Escribe el documento con campos como «Nombre» y elige un archivo de datos (.csv o Excel .xlsx): la primera fila son los nombres de las columnas.")
        val table = ui.merge.table
        SheetAction(
            AmarantoIcons.FolderOpen,
            if (table == null) "Elegir archivo de datos (.csv, .xlsx)" else "Cambiar el archivo de datos",
            ui.pickMergeData,
        )
        if (table != null) MergeBody(host, table)
    }
}

@Composable
private fun MergeBody(host: EditorHost, table: DataTable) {
    val ui = host.ui
    val merge = ui.merge
    val document = host.observe { state.document }
    val missing = remember(document, table) { MergeFields.missing(document, table) }
    val index = merge.preview.coerceIn(0, table.size - 1)
    val preview = remember(document, table, index) {
        MailMerge.preview(document, table, index).take(PreviewLength)
    }

    SheetNote("${merge.source}: ${table.size} registros y ${table.headers.size} columnas")

    SheetNote("Insertar un campo en el cursor")
    table.headers.forEach { header ->
        SheetAction(AmarantoIcons.Plus, MergeFields.token(header), {
            if (!host.run("correspondencia.insertarCampo", CommandArgs.Text(header))) {
                ui.notify("El documento no se puede editar")
            }
        })
    }
    SheetNote("Con «Campo:mayusculas», «Campo:minusculas» o «Campo:titulo» cambias las letras, y con «Campo|texto» pones ese texto si el dato está vacío.")
    if (missing.isNotEmpty()) {
        SheetNote("Estos campos no están en los datos y se quedarán como están: ${missing.joinToString()}")
    }

    SheetNote("Vista previa: registro ${index + 1} de ${table.size}")
    SheetNote(preview.ifBlank { "El documento está vacío." })
    SheetAction(AmarantoIcons.Backward, "Registro anterior", { merge.preview = (index - 1).coerceAtLeast(0) })
    SheetAction(AmarantoIcons.Forward, "Registro siguiente", { merge.preview = (index + 1).coerceAtMost(table.size - 1) })

    SheetNote("Registros que se combinan (vacío son todos, o por ejemplo 1-5, 8)")
    GlassTextField(merge.records, "Todos los registros", imeAction = ImeAction.Done)

    fun create(job: (List<Int>) -> MergeJob) {
        val records = MailMerge.parseRecords(merge.records.text.toString(), table.size)
        if (records == null) {
            ui.notify("Los registros no son válidos: usa números del 1 al ${table.size}, como 1-5, 8")
            return
        }
        ui.dialog = null
        ui.createMerge(job(records), table)
    }

    SheetNote("Cartas: una copia del documento por registro, cada una en su página")
    SheetAction(AmarantoIcons.Document, "Crear cartas", { create { MergeJob.Letters(it) } })

    SheetNote("Etiquetas: el texto del documento se repite en cada etiqueta")
    Labels.Presets.forEachIndexed { number, preset ->
        SheetAction(AmarantoIcons.Table, preset.name, { merge.label = number }, selected = merge.label == number)
    }
    SheetAction(AmarantoIcons.Document, "Papel Carta", { merge.a4 = false }, selected = !merge.a4)
    SheetAction(AmarantoIcons.Document, "Papel A4", { merge.a4 = true }, selected = merge.a4)
    GlassTextField(merge.skip, "Empezar en la etiqueta número (la primera es 1)", imeAction = ImeAction.Done)
    SheetAction(AmarantoIcons.Table, "Crear etiquetas", {
        val layout = Labels.Presets[merge.label.coerceIn(0, Labels.Presets.lastIndex)]
        val typed = merge.skip.text.toString().trim()
        val skip = if (typed.isEmpty()) 0 else (typed.toIntOrNull() ?: 0) - 1
        if (skip !in 0 until layout.perPage) {
            ui.notify("La primera hoja tiene ${layout.perPage} etiquetas: escribe un número del 1 al ${layout.perPage}")
        } else {
            create { MergeJob.LabelSheets(layout, if (merge.a4) PageSize.A4 else PageSize.LETTER, skip, it) }
        }
    })

    SheetNote("Sobres: el texto del documento es el destinatario")
    EnvelopeSize.entries.forEachIndexed { number, size ->
        SheetAction(AmarantoIcons.Mail, size.label, { merge.envelope = number }, selected = merge.envelope == number)
    }
    GlassTextField(merge.sender, "Remitente (separa los renglones con punto y coma)", imeAction = ImeAction.Done)
    SheetAction(AmarantoIcons.Mail, "Crear sobres", {
        val size = EnvelopeSize.entries[merge.envelope.coerceIn(0, EnvelopeSize.entries.lastIndex)]
        val sender = merge.sender.text.toString().split(';').joinToString("\n") { it.trim() }
        create { MergeJob.Envelopes(size, sender, it) }
    })
}
