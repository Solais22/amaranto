package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.Document
import com.amaranto.core.model.TextStatistics
import com.amaranto.core.model.review.GrammarSpans
import com.amaranto.feature.editor.canvas.GrammarFound
import com.amaranto.core.model.review.RevisionEntry
import com.amaranto.core.model.review.RevisionType
import com.amaranto.core.model.review.revisions
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.jumpTo
import com.amaranto.feature.editor.ui.showReviewed
import com.amaranto.core.engine.review.ReviewStop
import com.amaranto.feature.editor.ui.EditorHost

@Composable
internal fun ReviewTab(host: EditorHost) {
    // Contar recorre todo el texto: el documento y la selección se cuentan por separado,
    // para que mover el cursor no vuelva a contar el documento entero.
    val document = host.observe("documento") { state.document }
    val total = remember(document) { TextStatistics.of(document) }
    val selected = host.observe("seleccion") {
        val selection = state.selection
        if (selection.isCollapsed) null else TextStatistics.of(state.document, selection.range)
    }
    val pages = host.context.viewport.stack.count

    ReviewToolsSections(host)
    SpellingSection(host)
    GrammarSection(host, document)
    AccessibilitySection(host, document)
    CompareSection(host)
    ProtectionSection(host, document)
    TrackingSection(host)
    ChangesSection(host, document)
    CommentsSection(host, document)

    if (selected != null) {
        RibbonSection("En la selección") {
            Count("Palabras", selected.words)
            Count("Caracteres", selected.characters)
        }
    }
    RibbonSection("En el documento") {
        Count("Páginas", pages)
        Count("Palabras", total.words)
        Count("Caracteres (con espacios)", total.characters)
        Count("Caracteres (sin espacios)", total.charactersWithoutSpaces)
        Count("Párrafos", total.paragraphs)
    }
}

/** Leer en voz alta, saltar entre cambios y comentarios, y ver el documento sin los cambios. */
@Composable
private fun ReviewToolsSections(host: EditorHost) {
    RibbonSection("Leer en voz alta") {
        RibbonList {
            RibbonPill("Abrir el lector", onClick = { host.ui.dialog = EditorDialog.READ_ALOUD }, icon = AmarantoIcons.Speaker)
        }
    }
    RibbonSection("Ir a un cambio o comentario") {
        RibbonList {
            RibbonPill("Cambio anterior", onClick = { host.jumpTo(ReviewStop.CHANGE, false) }, icon = AmarantoIcons.ChevronUp)
            RibbonPill("Cambio siguiente", onClick = { host.jumpTo(ReviewStop.CHANGE, true) }, icon = AmarantoIcons.ChevronDown)
        }
        RibbonList {
            RibbonPill("Comentario anterior", onClick = { host.jumpTo(ReviewStop.COMMENT, false) }, icon = AmarantoIcons.ChevronUp)
            RibbonPill("Comentario siguiente", onClick = { host.jumpTo(ReviewStop.COMMENT, true) }, icon = AmarantoIcons.ChevronDown)
        }
    }
    RibbonSection("Mostrar para revisión") {
        RibbonList {
            RibbonPill("Sin cambios marcados", onClick = { host.showReviewed(accept = true) }, description = "Ver cómo queda si aceptas todo, sin tocar el documento", icon = AmarantoIcons.NoMarkup)
            RibbonPill("Original", onClick = { host.showReviewed(accept = false) }, description = "Ver cómo estaba antes de los cambios, sin tocar el documento", icon = AmarantoIcons.OriginalDoc)
        }
    }
}

@Composable
private fun Count(label: String, value: Int) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = GlassTokens.Space.S, vertical = GlassTokens.Space.Xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.content)
        Text("$value", style = MaterialTheme.typography.titleMedium, color = palette.content)
    }
}

@Composable
private fun TrackingSection(host: EditorHost) {
    val track = host.state("revision.controlCambios")
    RibbonSection("Control de cambios") {
        RibbonList {
            RibbonPill(
                label = if (track.toggle == ToggleState.ON) "Registrando cambios" else "Registrar cambios",
                onClick = { host.run("revision.controlCambios") },
                selected = track.toggle == ToggleState.ON,
                description = "Lo que escribas o borres queda marcado para revisarlo",
                icon = AmarantoIcons.TrackChanges,
            )
        }
    }
}

private fun String.preview(limit: Int = 40): String {
    val line = replace('\n', ' ').trim()
    return if (line.length <= limit) line else line.take(limit - 1).trimEnd() + "…"
}

@Composable
private fun ChangesSection(host: EditorHost, document: com.amaranto.core.model.Document) {
    val changes = remember(document) { document.revisions().groupBy { it.revision.id }.values.toList() }
    if (changes.isEmpty()) return
    RibbonSection("Cambios (${changes.size})") {
        RibbonList {
            RibbonPill("Aceptar todos", onClick = { host.run("revision.aceptarTodo") }, icon = AmarantoIcons.Accept)
            RibbonPill("Rechazar todos", onClick = { host.run("revision.rechazarTodo") }, icon = AmarantoIcons.Reject)
        }
        changes.forEach { group -> ChangeItem(host, group) }
    }
}

@Composable
private fun ChangeItem(host: EditorHost, group: List<RevisionEntry>) {
    val first = group.first()
    val kind = when (first.type) {
        RevisionType.INSERTION -> "Insertado"
        RevisionType.DELETION -> "Eliminado"
        RevisionType.FORMAT -> "Formato"
    }
    val text = group.joinToString("") { it.text }.preview()
    val ids = setOf(first.revision.id)
    NoteLine("$kind por ${first.revision.author.ifBlank { "alguien" }}: «$text»")
    RibbonList {
        RibbonPill("Aceptar", onClick = { host.run("revision.aceptar", CommandArgs.Revisions(ids)) }, icon = AmarantoIcons.Accept)
        RibbonPill("Rechazar", onClick = { host.run("revision.rechazar", CommandArgs.Revisions(ids)) }, icon = AmarantoIcons.Reject)
    }
}

@Composable
private fun CommentsSection(host: EditorHost, document: com.amaranto.core.model.Document) {
    val add = host.state("revision.nuevoComentario")
    RibbonSection("Comentarios") {
        RibbonList {
            RibbonPill(
                label = "Nuevo comentario",
                onClick = {
                    host.ui.commentTarget = null
                    host.ui.dialog = EditorDialog.COMMENT
                },
                enabled = add.enabled,
                description = "Selecciona un texto para comentarlo",
                icon = AmarantoIcons.Comment,
            )
        }
        if (document.comments.isNotEmpty()) {
            RibbonList {
                RibbonPill("Eliminar resueltos", onClick = { host.run("revision.borrarResueltos") }, icon = AmarantoIcons.Trash, enabled = host.state("revision.borrarResueltos").enabled)
                RibbonPill("Eliminar todos", onClick = { host.run("revision.borrarTodosComentarios") }, icon = AmarantoIcons.Trash, enabled = host.state("revision.borrarTodosComentarios").enabled)
            }
        }
        document.comments.values.sortedBy { it.id }.forEach { comment ->
            val state = if (comment.resolved) " (resuelto)" else ""
            NoteLine("${comment.author.ifBlank { "Alguien" }}$state: ${comment.text.preview(80)}")
            comment.replies.forEach { reply -> NoteLine("   ↳ ${reply.author.ifBlank { "Alguien" }}: ${reply.text.preview(80)}") }
            RibbonList {
                RibbonPill(
                    "Responder",
                    onClick = {
                        host.ui.commentTarget = comment.id
                        host.ui.dialog = EditorDialog.COMMENT
                    },
                    icon = AmarantoIcons.Reply,
                )
                RibbonPill(
                    if (comment.resolved) "Reabrir" else "Resolver",
                    onClick = { host.run("revision.resolverComentario", CommandArgs.CommentTarget(comment.id)) },
                    icon = AmarantoIcons.Reopen,
                )
                RibbonPill("Eliminar", onClick = { host.run("revision.borrarComentario", CommandArgs.CommentTarget(comment.id)) }, icon = AmarantoIcons.Trash)
            }
        }
    }
}

@Composable
private fun NoteLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalGlassPalette.current.contentSecondary,
        modifier = Modifier.padding(horizontal = GlassTokens.Space.S, vertical = GlassTokens.Space.Xxs),
    )
}

/**
 * Línea con una palabra dudosa: al tocarla, la palabra queda seleccionada en la hoja para verla en
 * su sitio. La que está elegida se resalta con el color de acento.
 */
@Composable
private fun WordLine(text: String, chosen: Boolean, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (chosen) palette.accent else palette.content,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GlassTokens.Size.Touch)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = GlassTokens.Space.S, vertical = GlassTokens.Space.Xxs)
            .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically),
    )
}

@Composable
private fun SpellingSection(host: EditorHost) {
    val context = LocalContext.current
    val checker = remember { SpellChecker(context.applicationContext) }
    DisposableEffect(checker) { onDispose { checker.close() } }
    var issues by remember { mutableStateOf<List<SpellIssue>?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val ignored = remember { mutableStateListOf<String>() }
    var chosen by remember { mutableStateOf<SpellIssue?>(null) }

    fun select(issue: SpellIssue) {
        chosen = issue
        val range = Selection(DocPosition(issue.block, issue.start), DocPosition(issue.block, issue.end))
        host.run("seleccion.fijar", CommandArgs.Select(range))
    }

    fun review() {
        busy = true
        checker.check(host.session.state.document, ignored.toSet()) { result ->
            busy = false
            unavailable = result == null
            issues = result
        }
    }

    fun replace(issue: SpellIssue, text: String) {
        select(issue)
        host.run("edicion.escribirTexto", CommandArgs.Text(text))
        chosen = null
        review()
    }

    RibbonSection("Ortografía") {
        RibbonList {
            RibbonPill(
                label = if (busy) "Revisando…" else "Revisar ortografía",
                onClick = { review() },
                enabled = !busy,
                description = "Busca palabras mal escritas con el corrector de tu teléfono",
                icon = AmarantoIcons.SpellCheck,
            )
        }
        if (unavailable) {
            NoteLine("No hay un corrector ortográfico activo. Actívalo en Ajustes de Android > Idioma y entrada.")
        }
        val found = issues
        if (found != null && !unavailable) {
            if (found.isEmpty()) NoteLine("No se encontraron errores.")
            if (found.size > MaxShown) NoteLine("Se muestran ${MaxShown} de ${found.size}. Corrige y vuelve a revisar.")
            found.take(MaxShown).forEach { issue ->
                WordLine("«${issue.word}» · párrafo ${issue.block + 1}", chosen == issue) { select(issue) }
                RibbonList {
                    issue.suggestions.take(3).forEach { suggestion ->
                        RibbonPill(suggestion, onClick = { replace(issue, suggestion) })
                    }
                    RibbonPill("Omitir", onClick = {
                        ignored.add(issue.word)
                        issues = found - issue
                    },
                    icon = AmarantoIcons.Skip,)
                    RibbonPill("Añadir al diccionario", onClick = {
                        checker.addWord(issue.word)
                        issues = found - issue
                    },
                    icon = AmarantoIcons.AddWord,)
                }
            }
        }
    }
}

/** Las dudas de gramática que encontró la revisión en vivo, con un botón para aplicar cada corrección. */
@Composable
private fun GrammarSection(host: EditorHost, document: Document) {
    val marks = host.context.grammar
    val found = remember(document, marks.byBlock, marks.ignored) { marks.all(document) }

    var chosen by remember { mutableStateOf<GrammarFound?>(null) }

    fun select(item: GrammarFound) {
        chosen = item
        val range = Selection(DocPosition(item.block, item.issue.start), DocPosition(item.block, item.issue.end))
        host.run("seleccion.fijar", CommandArgs.Select(range))
    }

    fun apply(item: GrammarFound, text: String) {
        select(item)
        host.run("edicion.escribirTexto", CommandArgs.Text(text))
        marks.onRefresh()
    }

    RibbonSection("Gramática") {
        RibbonList {
            RibbonPill(
                label = "Revisar gramática",
                onClick = { marks.onRefresh() },
                description = "Revisa ahora la gramática y la puntuación del documento",
                icon = AmarantoIcons.SpellCheck,
            )
        }
        NoteLine("Las dudas se subrayan en azul mientras escribes.")
        if (found.isEmpty()) NoteLine("No se encontraron dudas de gramática.")
        if (found.size > MaxShown) NoteLine("Se muestran $MaxShown de ${found.size}. Corrige y vuelve a revisar.")
        found.take(MaxShown).forEach { item ->
            val quote = item.span.ifBlank { "…" }
            WordLine("«$quote» · párrafo ${item.block + 1}", chosen == item) { select(item) }
            NoteLine(item.issue.message)
            RibbonList {
                val suggestion = item.issue.suggestion
                if (suggestion != null) {
                    RibbonPill("Aplicar: «$suggestion»", onClick = { apply(item, suggestion) })
                }
                RibbonPill("Ir al texto", onClick = { select(item) }, icon = AmarantoIcons.ChevronRight)
                RibbonPill(
                    "Omitir",
                    onClick = {
                        val paragraph = document.blocks.getOrNull(item.block) as? com.amaranto.core.model.block.Paragraph
                        if (paragraph != null) marks.ignore(GrammarSpans.ignoreKey(paragraph.text, item.issue))
                    },
                    icon = AmarantoIcons.Skip,
                )
            }
        }
    }
}

/** Compara este documento con otro archivo y marca las diferencias como cambios controlados. */
@Composable
private fun CompareSection(host: EditorHost) {
    RibbonSection("Comparar documentos") {
        NoteLine("Elige otro archivo: sus diferencias de texto aparecen como cambios que puedes aceptar o rechazar.")
        RibbonList {
            RibbonPill(
                label = "Comparar con un archivo",
                onClick = host.ui.pickCompare,
                icon = AmarantoIcons.Compare,
                description = "Marca como cambios las diferencias de texto con otro documento",
            )
        }
    }
}

/** Impide cambios en el documento, con o sin contraseña. Es una protección de uso, no un cifrado. */
@Composable
private fun ProtectionSection(host: EditorHost, document: Document) {
    val protection = document.protection
    val password = androidx.compose.foundation.text.input.rememberTextFieldState()
    RibbonSection("Restringir edición") {
        if (protection == null) {
            NoteLine("El documento se puede leer pero no cambiar. La contraseña es opcional.")
            com.amaranto.core.designsystem.components.GlassTextField(
                state = password,
                placeholder = "Contraseña (opcional)",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            )
            RibbonList {
                RibbonPill(
                    label = "Proteger documento",
                    onClick = {
                        host.run("revision.proteger", CommandArgs.Text(password.text.toString()))
                        password.edit { replace(0, length, "") }
                    },
                    icon = AmarantoIcons.Lock,
                    description = "Impide cambiar el documento hasta que se quite la protección",
                )
            }
        } else {
            NoteLine(
                if (protection.needsPassword) {
                    "Documento protegido: escribe la contraseña para poder editarlo."
                } else {
                    "Documento protegido: se puede leer pero no cambiar."
                },
            )
            if (protection.needsPassword) {
                com.amaranto.core.designsystem.components.GlassTextField(
                    state = password,
                    placeholder = "Contraseña",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                )
            }
            RibbonList {
                RibbonPill(
                    label = "Quitar protección",
                    onClick = {
                        if (host.run("revision.quitarProteccion", CommandArgs.Text(password.text.toString()))) {
                            password.edit { replace(0, length, "") }
                        } else {
                            host.ui.notify("La contraseña no es correcta")
                        }
                    },
                    icon = AmarantoIcons.Unlock,
                    description = "Vuelve a permitir los cambios",
                )
            }
        }
    }
}

/** Revisa que el documento se pueda leer con lector de pantalla y con poca vista. */
@Composable
private fun AccessibilitySection(host: EditorHost, document: Document) {
    var found by remember { mutableStateOf<List<com.amaranto.core.model.review.AccessibilityIssue>?>(null) }

    fun goTo(issue: com.amaranto.core.model.review.AccessibilityIssue) {
        host.run("seleccion.fijar", CommandArgs.Select(Selection(issue.position, issue.position)))
    }

    RibbonSection("Accesibilidad") {
        RibbonList {
            RibbonPill(
                label = "Revisar accesibilidad",
                onClick = { found = com.amaranto.core.model.review.AccessibilityChecker.check(document) },
                description = "Busca imágenes sin descripción, tablas sin encabezado, títulos mal ordenados y texto difícil de leer",
                icon = AmarantoIcons.Accessibility,
            )
        }
        val list = found ?: return@RibbonSection
        if (list.isEmpty()) NoteLine("No se encontraron problemas de accesibilidad.")
        if (list.size > MaxShown) NoteLine("Se muestran $MaxShown de ${list.size}. Corrige y vuelve a revisar.")
        list.take(MaxShown).forEach { issue ->
            val label = when (issue.severity) {
                com.amaranto.core.model.review.AccessibilitySeverity.ERROR -> "Error"
                com.amaranto.core.model.review.AccessibilitySeverity.WARNING -> "Aviso"
                com.amaranto.core.model.review.AccessibilitySeverity.TIP -> "Consejo"
            }
            NoteLine("$label · ${issue.message}")
            NoteLine(issue.fix)
            RibbonList {
                RibbonPill("Ir allí", onClick = { goTo(issue) }, icon = AmarantoIcons.ChevronRight)
            }
        }
    }
}

private const val MaxShown = 15
