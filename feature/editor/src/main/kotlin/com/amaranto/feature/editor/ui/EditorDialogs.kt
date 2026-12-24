package com.amaranto.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.page.MarginPreset
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.engine.layout.differentFirstPage
import com.amaranto.core.engine.layout.differentOddEven
import com.amaranto.core.engine.layout.evenFooterText
import com.amaranto.core.engine.layout.evenHeaderText
import com.amaranto.core.engine.layout.firstFooterText
import com.amaranto.core.engine.layout.firstHeaderText
import com.amaranto.core.engine.layout.footerText
import com.amaranto.core.engine.layout.headerText
import com.amaranto.core.engine.layout.pageSetup
import com.amaranto.core.engine.layout.watermark
import com.amaranto.core.engine.paragraph.tabStops
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import com.amaranto.core.model.Heading
import com.amaranto.core.engine.paragraph.ListFormats
import com.amaranto.core.model.Outline
import com.amaranto.core.model.ReadingTime
import com.amaranto.core.model.TextStatistics
import com.amaranto.core.model.references.Bibliography
import com.amaranto.core.model.references.Bookmarks
import com.amaranto.core.model.references.CrossReference
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Measures
import com.amaranto.core.model.position.Selection
import com.amaranto.feature.editor.ui.ribbon.NoRoomNotice

internal const val BadNumber = "Escribe números en centímetros, por ejemplo 2,5"

/** Texto pequeño dentro de una ventana: rótulos y avisos. */
@Composable
internal fun SheetNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = LocalGlassPalette.current.contentSecondary,
        modifier = modifier.padding(horizontal = GlassTokens.Space.S),
    )
}

/** El motivo por el que no se pudo aplicar; se anuncia al aparecer. */
@Composable
internal fun SheetError(message: String?) {
    if (message != null) SheetNote(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/** Marca de agua de la sección: un texto en diagonal detrás de cada hoja. */
@Composable
fun WatermarkSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.WATERMARK,
        title = "Marca de agua",
        onDismiss = dismiss,
    ) {
        val field = remember { TextFieldState(host.session.state.watermark.orEmpty()) }

        fun write(text: String) {
            if (host.run("pagina.marcaAgua", CommandArgs.Text(text))) dismiss() else ui.notify("La marca de agua es demasiado larga")
        }
        SheetNote("Aparece en diagonal detrás del texto, en todas las hojas de esta sección")
        GlassTextField(field, "Texto de la marca de agua", imeAction = ImeAction.Done, onImeAction = { write(field.text.toString()) })
        for (preset in listOf("BORRADOR", "CONFIDENCIAL", "COPIA")) {
            SheetAction(AmarantoIcons.Document, preset, { write(preset) })
        }
        SheetAction(AmarantoIcons.Check, "Poner esta marca", { write(field.text.toString()) })
        SheetAction(AmarantoIcons.Trash, "Quitar la marca de agua", { write("") })
    }
}

@Composable
fun HeaderFooterSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.HEADER_FOOTER,
        title = "Encabezado y pie",
        onDismiss = dismiss,
    ) {
        // Los campos empiezan con lo que hay cada vez que se abre la ventana.
        val state = host.session.state
        val header = remember { TextFieldState(state.headerText) }
        val footer = remember { TextFieldState(state.footerText) }
        val firstHeader = remember { TextFieldState(state.firstHeaderText) }
        val firstFooter = remember { TextFieldState(state.firstFooterText) }
        val evenHeader = remember { TextFieldState(state.evenHeaderText) }
        val evenFooter = remember { TextFieldState(state.evenFooterText) }
        var differentFirst by remember { mutableStateOf(state.differentFirstPage) }
        var differentEven by remember { mutableStateOf(state.differentOddEven) }

        /** Escribe el texto de un campo solo si cambió respecto de lo que hay en el documento. */
        fun apply(command: String, field: TextFieldState, current: String) {
            val written = field.text.toString()
            if (written != current) host.run(command, CommandArgs.Text(written))
        }

        fun submit() {
            val current = host.session.state
            apply("pagina.encabezado", header, current.headerText)
            apply("pagina.pie", footer, current.footerText)
            if (differentFirst) {
                apply("pagina.encabezadoPrimera", firstHeader, current.firstHeaderText)
                apply("pagina.piePrimera", firstFooter, current.firstFooterText)
            }
            if (differentEven) {
                apply("pagina.encabezadoPar", evenHeader, current.evenHeaderText)
                apply("pagina.piePar", evenFooter, current.evenFooterText)
            }
            dismiss()
        }
        SheetNote(if (differentEven) "Encabezado de las páginas impares" else "Encabezado: arriba de cada página")
        GlassTextField(header, "Texto del encabezado", imeAction = ImeAction.Next)
        SheetNote(if (differentEven) "Pie de las páginas impares" else "Pie: abajo de cada página")
        GlassTextField(footer, "Texto del pie de página", imeAction = ImeAction.Next)
        SheetAction(
            AmarantoIcons.Document,
            if (differentFirst) "Primera página distinta: activada" else "Primera página distinta: desactivada",
            {
                host.run("pagina.primeraDistinta")
                differentFirst = !differentFirst
            },
        )
        if (differentFirst) {
            SheetNote("Encabezado de la primera página (vacío: sin encabezado)")
            GlassTextField(firstHeader, "Encabezado de la primera página", imeAction = ImeAction.Next)
            SheetNote("Pie de la primera página (vacío: sin pie)")
            GlassTextField(firstFooter, "Pie de la primera página", imeAction = ImeAction.Next)
        }
        SheetAction(
            AmarantoIcons.Document,
            if (differentEven) "Pares e impares distintas: activado" else "Pares e impares distintas: desactivado",
            {
                host.run("pagina.parImpar")
                differentEven = !differentEven
            },
        )
        if (differentEven) {
            SheetNote("Encabezado de las páginas pares (vacío: sin encabezado)")
            GlassTextField(evenHeader, "Encabezado de las páginas pares", imeAction = ImeAction.Next)
            SheetNote("Pie de las páginas pares (vacío: sin pie)")
            GlassTextField(evenFooter, "Pie de las páginas pares", onImeAction = ::submit)
        }
        // Los adornos se editan con comandos propios, que se aplican al tocar cada botón.
        PageDecorationsSection(host, withFirst = differentFirst, withEven = differentEven)
        SheetAction(AmarantoIcons.Check, "Aplicar", ::submit)
    }
}

/** Escribir un comentario nuevo o la respuesta a uno. */
@Composable
fun CommentSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    val target = ui.commentTarget
    GlassSheet(
        visible = ui.dialog == EditorDialog.COMMENT,
        title = if (target == null) "Nuevo comentario" else "Responder",
        onDismiss = dismiss,
    ) {
        val text = remember { TextFieldState() }
        fun submit() {
            val written = text.text.toString()
            if (written.isBlank()) return
            if (target == null) {
                host.run("revision.nuevoComentario", CommandArgs.Text(written))
            } else {
                host.run("revision.responderComentario", CommandArgs.CommentTarget(target, written))
            }
            dismiss()
        }
        GlassTextField(text, "Escribe tu comentario", onImeAction = ::submit)
        SheetAction(AmarantoIcons.Check, if (target == null) "Añadir comentario" else "Responder", ::submit)
    }
}

/** Escribir la dirección de un enlace para el texto seleccionado o, sin selección, para sí misma. */
@Composable
fun LinkSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.LINK,
        title = "Enlace",
        onDismiss = dismiss,
    ) {
        val address = remember { TextFieldState() }
        var message by remember { mutableStateOf<String?>(null) }
        fun submit() {
            if (host.run("insertar.enlace", CommandArgs.Text(address.text.toString()))) {
                dismiss()
            } else {
                message = "La dirección no es válida. Usa una página web (ejemplo.com), un correo o un teléfono (tel:)."
            }
        }
        SheetNote(
            if (host.session.state.selection.isCollapsed) {
                "Sin texto seleccionado, la dirección se escribe en el documento como enlace."
            } else {
                "El texto seleccionado se convertirá en enlace."
            },
        )
        GlassTextField(address, "ejemplo.com", onImeAction = ::submit, keyboardType = KeyboardType.Uri)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Poner enlace", ::submit)
    }
}

/** Escribir el texto de una nota al final para el punto donde está el cursor. */
@Composable
fun NoteSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.NOTE,
        title = "Nota al final",
        onDismiss = dismiss,
    ) {
        val note = remember { TextFieldState() }
        var message by remember { mutableStateOf<String?>(null) }
        fun submit() {
            if (host.run("referencias.notaAlFinal", CommandArgs.Text(note.text.toString()))) {
                note.edit { replace(0, length, "") }
                dismiss()
            } else {
                message = "Escribe el texto de la nota."
            }
        }
        SheetNote("Se pone un número en el cursor y la nota aparece al final del documento.")
        GlassTextField(note, "Texto de la nota", onImeAction = ::submit)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Insertar nota", ::submit)
    }
}

/** Escribir el texto de una nota al pie: sale al fondo de la página donde queda su marca. */
@Composable
fun FootnoteSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.FOOTNOTE,
        title = "Nota al pie",
        onDismiss = dismiss,
    ) {
        val note = remember { TextFieldState() }
        var message by remember { mutableStateOf<String?>(null) }
        fun submit() {
            if (host.run("referencias.notaAlPie", CommandArgs.Text(note.text.toString()))) {
                note.edit { replace(0, length, "") }
                dismiss()
            } else {
                message = "Escribe el texto de la nota."
            }
        }
        SheetNote("Se pone un número en el cursor y la nota aparece al pie de esa misma página.")
        GlassTextField(note, "Texto de la nota", onImeAction = ::submit)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Insertar nota", ::submit)
    }
}

/** Los contadores que se pueden usar en un formato propio: clave y ejemplo. */
private val CounterTypes = listOf("1" to "1, 2, 3", "a" to "a, b, c", "A" to "A, B, C", "i" to "i, ii, iii", "I" to "I, II, III")

/** Elegir cómo se numera el nivel de lista donde está el cursor: uno de los formatos o uno propio. */
@Composable
fun ListFormatSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.LIST_FORMAT,
        title = "Formato de la lista",
        onDismiss = dismiss,
    ) {
        var onlyHere by remember { mutableStateOf(false) }
        var counter by remember { mutableStateOf(0) }
        val custom = remember { TextFieldState("Artículo %n:") }
        var message by remember { mutableStateOf<String?>(null) }
        val command = if (onlyHere) "parrafo.formatoListaSoloAqui" else "parrafo.formatoLista"
        fun choose(argument: String): Boolean = host.run(command, CommandArgs.Text(argument)).also { done ->
            if (done) dismiss()
        }
        SheetAction(
            AmarantoIcons.Logs,
            if (onlyHere) "Se aplica: solo a los párrafos elegidos" else "Se aplica: a todo el nivel de la lista",
            { onlyHere = !onlyHere },
        )
        SheetNote(
            if (onlyHere) "Los párrafos elegidos pasan a una copia de la lista que cuenta aparte; el resto no cambia."
            else "Cambia el nivel donde está el cursor, en toda la lista.",
        )
        ListFormats.all.keys.forEach { key ->
            SheetAction(AmarantoIcons.NumberedList, key, onClick = { choose(key) })
        }
        SheetNote("Formato propio: escribe el texto y pon %n donde va el contador.")
        GlassTextField(custom, "Por ejemplo: Artículo %n:")
        SheetAction(AmarantoIcons.LetterList, "Contador: ${CounterTypes[counter].second}", {
            counter = (counter + 1) % CounterTypes.size
        })
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Usar formato propio", {
            val text = custom.text.toString().trim()
            if (!choose(CounterTypes[counter].first + "\t" + text)) {
                message = "Escribe un texto de hasta 24 caracteres; el contador se pone con %n y no se admite otro %."
            }
        })
    }
}

/** Empezar la numeración en un número elegido desde el párrafo donde está el cursor. */
@Composable
fun ListStartSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.LIST_START,
        title = "Empezar en…",
        onDismiss = dismiss,
    ) {
        val value = remember { TextFieldState("1") }
        var message by remember { mutableStateOf<String?>(null) }
        fun submit() {
            val number = value.text.toString().trim().toIntOrNull()
            if (number != null && number >= 0 && host.run("parrafo.reiniciarNumeracion", CommandArgs.Number(number))) {
                dismiss()
            } else {
                message = "Escribe un número entero desde 0."
            }
        }
        SheetNote("Desde este párrafo la lista sigue contando a partir del número que elijas.")
        GlassTextField(value, "Número inicial", onImeAction = ::submit)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Empezar aquí", ::submit)
    }
}

/** Marcadores: poner uno en el texto seleccionado, volver a él, quitarlo o citar su página. */
@Composable
fun BookmarksSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.BOOKMARKS,
        title = "Marcadores",
        onDismiss = dismiss,
    ) {
        val name = remember { TextFieldState() }
        var message by remember { mutableStateOf<String?>(null) }
        // Se vuelve a leer la lista cada vez que cambia el documento.
        val marks = Bookmarks.list(host.session.state.document)
        fun mark() {
            val ok = host.run("referencias.marcador", CommandArgs.Text(name.text.toString()))
            if (ok) {
                name.edit { replace(0, length, "") }
                message = null
            } else {
                message = "Selecciona un texto de un solo párrafo y escribe un nombre de hasta ${Bookmarks.MaxNameLength} letras."
            }
        }
        SheetNote("Selecciona un texto, ponle nombre y podrás volver a él o citar su página.")
        GlassTextField(name, "Nombre del marcador", onImeAction = ::mark)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Marcar la selección", ::mark)
        marks.forEach { mark ->
            SheetNote(mark.name)
            SheetAction(
                AmarantoIcons.ChevronRight,
                "Ir a este marcador",
                onClick = {
                    dismiss()
                    host.session.select(Selection(mark.position))
                    host.context.layout()?.caret(mark.position)?.let(host.context.viewport::showAtTop)
                },
            )
            SheetAction(
                AmarantoIcons.Logs,
                "Citar su página en el texto",
                onClick = {
                    val page = host.context.layout()?.pageOfBlock(mark.position.blockIndex)?.plus(1)
                    if (page == null) {
                        message = "Aún no se calculó la paginación; inténtalo otra vez."
                    } else if (host.run("referencias.citarPagina", CommandArgs.Text(mark.name + "\t" + page))) {
                        dismiss()
                    }
                },
            )
            SheetAction(AmarantoIcons.Trash, "Quitar marcador", onClick = { host.run("referencias.quitarMarcador", CommandArgs.Text(mark.name)) })
        }
    }
}

/** Fuentes: añadir una a la bibliografía, citarla en el texto o quitarla. */
@Composable
fun SourcesSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.SOURCES,
        title = "Citas y bibliografía",
        onDismiss = dismiss,
    ) {
        val author = remember { TextFieldState() }
        val title = remember { TextFieldState() }
        val year = remember { TextFieldState() }
        val publisher = remember { TextFieldState() }
        var message by remember { mutableStateOf<String?>(null) }
        // Se vuelve a leer la lista cada vez que cambia el documento.
        val sources = Bibliography.entries(host.session.state.document)
        fun add() {
            val value = listOf(author, title, year, publisher).joinToString("\t") { it.text.toString() }
            if (host.run("referencias.agregarFuente", CommandArgs.Text(value))) {
                listOf(author, title, year, publisher).forEach { it.edit { replace(0, length, "") } }
                message = null
            } else {
                message = "Escribe el autor y el título. Si la fuente ya está en la lista, no se repite."
            }
        }
        SheetNote("Escribe el autor como «Apellido, N.». La fuente entra en la lista «Bibliografía» al final del documento, ordenada por autor.")
        GlassTextField(author, "Autor (Apellido, N.)")
        GlassTextField(title, "Título")
        GlassTextField(year, "Año (opcional)", keyboardType = KeyboardType.Number)
        GlassTextField(publisher, "Editorial (opcional)", onImeAction = ::add)
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Añadir a la bibliografía", ::add)
        sources.forEach { source ->
            SheetNote(source.text)
            SheetAction(
                AmarantoIcons.Logs,
                "Citar ${source.citation} en el texto",
                onClick = { if (host.run("referencias.citarFuente", CommandArgs.Text(source.name))) dismiss() },
            )
            SheetAction(AmarantoIcons.Trash, "Quitar fuente", onClick = { host.run("referencias.quitarFuente", CommandArgs.Text(source.name)) })
        }
    }
}

/** Referencias cruzadas: citar un título o una leyenda del documento, por su texto o por su página. */
@Composable
fun CrossReferenceSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.CROSSREF,
        title = "Referencia cruzada",
        onDismiss = dismiss,
    ) {
        var message by remember { mutableStateOf<String?>(null) }
        // Se vuelve a leer la lista cada vez que cambia el documento.
        val targets = CrossReference.targets(host.session.state.document)
        SheetNote("Pone en el cursor el texto de un título o de una leyenda, o su número de página, como enlace que lleva a él.")
        if (targets.isEmpty()) SheetNote("Aún no hay títulos ni leyendas. Aplica un estilo de título o añade una leyenda.")
        message?.let { SheetNote(it) }
        targets.forEach { target ->
            SheetNote(target.description)
            SheetAction(
                AmarantoIcons.Logs,
                "Citar «${target.label}»",
                onClick = { if (host.run("referencias.referenciaCruzada", CommandArgs.Text("${target.block}\t"))) dismiss() },
            )
            SheetAction(
                AmarantoIcons.Logs,
                "Citar su página",
                onClick = {
                    val page = host.context.layout()?.pageOfBlock(target.block)?.plus(1)
                    if (page == null) {
                        message = "Aún no se calculó la paginación; inténtalo otra vez."
                    } else if (host.run("referencias.referenciaCruzada", CommandArgs.Text("${target.block}\t$page"))) {
                        dismiss()
                    }
                },
            )
        }
    }
}

/** Tabuladores del párrafo: lista de los que hay, quitarlos y añadir uno con su alineación y relleno. */
@Composable
fun TabStopsSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.TABS,
        title = "Tabuladores",
        onDismiss = dismiss,
    ) {
        val stops = host.observe { state.tabStops }
        val position = remember { TextFieldState() }
        var align by remember { mutableStateOf(TabAlign.LEFT) }
        var leader by remember { mutableStateOf(TabLeader.NONE) }
        var message by remember { mutableStateOf<String?>(null) }
        if (stops.isEmpty()) {
            SheetNote("Este párrafo no tiene tabuladores propios.")
        } else {
            stops.forEach { stop ->
                val alignName = when (stop.align) {
                    TabAlign.LEFT -> "izquierda"
                    TabAlign.CENTER -> "centro"
                    TabAlign.RIGHT -> "derecha"
                }
                val leaderName = when (stop.leader) {
                    TabLeader.NONE -> ""
                    TabLeader.DOTS -> ", con puntos"
                    TabLeader.LINE -> ", con línea"
                }
                SheetAction(
                    AmarantoIcons.Trash,
                    "Quitar el de ${Measures.cmText(stop.position)} cm ($alignName$leaderName)",
                    onClick = { host.run("parrafo.quitarTabulacion", CommandArgs.Number(stop.position)) },
                )
            }
        }
        SheetNote("Posición desde el margen izquierdo, en centímetros")
        GlassTextField(position, "5", imeAction = ImeAction.Done, keyboardType = KeyboardType.Decimal)
        SheetNote("Alineación")
        listOf(
            Triple(TabAlign.LEFT, "Izquierda", AmarantoIcons.AlignStart),
            Triple(TabAlign.CENTER, "Centro", AmarantoIcons.AlignCenter),
            Triple(TabAlign.RIGHT, "Derecha", AmarantoIcons.AlignEnd),
        ).forEach { (value, label, icon) ->
            SheetAction(icon, label, onClick = { align = value }, selected = align == value)
        }
        SheetNote("Relleno")
        listOf(
            Triple(TabLeader.NONE, "Sin relleno", AmarantoIcons.LineNone),
            Triple(TabLeader.DOTS, "Puntos", AmarantoIcons.LineDashed),
            Triple(TabLeader.LINE, "Línea", AmarantoIcons.LineSingle),
        ).forEach { (value, label, icon) ->
            SheetAction(icon, label, onClick = { leader = value }, selected = leader == value)
        }
        message?.let { SheetNote(it) }
        SheetAction(AmarantoIcons.Check, "Añadir tabulador", onClick = {
            val twips = Measures.parseCm(position.text.toString())
            if (twips == null || twips !in 1..TabStop.MaxPosition) {
                message = BadNumber
            } else {
                message = null
                host.run("parrafo.tabulacion", CommandArgs.TabChoice(TabStop(twips, align, leader)))
                position.edit { replace(0, length, "") }
            }
        })
        SheetAction(AmarantoIcons.Trash, "Quitar todos", onClick = { host.run("parrafo.borrarTabulaciones") })
    }
}

/** Dos campos de medida, uno al lado del otro. */
@Composable
internal fun MeasureRow(
    firstLabel: String,
    first: TextFieldState,
    secondLabel: String,
    second: TextFieldState,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
    ) {
        listOf(firstLabel to first, secondLabel to second).forEach { (label, field) ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xxs),
            ) {
                SheetNote(label)
                GlassTextField(field, label, imeAction = ImeAction.Next, keyboardType = KeyboardType.Decimal)
            }
        }
    }
}

internal fun field(twips: Int) = TextFieldState(Measures.cmText(twips))

/**
 * Lo escrito, en twips. Si el campo no se tocó conserva [original]: los centímetros van
 * redondeados y convertirlos de vuelta cambiaría un poco la medida.
 */
internal fun TextFieldState.twips(original: Int): Int? {
    val written = text.toString()
    return if (written == Measures.cmText(original)) original else Measures.parseCm(written)
}

@Composable
fun MarginsSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.MARGINS,
        title = "Márgenes (cm)",
        onDismiss = dismiss,
    ) {
        val margins = remember { host.session.state.pageSetup.margins }
        val top = remember { field(margins.top) }
        val bottom = remember { field(margins.bottom) }
        val start = remember { field(margins.start) }
        val end = remember { field(margins.end) }
        var error by remember { mutableStateOf<String?>(null) }
        MeasureRow("Superior", top, "Inferior", bottom)
        MeasureRow("Izquierdo", start, "Derecho", end)
        SheetError(error)
        SheetAction(AmarantoIcons.Check, "Aplicar", {
            val t = top.twips(margins.top)
            val b = bottom.twips(margins.bottom)
            val s = start.twips(margins.start)
            val e = end.twips(margins.end)
            if (t == null || b == null || s == null || e == null) {
                error = BadNumber
            } else {
                val next = Margins(t, b, s, e)
                val changed = host.run("pagina.margenes", CommandArgs.PageMargins(next))
                if (!changed && host.session.state.pageSetup.margins != next) error = NoRoomNotice else dismiss()
            }
        })
    }
}

@Composable
fun PaperSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.PAPER,
        title = "Tamaño personalizado (cm)",
        onDismiss = dismiss,
    ) {
        val size = remember { host.session.state.pageSetup.size }
        val width = remember { field(size.width) }
        val height = remember { field(size.height) }
        var error by remember { mutableStateOf<String?>(null) }
        MeasureRow("Ancho", width, "Alto", height)
        SheetNote("Medidas de la hoja en vertical, hasta ${Measures.cmText(Measures.twipsFromCm(Measures.MaxCm))} cm")
        SheetError(error)
        SheetAction(AmarantoIcons.Check, "Aplicar", {
            val w = width.twips(size.width)
            val h = height.twips(size.height)
            if (w == null || h == null) {
                error = BadNumber
            } else {
                val changed = host.run("pagina.tamanoPagina", CommandArgs.Size(w, h))
                val current = host.session.state.pageSetup.size
                if (!changed && (current.width != w || current.height != h)) {
                    error = NoRoomNotice
                } else {
                    dismiss()
                }
            }
        })
    }
}

/** Los títulos del documento: tocar uno lleva a él. */
@Composable
fun OutlineSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(
        visible = ui.dialog == EditorDialog.OUTLINE,
        title = "Navegación",
        onDismiss = dismiss,
    ) {
        val document = host.session.state.document
        val headings = remember { Outline.of(document) }
        val words = remember { TextStatistics.of(document).words }
        val minutes = ReadingTime.minutes(words)
        if (minutes > 0) {
            SheetNote("Lectura de unos $minutes min · $words palabras")
        }
        if (headings.isEmpty()) {
            SheetNote("Aplica los estilos Título 1, 2 o 3 y aquí aparecerán tus títulos.")
        }
        // La sección donde está el cursor queda marcada.
        val current = remember { Outline.indexAt(headings, host.session.state.selection.focus.blockIndex) }
        headings.forEachIndexed { position, heading ->
            SheetAction(
                selected = position == current,
                icon = AmarantoIcons.ChevronRight,
                label = heading.text,
                onClick = {
                    dismiss()
                    host.goTo(heading)
                },
                // Cada nivel entra un poco más.
                modifier = Modifier.padding(start = GlassTokens.Space.L * heading.level),
            )
        }
    }
}

/** Pone el cursor al principio del título y lo deja arriba de la pantalla. */
internal fun EditorHost.goTo(heading: Heading) {
    session.select(Selection(heading.position))
    context.layout()?.caret(heading.position)?.let(context.viewport::showAtTop)
}

/**
 * El menú de la hoja, que abre el clic derecho fuera del texto: orientación, márgenes, fondo y
 * salto de página sin ir a la cinta.
 */
@Composable
fun PageMenuSheet(host: EditorHost) {
    val ui = host.ui
    val dismiss = { ui.dialog = null }
    GlassSheet(visible = ui.dialog == EditorDialog.PAGE_MENU, title = "Hoja", onDismiss = dismiss) {
        val orientation = host.observe { state.pageSetup.orientation }
        val margins = host.observe { state.pageSetup.margins }
        val paper = host.observe { state.pageSetup.paperStyle }
        SheetNote("Orientación")
        SheetAction(AmarantoIcons.Portrait, "Vertical", {
            if (!host.run("pagina.vertical")) ui.notify(NoRoomNotice)
        }, selected = orientation == Orientation.PORTRAIT)
        SheetAction(AmarantoIcons.Landscape, "Horizontal", {
            if (!host.run("pagina.horizontal")) ui.notify(NoRoomNotice)
        }, selected = orientation == Orientation.LANDSCAPE)
        SheetNote("Márgenes")
        MarginPreset.entries.forEach { option ->
            SheetAction(AmarantoIcons.PadNormal, option.label, {
                val changed = host.run("pagina.margenes", CommandArgs.PageMargins(option.margins))
                if (!changed && host.session.state.pageSetup.margins != option.margins) ui.notify(NoRoomNotice)
            }, selected = option.margins == margins)
        }
        SheetAction(AmarantoIcons.Edit, "Personalizados…", { ui.dialog = EditorDialog.MARGINS })
        SheetNote("Fondo de la hoja")
        listOf(
            Triple("Papel liso", "pagina.fondoLiso", PaperStyle.PLAIN),
            Triple("Papel rayado", "pagina.fondoRayado", PaperStyle.RULED),
            Triple("Papel cuadriculado", "pagina.fondoCuadriculado", PaperStyle.GRID),
            Triple("Papel de puntos", "pagina.fondoPuntos", PaperStyle.DOTS),
            Triple("Papel milimétrico", "pagina.fondoMilimetrico", PaperStyle.MILLIMETER),
        ).forEach { (label, command, style) ->
            SheetAction(AmarantoIcons.PaperGridIcon, label, { host.run(command) }, selected = paper == style)
        }
        SheetNote("Insertar")
        SheetAction(AmarantoIcons.PageBreak, "Salto de página", {
            host.run("insertar.saltoPagina")
            dismiss()
        })
    }
}
