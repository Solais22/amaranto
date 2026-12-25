package com.amaranto.core.engine.insert

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.edit.placeBlock
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.Alignment

/** Imagen seleccionada (o junto a la que está el cursor). */
private fun EditorState.selectedImage(): Image? {
    val start = selection.start
    val end = selection.end
    if (!start.inSameContainer(end) || start.localIndex != end.localIndex) return null
    return document.blockAt(start) as? Image
}

/** La imagen seleccionada, para quien necesita saber qué es (por ejemplo, si es una forma editable). */
val EditorState.selectedPicture: Image? get() = selectedImage()

/** Ancho útil en twips: el de la celda si el cursor está en una tabla, o el de la página. */
private fun EditorState.availableWidth(position: DocPosition): Int {
    val address = position.cell
        ?: return document.sections[document.sectionIndexOf(position.blockIndex)].pageSetup.contentWidth
    val table = document.block(position.blockIndex) as Table
    val first = table.rows[address.row].gridStart(address.cell)
    val span = table.cell(address.row, address.cell).gridSpan
    return table.columnWidths.subList(first, first + span).sum()
}

/** Inserta la imagen, la ajusta al ancho disponible y la deja seleccionada. */
private fun insertImage(state: EditorState, args: CommandArgs): CommandResult {
    val source = args.expect<CommandArgs.Picture>().image
    val base = state.deleteSelection()
    val position = base.selection.start
    val maximum = base.availableWidth(position)
    val image = if (source.width <= maximum) {
        source
    } else {
        val height = (source.height.toLong() * maximum / source.width).toInt()
        source.copy(width = maximum, height = maxOf(1, height))
    }
    val placed = base.document.placeBlock(position, image)
    val index = placed.position.localIndex - 1
    val selection = Selection(placed.position.at(index, 0), placed.position.at(index, 1))
    return CommandResult(base.copy(document = placed.document, selection = selection, typingFormat = null))
}

/** Pone los dibujos a mano en su sitio, todos en un mismo paso de deshacer. */
private fun insertDrawings(state: EditorState, args: CommandArgs): CommandResult? {
    val items = args.expect<CommandArgs.Drawings>().items
    if (items.isEmpty()) return null
    var document = state.document
    // De atrás hacia delante, para que cada índice siga apuntando a su bloque.
    for ((after, image) in items.sortedByDescending { it.first }) {
        val index = (after + 1).coerceIn(0, document.blockCount)
        document = document.replaceBlocks(index, index, listOf(image))
    }
    fun shifted(position: DocPosition): DocPosition {
        var index = position.blockIndex
        for (after in items.map { it.first }.sorted()) if (after < index) index++
        return position.copy(blockIndex = index)
    }
    val selection = Selection(shifted(state.selection.anchor), shifted(state.selection.focus))
    return CommandResult(state.copy(document = document, selection = selection, typingFormat = null))
}

/**
 * Deja una página vacía donde está el cursor, con el cursor en ella: lo que había después
 * pasa a la página siguiente.
 */
private fun insertBlankPage(state: EditorState): CommandResult? {
    val base = state.deleteSelection()
    val position = base.selection.start
    if (position.cell != null) return null
    val index = position.localIndex
    // Al principio de una página basta con la hoja en blanco y su salto.
    val atTop = position.offset == 0 && (index == 0 || base.document.block(index - 1) == PageBreak)
    val (document, blank) = if (atTop) {
        base.document.replaceBlocks(index, index, listOf(Paragraph(), PageBreak)) to index
    } else {
        val placed = base.document.placeBlock(position, PageBreak)
        val after = placed.position.localIndex
        placed.document.replaceBlocks(after, after, listOf(Paragraph(), PageBreak)) to after
    }
    val cursor = Selection(DocPosition(blank, 0))
    return CommandResult(base.copy(document = document, selection = cursor, typingFormat = null))
}

/** Cambia la imagen seleccionada por [image]. */
private fun EditorState.withImage(image: Image): CommandResult {
    val at = selection.start
    return CommandResult(copy(document = document.replaceInContainer(at, at.localIndex, at.localIndex + 1, listOf(image))))
}

/** Mismo aspecto, con [width] de ancho (en twips). */
private fun Image.scaledToWidth(width: Int): Image =
    copy(width = width, height = maxOf(1, (height.toLong() * width / this.width).toInt()))

/** Las imágenes con texto alrededor no se sueltan: se vuelven a anclar a otro párrafo, como en Office. */
fun Image.wrapsText(): Boolean =
    wrap == TextWrap.SQUARE || wrap == TextWrap.TIGHT || wrap == TextWrap.TOP_AND_BOTTOM

/**
 * La imagen seleccionada del cuerpo, con texto alrededor, pasa al lugar [dest] (su índice final
 * entre los bloques) y se alinea a [align]; el texto se acomoda solo alrededor de su nuevo sitio.
 * Devuelve null si no se puede (no es una imagen así, está en una celda o es el único bloque).
 */
fun EditorState.reanchored(dest: Int, align: Alignment): EditorState? {
    val image = selectedImage()?.takeIf { it.wrapsText() } ?: return null
    val at = selection.start
    if (at.cell != null || document.blockCount < 2) return null
    val from = at.localIndex
    val target = dest.coerceIn(0, document.blockCount - 1)
    val moved = image.copy(align = align, offsetX = 0, offsetY = 0)
    val without = document.replaceBlocks(from, from + 1, emptyList())
    val placed = without.replaceBlocks(target, target, listOf(moved))
    val anchor = DocPosition(target, selection.anchor.offset)
    val focus = DocPosition(target, selection.focus.offset)
    return copy(document = placed, selection = Selection(anchor, focus))
}

/** Solo las imágenes detrás o delante del texto se mueven libremente. */
private fun isFree(image: Image) = image.wrap == TextWrap.BEHIND || image.wrap == TextWrap.IN_FRONT

private const val MaxOffset = 20000

/** Solo un objeto suelto del cuerpo, medido desde su párrafo, puede apartar el texto. */
private fun EditorState.canReserve(): Boolean =
    selection.start.cell == null && selectedImage()?.let { isFree(it) && !it.fromPageTop } == true

/** El objeto seleccionado (y los de su grupo que van seguidos) pasa a apartar el texto, o deja de hacerlo. */
private fun EditorState.toggledReserve(): EditorState? {
    val image = selectedImage()?.takeIf { canReserve() } ?: return null
    val at = selection.start.blockIndex
    val reserve = if (image.reserve == TextReserve.NONE) TextReserve.BAND else TextReserve.NONE
    fun mate(index: Int): Image? = (document.blocks.getOrNull(index) as? Image)
        ?.takeIf { image.group != 0 && it.group == image.group && isFree(it) && !it.fromPageTop }
    var from = at
    var to = at + 1
    while (from > 0 && mate(from - 1) != null) from--
    while (mate(to) != null) to++
    val changed = (from until to).map { (document.block(it) as Image).copy(reserve = reserve) }
    return copy(document = document.replaceBlocks(from, to, changed))
}

private fun imageCommand(id: String, title: String, change: (Image, CommandArgs) -> Image): Command =
    command(id, title, enabled = { it.selectedImage() != null }) { state, args ->
        state.selectedImage()?.let { image ->
            val at = state.selection.start
            val updated = state.document.replaceInContainer(
                at, at.localIndex, at.localIndex + 1, listOf(change(image, args)),
            )
            CommandResult(state.copy(document = updated))
        }
    }

/** Un cambio en el orden de apilado de los objetos sueltos (ver [zMoved]). */
private fun zCommand(id: String, title: String, move: ZMove): Command =
    command(id, title, enabled = { it.selectedImage() != null }) { state, _ ->
        state.zMoved(move)?.let { CommandResult(state.copy(document = it)) }
    }

internal fun imageCommands(): List<Command> = groupCommands() + listOf(
    command("insertar.imagen", "Insertar imagen", execute = ::insertImage),
    command("insertar.dibujo", "Dibujar") { state, args -> insertDrawings(state, args) },
    command(
        "insertar.saltoPagina",
        "Salto de página",
        "Ctrl+Enter",
        enabled = { it.selection.start.cell == null && it.selection.end.cell == null },
    ) { state, _ ->
        val base = state.deleteSelection()
        val position = base.selection.start
        if (position.cell != null) null else CommandResult(base.after(base.document.placeBlock(position, PageBreak)))
    },
    command(
        "insertar.paginaEnBlanco",
        "Página en blanco",
        enabled = { it.selection.start.cell == null && it.selection.end.cell == null },
    ) { state, _ -> insertBlankPage(state) },
    imageCommand("imagen.redimensionar", "Cambiar tamaño de imagen") { image, args ->
        val size = args.expect<CommandArgs.Size>()
        image.copy(width = size.width, height = size.height)
    },
    imageCommand("imagen.escalar", "Escalar imagen") { image, args ->
        val percent = args.expect<CommandArgs.Number>().value.coerceIn(MinPercent, MaxPercent)
        image.scaledToWidth(maxOf(MinWidth, (image.width.toLong() * percent / 100).toInt()))
    },
    command("imagen.anchoDePagina", "Ajustar al ancho", enabled = { it.selectedImage() != null }) { state, _ ->
        state.selectedImage()?.let { state.withImage(it.scaledToWidth(state.availableWidth(state.selection.start))) }
    },
    imageCommand("imagen.girar", "Girar imagen") { image, args ->
        val degrees = (args as? CommandArgs.Number)?.value ?: 90
        image.copy(rotationDegrees = Math.floorMod(image.rotationDegrees + degrees, 360))
    },
    imageCommand("imagen.deformar", "Cambiar imagen") { image, args ->
        val shape = args.expect<CommandArgs.ImageShape>()
        image.copy(
            width = maxOf(MinWidth, shape.width),
            height = maxOf(1, shape.height),
            crop = if (image.shape != null) Crop() else shape.crop,
        )
    },
    imageCommand("imagen.recortar", "Recortar imagen") { image, args ->
        // Las figuras no se recortan: se estiran.
        if (image.shape != null) image else image.copy(crop = args.expect<CommandArgs.Cropping>().crop)
    },
    imageCommand("imagen.ajusteTexto", "Ajuste de texto") { image, args ->
        // Elegir un ajuste a mano deja de apartar el texto como venía de Word.
        image.copy(wrap = args.expect<CommandArgs.Wrapping>().wrap, reserve = TextReserve.NONE)
    },
    imageCommand("imagen.brilloContraste", "Brillo y contraste") { image, args ->
        val adjust = args.expect<CommandArgs.ImageAdjust>()
        image.copy(
            brightness = adjust.brightness.coerceIn(-Image.MaxAdjust, Image.MaxAdjust),
            contrast = adjust.contrast.coerceIn(-Image.MaxAdjust, Image.MaxAdjust),
        )
    },
    imageCommand("imagen.tonoColor", "Estilo de color de la imagen") { image, args ->
        image.copy(tone = args.expect<CommandArgs.ImageToneChoice>().tone)
    },
    command(
        "imagen.mover",
        "Mover imagen",
        enabled = { it.selectedImage() != null },
    ) { state, args ->
        val image = state.selectedImage() ?: return@command null
        val move = args.expect<CommandArgs.Nudge>()
        val at = state.selection.start
        // Mover libremente saca la imagen del renglón: una imagen en línea pasa a flotar delante del texto.
        val moved = image.copy(
            wrap = if (isFree(image)) image.wrap else TextWrap.IN_FRONT,
            offsetX = (image.offsetX + move.dx).coerceIn(-MaxOffset, MaxOffset),
            offsetY = (image.offsetY + move.dy).coerceIn(-MaxOffset, MaxOffset),
        )
        var updated = state.document.replaceInContainer(at, at.localIndex, at.localIndex + 1, listOf(moved))
        // Los compañeros de grupo se mueven lo mismo, en el mismo paso de deshacer.
        if (at.cell == null && isFree(image)) {
            updated = updated.withGroupMoved(image, at.blockIndex, move.dx, move.dy, MaxOffset)
        }
        CommandResult(state.copy(document = updated))
    },
    command(
        "imagen.reanclar",
        "Mover imagen con el texto",
        enabled = { it.selectedImage()?.wrapsText() == true },
    ) { state, args ->
        val move = args.expect<CommandArgs.Reanchor>()
        state.reanchored(move.dest, move.align)?.let { CommandResult(it) }
    },
    command(
        "imagen.apartarTexto",
        "Apartar el texto",
        enabled = { it.canReserve() },
    ) { state, _ -> state.toggledReserve()?.let { CommandResult(it) } },
    zCommand("imagen.alFrente", "Traer al frente", ZMove.FRONT),
    zCommand("imagen.alFondo", "Enviar atrás", ZMove.BACK),
    zCommand("imagen.capaArriba", "Subir una capa", ZMove.FORWARD),
    zCommand("imagen.capaAbajo", "Bajar una capa", ZMove.BACKWARD),
    imageCommand("imagen.alinear", "Alinear imagen") { image, args ->
        image.copy(align = args.expect<CommandArgs.ImageAlign>().alignment)
    },
    command(
        "imagen.figura",
        "Estilo de la forma",
        enabled = { it.selectedImage()?.shape != null },
    ) { state, args ->
        val change = args.expect<CommandArgs.ShapeChange>()
        val image = state.selectedImage()?.takeIf { it.shape != null } ?: return@command null
        val at = state.selection.start
        val updated = state.document.replaceInContainer(
            at, at.localIndex, at.localIndex + 1,
            listOf(image.copy(mediaId = change.mediaId, shape = change.spec)),
        )
        CommandResult(state.copy(document = updated))
    },
    imageCommand("imagen.textoAlternativo", "Texto alternativo") { image, args ->
        image.copy(altText = args.expect<CommandArgs.Text>().value)
    },
)

private const val MinPercent = 10
private const val MaxPercent = 400

/** Una imagen no se encoge por debajo de esto (unos 0,2 cm), para no perderla de vista. */
private const val MinWidth = 100
