package com.amaranto.core.engine.paragraph

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.command.toggleOf
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.edit.replaceParagraph
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.KeepWithNextStyles
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.TabStop

internal fun EditorState.effective(paragraph: Paragraph): ParagraphProperties =
    document.styles.resolveParagraphProperties(paragraph.properties, paragraph.styleId)

/** Aplica [transform] a los párrafos seleccionados. */
internal fun EditorState.updateParagraphs(transform: (Paragraph) -> Paragraph): CommandResult {
    var updated = document
    for (span in paragraphTargets()) {
        val paragraph = transform(span.paragraph)
        if (paragraph != span.paragraph) updated = updated.replaceParagraph(span.position, paragraph)
    }
    return CommandResult(copy(document = updated))
}

/** Interruptor de una propiedad de paginación: si no todos los párrafos la tienen, se activa en todos; si no, se quita. */
private fun pagination(
    id: String,
    title: String,
    read: (Paragraph, ParagraphProperties) -> Boolean,
    write: ParagraphProperties.(Boolean) -> ParagraphProperties,
): Command = command(
    id,
    title,
    toggle = { state -> state.paragraphTargets().toggleOf { read(it.paragraph, state.effective(it.paragraph)) } },
) { state, _ ->
    val allOn = state.paragraphTargets().all { read(it.paragraph, state.effective(it.paragraph)) }
    state.updateParagraphs { it.copy(properties = it.properties.write(!allOn)) }
}

private fun alignment(id: String, title: String, shortcut: String, value: Alignment): Command = command(
    id,
    title,
    shortcut,
    toggle = { state ->
        state.paragraphTargets().toggleOf { state.effective(it.paragraph).alignment == value }
    },
) { state, _ ->
    state.updateParagraphs { it.copy(properties = it.properties.copy(alignment = value)) }
}

/** Líneas mínima y máxima que puede ocupar una letra capital. */
private const val MinDropCapLines = 2
private const val MaxDropCapLines = 6

private fun measure(
    id: String,
    title: String,
    allowed: IntRange,
    read: (ParagraphProperties) -> Int?,
    write: ParagraphProperties.(Int) -> ParagraphProperties,
): Command = command(
    id,
    title,
    values = { state -> state.paragraphTargets().map { read(state.effective(it.paragraph)).toString() }.toSet() },
) { state, args ->
    val value = args.expect<CommandArgs.Number>().value
    require(value in allowed) { "Valor fuera de rango para $id: $value" }
    state.updateParagraphs { it.copy(properties = it.properties.write(value)) }
}

/** En listas cambia de nivel; en el resto mueve la sangría de media pulgada en media pulgada. */
private fun indent(state: EditorState, direction: Int): CommandResult = state.updateParagraphs { paragraph ->
    val ref = state.listRef(paragraph)
    val properties = if (ref != null) {
        paragraph.properties.copy(numbering = ref.copy(level = (ref.level + direction).coerceIn(0, 8)))
    } else {
        val current = state.effective(paragraph).indentStart ?: 0
        val next = (current + direction * 720).coerceIn(0, 31680)
        if (next == current) paragraph.properties else paragraph.properties.copy(indentStart = next)
    }
    paragraph.copy(properties = properties)
}

private val MEASURE = -31680..31680

/** Media pulgada: lo que sangra la primera línea o las demás al elegir una sangría especial. */
private const val SpecialIndentStep = 720

/** Sangría especial de un párrafo, como en Word. */
enum class SpecialIndent { NONE, FIRST_LINE, HANGING }

private fun specialOf(firstLine: Int): SpecialIndent = when {
    firstLine > 0 -> SpecialIndent.FIRST_LINE
    firstLine < 0 -> SpecialIndent.HANGING
    else -> SpecialIndent.NONE
}

/** Los párrafos de lista toman su sangría del nivel: no admiten sangría especial. */
private fun EditorState.indentable(): List<Paragraph> =
    paragraphTargets().map { it.paragraph }.filter { listRef(it) == null }

/**
 * Cambia la sangría especial sin mover la línea que queda más a la izquierda. Si el párrafo
 * ya tiene esa clase de sangría, conserva su medida.
 */
private fun EditorState.withSpecialIndent(paragraph: Paragraph, kind: SpecialIndent): Paragraph {
    if (listRef(paragraph) != null) return paragraph
    val current = effective(paragraph)
    val first = current.firstLineIndent ?: 0
    if (specialOf(first) == kind) return paragraph
    val edge = (current.indentStart ?: 0) + minOf(first, 0)
    val (start, firstLine) = when (kind) {
        SpecialIndent.NONE -> edge to 0
        SpecialIndent.FIRST_LINE -> edge to SpecialIndentStep
        SpecialIndent.HANGING -> edge + SpecialIndentStep to -SpecialIndentStep
    }
    return paragraph.copy(
        properties = paragraph.properties.copy(
            indentStart = start.coerceIn(MEASURE),
            firstLineIndent = firstLine,
        ),
    )
}

private val specialIndent: Command = command(
    "parrafo.sangriaEspecial",
    "Sangría especial",
    enabled = { it.indentable().isNotEmpty() },
    values = { state ->
        state.indentable().map { specialOf(state.effective(it).firstLineIndent ?: 0).name }.toSet()
    },
) { state, args ->
    val name = args.expect<CommandArgs.Text>().value
    val kind = requireNotNull(SpecialIndent.entries.firstOrNull { it.name == name }) {
        "Sangría especial desconocida: $name"
    }
    state.updateParagraphs { state.withSpecialIndent(it, kind) }
}

/** Los tabuladores personalizados del primer párrafo seleccionado (incluidos los del estilo). */
val EditorState.tabStops: List<TabStop>
    get() = paragraphTargets().firstOrNull()?.let { effective(it.paragraph).tabStops }.orEmpty()

private fun EditorState.withTabStops(change: (List<TabStop>) -> List<TabStop>): CommandResult =
    updateParagraphs { paragraph ->
        val stops = change(effective(paragraph).tabStops).sortedBy { it.position }.take(TabStop.MaxStops)
        paragraph.copy(properties = paragraph.properties.copy(tabStops = stops))
    }

private val tabStopCommands: List<Command> = listOf(
    command("parrafo.tabulacion", "Añadir tabulador") { state, args ->
        val stop = args.expect<CommandArgs.TabChoice>().stop
        state.withTabStops { stops -> stops.filterNot { it.position == stop.position } + stop }
    },
    command("parrafo.quitarTabulacion", "Quitar tabulador") { state, args ->
        val position = args.expect<CommandArgs.Number>().value
        state.withTabStops { stops -> stops.filterNot { it.position == position } }
    },
    command("parrafo.borrarTabulaciones", "Quitar todos los tabuladores") { state, _ ->
        // Un párrafo sin tabuladores propios hereda los del estilo, así que solo se vacían los propios.
        state.updateParagraphs { it.copy(properties = it.properties.copy(tabStops = emptyList())) }
    },
)

internal fun paragraphCommands(): List<Command> = tabStopCommands + listOf(
    pagination(
        "parrafo.conSiguiente",
        "Mantener con el siguiente",
        { paragraph, properties -> properties.keepWithNext ?: (paragraph.styleId in KeepWithNextStyles) },
        { copy(keepWithNext = it) },
    ),
    pagination("parrafo.lineasJuntas", "Mantener líneas juntas", { _, p -> p.keepLinesTogether == true }, { copy(keepLinesTogether = it) }),
    pagination("parrafo.saltoAntes", "Salto de página antes", { _, p -> p.pageBreakBefore == true }, { copy(pageBreakBefore = it) }),
    pagination("parrafo.controlViudas", "Control de viudas y huérfanas", { _, p -> p.widowControl != false }, { copy(widowControl = it) }),
    pagination("parrafo.derechaAIzquierda", "De derecha a izquierda", { _, p -> p.rightToLeft == true }, { copy(rightToLeft = it) }),
    command("parrafo.sombreado", "Sombreado del párrafo") { state, args ->
        val color = args.expect<CommandArgs.Color>().argb
        state.updateParagraphs { it.copy(properties = it.properties.copy(shading = color)) }
    },
    command("parrafo.borde", "Borde del párrafo") { state, args ->
        val border = args.expect<CommandArgs.ParagraphBorder>().border
        state.updateParagraphs { it.copy(properties = it.properties.copy(border = border)) }
    },
    alignment("parrafo.alinearIzquierda", "Alinear a la izquierda", "Ctrl+L", Alignment.START),
    alignment("parrafo.centrar", "Centrar", "Ctrl+E", Alignment.CENTER),
    alignment("parrafo.alinearDerecha", "Alinear a la derecha", "Ctrl+R", Alignment.END),
    alignment("parrafo.justificar", "Justificar", "Ctrl+J", Alignment.JUSTIFY),
    command("parrafo.aumentarSangria", "Aumentar sangría o nivel", "Tab") { state, _ -> indent(state, 1) },
    command("parrafo.reducirSangria", "Disminuir sangría o nivel", "Shift+Tab") { state, _ -> indent(state, -1) },
    measure("parrafo.letraCapital", "Letra capital (líneas; 0 la quita)", 0..MaxDropCapLines, { it.dropCap }) {
        copy(dropCap = if (it < MinDropCapLines) null else it)
    },
    measure("parrafo.interlineado", "Interlineado (240 = sencillo)", 120..720, { it.lineSpacing }) {
        copy(lineSpacing = it)
    },
    measure("parrafo.espacioAntes", "Espacio antes del párrafo", 0..31680, { it.spaceBefore }) {
        copy(spaceBefore = it)
    },
    measure("parrafo.espacioDespues", "Espacio después del párrafo", 0..31680, { it.spaceAfter }) {
        copy(spaceAfter = it)
    },
    measure("parrafo.sangriaIzquierda", "Sangría izquierda", MEASURE, { it.indentStart }) { copy(indentStart = it) },
    measure("parrafo.sangriaDerecha", "Sangría derecha", MEASURE, { it.indentEnd }) { copy(indentEnd = it) },
    measure("parrafo.sangriaPrimeraLinea", "Sangría de primera línea", MEASURE, { it.firstLineIndent }) {
        copy(firstLineIndent = it)
    },
    specialIndent,
)
