package com.amaranto.core.engine.layout

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.SheetPlace
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.Document
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.page.mergeSectionWithPrevious
import com.amaranto.core.model.page.splitSectionAt
import com.amaranto.core.model.edit.splitParagraph
import com.amaranto.core.model.block.Paragraph as BodyParagraph
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.ParagraphProperties

/** Espacio mínimo para el contenido al cambiar la hoja: una pulgada en cada sentido. */
private const val MinContent = 1440

/** El lado más largo que admite una hoja: 22 pulgadas. */
private const val MaxSide = 31680

/** Sección donde está el cursor. */
private fun EditorState.section(): Section =
    document.sections[document.sectionIndexOf(selection.focus.blockIndex)]

/** La configuración de la hoja donde está el cursor. */
val EditorState.pageSetup: PageSetup get() = section().pageSetup

/** La marca de agua de la sección donde está el cursor; null si no tiene. */
val EditorState.watermark: String? get() = section().pageSetup.watermark

/** Grosor del borde de página donde está el cursor: 0 sin borde, 1 fino, 2 medio, 3 grueso. */
val EditorState.pageBorderLevel: Int
    get() = section().pageSetup.pageBorder?.let { border ->
        PageBorderWidths.indexOfFirst { it >= border.widthEighthPoints }.let { if (it < 0) PageBorderWidths.size else it + 1 }
    } ?: 0

/** Grosores del borde de página en octavos de punto, del nivel 1 al 3. */
private val PageBorderWidths = listOf(4, 12, 24)

/** El texto del encabezado donde está el cursor, sin el número de página. */
val EditorState.headerText: String get() = textOf(section().header)

/** El texto del pie donde está el cursor, sin el número de página. */
val EditorState.footerText: String get() = textOf(section().footer)

/** Si la sección donde está el cursor tiene encabezado y pie propios en la primera página. */
val EditorState.differentFirstPage: Boolean get() = section().differentFirstPage

/** Si la sección donde está el cursor distingue páginas pares e impares. */
val EditorState.differentOddEven: Boolean get() = section().differentOddEven

/** Textos de las variantes del encabezado y pie donde está el cursor. */
val EditorState.firstHeaderText: String get() = textOf(section().firstHeader)
val EditorState.firstFooterText: String get() = textOf(section().firstFooter)
val EditorState.evenHeaderText: String get() = textOf(section().evenHeader)
val EditorState.evenFooterText: String get() = textOf(section().evenFooter)

private fun textOf(part: HeaderFooter?): String =
    part?.paragraphs.orEmpty().filterNot { it.isPageNumber() }.joinToString("\n") { it.text }

/** La hoja con esos datos, o null si no queda sitio para escribir. */
private fun PageSetup.changedTo(
    size: PageSize = this.size,
    orientation: Orientation = this.orientation,
    margins: Margins = this.margins,
): PageSetup? {
    if (size.width !in MinContent..MaxSide || size.height !in MinContent..MaxSide) return null
    val width = if (orientation == Orientation.PORTRAIT) size.width else size.height
    val height = if (orientation == Orientation.PORTRAIT) size.height else size.width
    if (width - margins.start - margins.end < MinContent) return null
    if (height - margins.top - margins.bottom < MinContent) return null
    // Con columnas, la hoja nueva también tiene que dejar sitio a cada una.
    return runCatching { copy(size = size, orientation = orientation, margins = margins) }.getOrNull()
}

private fun EditorState.changeSetup(change: (PageSetup) -> PageSetup?): CommandResult? {
    val setup = change(section().pageSetup) ?: return null
    return updateSection { it.copy(pageSetup = setup) }
}

private fun EditorState.updateSection(transform: (Section) -> Section): CommandResult {
    val index = document.sectionIndexOf(selection.focus.blockIndex)
    val sections = document.sections.toMutableList()
    sections[index] = transform(sections[index])
    return CommandResult(copy(document = document.copy(sections = sections)))
}

private fun orientation(id: String, title: String, value: Orientation): Command = command(
    id,
    title,
    toggle = { if (it.section().pageSetup.orientation == value) ToggleState.ON else ToggleState.OFF },
) { state, _ ->
    state.changeSetup { it.changedTo(orientation = value) }
}

private fun verticalAlign(id: String, title: String, value: VerticalAlign): Command = command(
    id,
    title,
    toggle = { if (it.section().pageSetup.verticalAlign == value) ToggleState.ON else ToggleState.OFF },
) { state, _ ->
    state.updateSection { it.copy(pageSetup = it.pageSetup.copy(verticalAlign = value)) }
}

private fun paperStyle(id: String, title: String, value: PaperStyle): Command = command(
    id,
    title,
    toggle = { if (it.section().pageSetup.paperStyle == value) ToggleState.ON else ToggleState.OFF },
) { state, _ ->
    state.updateSection { it.copy(pageSetup = it.pageSetup.copy(paperStyle = value)) }
}

private fun Paragraph.isPageNumber() = runs.any { it.field == FieldType.PAGE_NUMBER }

private fun Paragraph.hasTotal() = runs.any { it.field == FieldType.TOTAL_PAGES }

private fun Paragraph.hasToday() = runs.any { it.field == FieldType.TODAY }

/** Los seis lugares donde una sección guarda adornos de página, en el orden de [CommandArgs.Decoration.slot]. */
private fun Section.decorationsOf(slot: Int): HeaderFooter? = when (slot) {
    0 -> header
    1 -> footer
    2 -> firstHeader
    3 -> firstFooter
    4 -> evenHeader
    else -> evenFooter
}

private fun Section.withDecorations(slot: Int, part: HeaderFooter?): Section = when (slot) {
    0 -> copy(header = part)
    1 -> copy(footer = part)
    2 -> copy(firstHeader = part)
    3 -> copy(firstFooter = part)
    4 -> copy(evenHeader = part)
    else -> copy(evenFooter = part)
}

/** Los adornos de página del encabezado o pie [slot] donde está el cursor; vacío si no tiene. */
fun EditorState.pageDecorations(slot: Int): List<Image> =
    if (slot in 0..5) section().decorationsOf(slot)?.shapes.orEmpty() else emptyList()

/** Lado más grande de un adorno al cambiarle el tamaño: el de la hoja más larga. */
private const val MaxDecorationSide = MaxSide

/**
 * Cambia un adorno de página con [change]; devuelve null si el lugar o el número no existen
 * o si [change] no admite el cambio. Si el encabezado queda sin nada, desaparece.
 */
private fun EditorState.changeDecoration(
    args: CommandArgs.Decoration,
    change: (List<Image>, Int) -> List<Image>?,
): CommandResult? {
    if (args.slot !in 0..5) return null
    val part = section().decorationsOf(args.slot) ?: return null
    if (args.index !in part.shapes.indices) return null
    val shapes = change(part.shapes, args.index) ?: return null
    val updated = part.rebuilt(part.paragraphs, shapes)
    return updateSection { it.withDecorations(args.slot, updated) }
}

private fun List<Image>.replacedAt(index: Int, value: Image): List<Image> =
    toMutableList().also { it[index] = value }

private fun decorationCommands(): List<Command> = listOf(
    command("pagina.adornoQuitar", "Quitar adorno de página") { state, args ->
        state.changeDecoration(args.expect<CommandArgs.Decoration>()) { shapes, index ->
            shapes.toMutableList().also { it.removeAt(index) }
        }
    },
    // first = cuánto a la derecha y second = cuánto hacia abajo, en twips.
    command("pagina.adornoMover", "Mover adorno de página") { state, args ->
        val request = args.expect<CommandArgs.Decoration>()
        state.changeDecoration(request) { shapes, index ->
            val shape = shapes[index]
            val x = (shape.offsetX + request.first).coerceIn(0, MaxSide)
            val y = (shape.offsetY + request.second).coerceIn(0, MaxSide)
            shapes.replacedAt(index, shape.copy(offsetX = x, offsetY = y))
        }
    },
    // first = el color (ARGB); second = 0 cambia el relleno y 1 el contorno.
    command("pagina.adornoColor", "Color de adorno de página") { state, args ->
        val request = args.expect<CommandArgs.Decoration>()
        state.changeDecoration(request) { shapes, index ->
            val shape = shapes[index]
            val spec = shape.shape ?: return@changeDecoration null
            val painted = if (request.second == 0) spec.copy(fill = request.first) else spec.copy(stroke = request.first)
            shapes.replacedAt(index, shape.copy(shape = painted))
        }
    },
    // first = porcentaje del tamaño actual (de 10 a 400).
    command("pagina.adornoTamano", "Tamaño de adorno de página") { state, args ->
        val request = args.expect<CommandArgs.Decoration>()
        if (request.first !in 10..400) return@command null
        state.changeDecoration(request) { shapes, index ->
            val shape = shapes[index]
            val width = (shape.width.toLong() * request.first / 100).toInt().coerceIn(1, MaxDecorationSide)
            val height = (shape.height.toLong() * request.first / 100).toInt().coerceIn(1, MaxDecorationSide)
            shapes.replacedAt(index, shape.copy(width = width, height = height))
        }
    },
    // Una copia un poco desplazada, justo encima del original.
    command("pagina.adornoDuplicar", "Duplicar adorno de página") { state, args ->
        state.changeDecoration(args.expect<CommandArgs.Decoration>()) { shapes, index ->
            if (shapes.size >= HeaderFooter.MaxShapes) return@changeDecoration null
            val copy = shapes[index].let {
                it.copy(offsetX = it.offsetX + DuplicateShift, offsetY = it.offsetY + DuplicateShift, group = 0)
            }
            shapes.toMutableList().also { it.add(index + 1, copy) }
        }
    },
    // first = +1 lo sube sobre los demás adornos y -1 lo baja.
    command("pagina.adornoCapa", "Capa de adorno de página") { state, args ->
        val request = args.expect<CommandArgs.Decoration>()
        state.changeDecoration(request) { shapes, index ->
            val shape = shapes[index]
            val layer = (shape.layer + request.first.coerceIn(-1, 1)).coerceIn(-Image.MaxLayer, Image.MaxLayer)
            shapes.replacedAt(index, shape.copy(layer = layer))
        }
    },
)

/** Cuánto se corre una copia de un adorno: un cuarto de pulgada. */
private const val DuplicateShift = 360

/** Los párrafos del pie que son campos automáticos y no texto escrito: se conservan al editar el texto. */
/** El encabezado o pie con otros párrafos pero los mismos adornos de página; null si no queda nada. */
private fun HeaderFooter?.rebuilt(
    paragraphs: List<Paragraph>,
    shapes: List<Image> = this?.shapes.orEmpty(),
): HeaderFooter? {
    return if (paragraphs.isEmpty() && shapes.isEmpty()) null else HeaderFooter(paragraphs, shapes)
}

private fun Paragraph.isAutomatic() = isPageNumber() || hasTotal() || hasToday()

/** Sustituye el texto del encabezado o pie y conserva el número de página. */
private fun rewrite(current: HeaderFooter?, text: String): HeaderFooter? {
    val numbers = current?.paragraphs.orEmpty().filter { it.isAutomatic() }
    val lines = if (text.isEmpty()) emptyList() else text.split('\n').map { Paragraph(listOfNotNull(
        it.takeIf(String::isNotEmpty)?.let(::Run),
    )) }
    val paragraphs = lines + numbers
    return current.rebuilt(paragraphs)
}

private fun togglePageNumbers(footer: HeaderFooter?): HeaderFooter? {
    val paragraphs = footer?.paragraphs.orEmpty()
    val updated = if (paragraphs.any { it.isPageNumber() }) {
        paragraphs.filterNot { it.isPageNumber() }
    } else {
        paragraphs + Paragraph(
            runs = listOf(Run("1", field = FieldType.PAGE_NUMBER)),
            properties = ParagraphProperties(alignment = Alignment.CENTER),
        )
    }
    return footer.rebuilt(updated)
}

/** «Página 3 de 12»: reemplaza al número suelto, o lo quita si ya estaba. */
private fun togglePageOfTotal(footer: HeaderFooter?): HeaderFooter? {
    val paragraphs = footer?.paragraphs.orEmpty()
    val updated = if (paragraphs.any { it.hasTotal() }) {
        paragraphs.filterNot { it.hasTotal() }
    } else {
        paragraphs.filterNot { it.isPageNumber() } + Paragraph(
            runs = listOf(
                Run("Página "),
                Run("1", field = FieldType.PAGE_NUMBER),
                Run(" de "),
                Run("1", field = FieldType.TOTAL_PAGES),
            ),
            properties = ParagraphProperties(alignment = Alignment.CENTER),
        )
    }
    return footer.rebuilt(updated)
}

/** La fecha de hoy, a la derecha del pie: se actualiza sola cada día. */
private fun toggleToday(footer: HeaderFooter?): HeaderFooter? {
    val paragraphs = footer?.paragraphs.orEmpty()
    val updated = if (paragraphs.any { it.hasToday() }) {
        paragraphs.filterNot { it.hasToday() }
    } else {
        paragraphs + Paragraph(
            runs = listOf(Run("", field = FieldType.TODAY)),
            properties = ParagraphProperties(alignment = Alignment.END),
        )
    }
    return footer.rebuilt(updated)
}

/** Abre una sección nueva en el cursor. Fuera de las tablas; el cursor queda al inicio de ella. */
private fun sectionBreak(state: EditorState): CommandResult? {
    val base = state.deleteSelection()
    val position = base.selection.start
    if (position.cell != null) return null
    val document = base.document
    val at: Int
    val prepared = if (document.block(position.blockIndex) is BodyParagraph) {
        val split = document.splitParagraph(position)
        at = split.position.blockIndex
        split.document
    } else {
        // Una imagen o una tabla no se parten: la sección empieza en un párrafo vacío tras ella.
        at = position.blockIndex + 1
        document.replaceBlocks(at, at, listOf(BodyParagraph()))
    }
    val updated = prepared.splitSectionAt(at) ?: return null
    return CommandResult(base.copy(document = updated, selection = Selection(DocPosition(at, 0)), typingFormat = null))
}

/** El número del primer bloque de la sección [index]. */
private fun Document.firstBlockOf(index: Int): Int = sections.take(index).sumOf { it.blocks.size }

private fun CommandArgs.SheetSettings.applyTo(setup: PageSetup): PageSetup? =
    setup.changedTo(size = size, orientation = orientation, margins = margins)

private fun EditorState.updateSheets(allSheets: Boolean, change: (PageSetup) -> PageSetup?): CommandResult? {
    val current = document.sectionIndexOf(selection.focus.blockIndex)
    val sections = document.sections.toMutableList()
    for (index in sections.indices) {
        if (!allSheets && index != current) continue
        val setup = change(sections[index].pageSetup) ?: return null
        sections[index] = sections[index].copy(pageSetup = setup)
    }
    return CommandResult(copy(document = document.copy(sections = sections)))
}

private fun sheetCommands(): List<Command> = listOf(
    command("hoja.insertar", "Insertar hoja nueva") { state, args ->
        val sheet = args.expect<CommandArgs.NewSheet>()
        val document = state.document
        val current = document.sectionIndexOf(state.selection.focus.blockIndex)
        val base = document.sections[current]
        val setup = base.pageSetup.changedTo(size = sheet.size, orientation = sheet.orientation) ?: return@command null
        val created = base.copy(blocks = listOf(BodyParagraph()), pageSetup = setup, differentFirstPage = false)
        val at = when (sheet.place) {
            SheetPlace.BEFORE -> current
            SheetPlace.AFTER -> current + 1
            SheetPlace.END -> document.sections.size
        }
        val sections = document.sections.toMutableList().also { it.add(at, created) }
        val updated = document.copy(sections = sections)
        CommandResult(state.copy(document = updated, selection = Selection(DocPosition(updated.firstBlockOf(at), 0)), typingFormat = null))
    },
    command("hoja.mover", "Mover hoja (-1 sube, 1 baja)") { state, args ->
        val offset = args.expect<CommandArgs.Number>().value
        val document = state.document
        val from = document.sectionIndexOf(state.selection.focus.blockIndex)
        val to = from + offset
        if (offset == 0 || to !in document.sections.indices) return@command null
        val sections = document.sections.toMutableList()
        sections.add(to, sections.removeAt(from))
        val updated = document.copy(sections = sections)
        CommandResult(state.copy(document = updated, selection = Selection(DocPosition(updated.firstBlockOf(to), 0)), typingFormat = null))
    },
    command("pagina.configurarHoja", "Configurar hoja") { state, args ->
        val settings = args.expect<CommandArgs.SheetSettings>()
        state.updateSheets(settings.allSheets) { settings.applyTo(it) }
    },
    command("pagina.restablecer", "Restablecer la hoja") { state, args ->
        val reset = args.expect<CommandArgs.SheetReset>()
        val default = PageSetup()
        state.updateSheets(reset.allSheets) {
            it.changedTo(size = default.size, orientation = default.orientation, margins = default.margins)?.copy(color = null)
        }
    },
)

internal fun layoutCommands(): List<Command> = sheetCommands() + decorationCommands() + listOf(
    command(
        "pagina.saltoSeccion",
        "Salto de sección",
        enabled = { it.selection.start.cell == null && it.selection.end.cell == null },
    ) { state, _ -> sectionBreak(state) },
    command(
        "pagina.quitarSaltoSeccion",
        "Quitar salto de sección",
        enabled = { it.document.sectionIndexOf(it.selection.focus.blockIndex) > 0 },
    ) { state, _ ->
        val index = state.document.sectionIndexOf(state.selection.focus.blockIndex)
        state.document.mergeSectionWithPrevious(index)?.let { CommandResult(state.copy(document = it)) }
    },
    command("pagina.configurarPagina", "Configurar página") { state, args ->
        val setup = args.expect<CommandArgs.Page>().setup
        state.updateSection { it.copy(pageSetup = setup) }
    },
    orientation("pagina.vertical", "Orientación vertical", Orientation.PORTRAIT),
    orientation("pagina.horizontal", "Orientación horizontal", Orientation.LANDSCAPE),
    command("pagina.tamanoPagina", "Tamaño de papel (en vertical, en twips)") { state, args ->
        val size = args.expect<CommandArgs.Size>()
        state.changeSetup { it.changedTo(size = PageSize(size.width, size.height)) }
    },
    command("pagina.margenes", "Márgenes") { state, args ->
        val margins = args.expect<CommandArgs.PageMargins>().margins
        state.changeSetup { it.changedTo(margins = margins) }
    },
    command(
        "pagina.margenesSimetricos",
        "Márgenes simétricos",
        toggle = { if (it.section().pageSetup.mirrorMargins) ToggleState.ON else ToggleState.OFF },
    ) { state, _ ->
        state.updateSection { it.copy(pageSetup = it.pageSetup.copy(mirrorMargins = !it.pageSetup.mirrorMargins)) }
    },
    command("pagina.columnas", "Columnas") { state, args ->
        val count = args.expect<CommandArgs.Number>().value
        val setup = state.pageSetup
        if (count !in 1..PageSetup.MaxColumns) return@command null
        runCatching { setup.copy(columns = count, unevenColumns = emptyList()) }.getOrNull()
            ?.let { state.updateSection { section -> section.copy(pageSetup = it) } }
    },
    command("pagina.colorPagina", "Color de página") { state, args ->
        val color = args.expect<CommandArgs.Color>().argb
        state.updateSection { it.copy(pageSetup = it.pageSetup.copy(color = color)) }
    },
    command("pagina.marcaAgua", "Marca de agua") { state, args ->
        val text = args.expect<CommandArgs.Text>().value.trim()
        if (text.length > PageSetup.MaxWatermark) return@command null
        state.updateSection { it.copy(pageSetup = it.pageSetup.copy(watermark = text.ifEmpty { null })) }
    },
    command("pagina.bordePagina", "Borde de página (0 a 3)") { state, args ->
        val level = args.expect<CommandArgs.Number>().value
        if (level !in 0..PageBorderWidths.size) return@command null
        val border = if (level == 0) null else Border(BorderStyle.SINGLE, PageBorderWidths[level - 1])
        state.updateSection { it.copy(pageSetup = it.pageSetup.copy(pageBorder = border)) }
    },
    command("pagina.encabezado", "Editar encabezado") { state, args ->
        val text = args.expect<CommandArgs.Text>().value
        state.updateSection { it.copy(header = rewrite(it.header, text)) }
    },
    command("pagina.pie", "Editar pie de página") { state, args ->
        val text = args.expect<CommandArgs.Text>().value
        state.updateSection { it.copy(footer = rewrite(it.footer, text)) }
    },
    command("pagina.encabezadoPrimera", "Encabezado de la primera página") { state, args ->
        val text = args.expect<CommandArgs.Text>().value
        state.updateSection { it.copy(firstHeader = rewrite(it.firstHeader, text)) }
    },
    command("pagina.piePrimera", "Pie de la primera página") { state, args ->
        val text = args.expect<CommandArgs.Text>().value
        state.updateSection { it.copy(firstFooter = rewrite(it.firstFooter, text)) }
    },
    command("pagina.encabezadoPar", "Encabezado de las páginas pares") { state, args ->
        val text = args.expect<CommandArgs.Text>().value
        state.updateSection { it.copy(evenHeader = rewrite(it.evenHeader, text)) }
    },
    command("pagina.piePar", "Pie de las páginas pares") { state, args ->
        val text = args.expect<CommandArgs.Text>().value
        state.updateSection { it.copy(evenFooter = rewrite(it.evenFooter, text)) }
    },
    verticalAlign("pagina.verticalArriba", "Contenido arriba", VerticalAlign.TOP),
    verticalAlign("pagina.verticalCentro", "Contenido centrado en la hoja", VerticalAlign.CENTER),
    verticalAlign("pagina.verticalAbajo", "Contenido abajo", VerticalAlign.BOTTOM),
    paperStyle("pagina.fondoLiso", "Papel liso", PaperStyle.PLAIN),
    paperStyle("pagina.fondoRayado", "Papel rayado", PaperStyle.RULED),
    paperStyle("pagina.fondoCuadriculado", "Papel cuadriculado", PaperStyle.GRID),
    paperStyle("pagina.fondoPuntos", "Papel de puntos", PaperStyle.DOTS),
    paperStyle("pagina.fondoMilimetrico", "Papel milimétrico", PaperStyle.MILLIMETER),
    command(
        "pagina.guiones",
        "Guiones al final de línea",
        toggle = { state -> if (state.section().pageSetup.hyphenation) ToggleState.ON else ToggleState.OFF },
    ) { state, _ ->
        state.updateSection { it.copy(pageSetup = it.pageSetup.copy(hyphenation = !it.pageSetup.hyphenation)) }
    },
    command(
        "pagina.numerosLinea",
        "Números de línea",
        toggle = { state -> if (state.section().pageSetup.lineNumbers) ToggleState.ON else ToggleState.OFF },
    ) { state, _ ->
        state.updateSection { it.copy(pageSetup = it.pageSetup.copy(lineNumbers = !it.pageSetup.lineNumbers)) }
    },
    command(
        "pagina.primeraDistinta",
        "Primera página distinta",
        toggle = { state -> if (state.section().differentFirstPage) ToggleState.ON else ToggleState.OFF },
    ) { state, _ ->
        state.updateSection { it.copy(differentFirstPage = !it.differentFirstPage) }
    },
    command(
        "pagina.parImpar",
        "Páginas pares e impares distintas",
        toggle = { state -> if (state.section().differentOddEven) ToggleState.ON else ToggleState.OFF },
    ) { state, _ ->
        state.updateSection { it.copy(differentOddEven = !it.differentOddEven) }
    },
    command(
        "pagina.numerosPagina",
        "Números de página",
        toggle = { state ->
            val on = state.section().footer?.paragraphs?.any { it.isPageNumber() } == true
            if (on) ToggleState.ON else ToggleState.OFF
        },
    ) { state, _ ->
        state.updateSection { it.copy(footer = togglePageNumbers(it.footer)) }
    },
    command(
        "pagina.paginaDeTotal",
        "Página X de Y",
        toggle = { state ->
            if (state.section().footer?.paragraphs?.any { it.hasTotal() } == true) ToggleState.ON else ToggleState.OFF
        },
    ) { state, _ ->
        state.updateSection { it.copy(footer = togglePageOfTotal(it.footer)) }
    },
    command(
        "pagina.fechaEnPie",
        "Fecha de hoy en el pie",
        toggle = { state ->
            if (state.section().footer?.paragraphs?.any { it.hasToday() } == true) ToggleState.ON else ToggleState.OFF
        },
    ) { state, _ ->
        state.updateSection { it.copy(footer = toggleToday(it.footer)) }
    },
)
