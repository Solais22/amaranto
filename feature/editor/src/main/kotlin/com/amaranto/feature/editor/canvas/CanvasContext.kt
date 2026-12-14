package com.amaranto.feature.editor.canvas

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.ParagraphMeasurer
import com.amaranto.core.layout.TableGeometry
import com.amaranto.core.layout.TableGrip
import com.amaranto.core.layout.TextFragment
import com.amaranto.core.layout.TextRole
import com.amaranto.core.layout.autofitWidths
import com.amaranto.core.layout.tableGeometry
import com.amaranto.core.model.edit.regionOf
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import com.amaranto.core.layout.ImageFragment
import com.amaranto.core.layout.ImageGeometry
import com.amaranto.core.layout.ImageGrip
import com.amaranto.core.layout.ImageReshape
import com.amaranto.core.layout.LayoutRect
import com.amaranto.core.layout.LayoutEngine
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.model.Outline
import com.amaranto.core.model.references.References
import com.amaranto.core.model.references.SubjectIndex
import com.amaranto.feature.editor.input.InputController
import com.amaranto.feature.editor.media.ImageStore
import kotlin.math.abs

enum class Handle { START, END, CARET }

/** Dónde está un asa en la pantalla y los extremos del cursor al que va unida. */
data class HandlePlace(val handle: Handle, val center: Offset, val caretTop: Offset, val caretBottom: Offset) {
    val caretMiddle: Offset get() = (caretTop + caretBottom) / 2f
}

/** Un asa que se está arrastrando. */
class HandleDrag(
    val handle: Handle,
    /** El otro extremo de la selección, que no se mueve; null al mover solo el cursor. */
    val fixed: DocPosition?,
    /** Distancia del dedo al cursor al tocar: evita que la selección salte al empezar. */
    val grab: Offset,
    var pointer: Offset,
) {
    var moved = false
}

/** El arrastre de un borde o de un punto de una tabla. [resize] es cómo quedaría al soltar. */
@Stable
class TableDrag(val geometry: TableGeometry, val grip: TableGrip, val onDot: Boolean) {
    var resize by mutableStateOf(geometry.drag(grip, 0f, 0f))

    /** Si un dedo que se movió [delta] quiere arrastrar la tabla y no desplazar la hoja. */
    fun accepts(delta: Offset): Boolean = when (grip) {
        is TableGrip.Column -> abs(delta.x) >= abs(delta.y)
        is TableGrip.Row -> abs(delta.y) >= abs(delta.x)
        TableGrip.Corner -> true
    }
}

/** Lo que se muestra sobre la hoja además del texto. */
@Stable
/** Cómo se usa la hoja: editando, solo leyendo o escribiendo con enfoque. */
enum class ViewMode { EDIT, READING, FOCUS }

class CanvasState {
    /** El modo de la hoja; en lectura no se edita y en enfoque solo destaca el párrafo actual. */
    var mode by mutableStateOf(ViewMode.EDIT)

    var menuVisible by mutableStateOf(false)

    /** Muestra un asa bajo el cursor, tras colocarlo con un toque. */
    var caretHandle by mutableStateOf(false)

    /** Punto que amplía la lupa; [Offset.Unspecified] la oculta. */
    var magnifier by mutableStateOf(Offset.Unspecified)

    var drag by mutableStateOf<HandleDrag?>(null)

    var tableDrag by mutableStateOf<TableDrag?>(null)

    /** El arrastre de un punto de imagen en curso, con el hueco que tendría. */
    var imageDrag by mutableStateOf<ImageDrag?>(null)

    /** Con una foto seleccionada, sus lados recortan en vez de estirar. */
    var cropMode by mutableStateOf(false)

    /** Lo que muestra el menú de un objeto (imagen o figura) seleccionado. */
    var objectMode by mutableStateOf(ObjectMenuMode.MAIN)

    /** El objeto que el dedo está moviendo libremente, con lo que lleva recorrido. */
    var objectDrag by mutableStateOf<ObjectDrag?>(null)
}

/** Páginas del menú de un objeto: lo principal, el ajuste, el alineado y el aviso tras soltarlo. */
enum class ObjectMenuMode { MAIN, WRAP, ALIGN, PLACED }

/** Un objeto que se mueve con el dedo; [delta] son los píxeles recorridos desde que se tocó. */
data class ObjectDrag(val page: Int, val fragment: ImageFragment, val delta: Offset)

/** Un punto de una imagen que el dedo arrastra; [preview] es el hueco que tendría al soltar. */
data class ImageDrag(
    val position: DocPosition,
    val page: Int,
    val fragment: ImageFragment,
    val grip: ImageGrip,
    val maxWidth: Float,
    val preview: LayoutRect? = null,
    val result: ImageReshape? = null,
)

/** Reúne lo que necesitan los gestos y el dibujo de la hoja. */
class CanvasContext(
    val session: EditorSession,
    val input: InputController,
    val viewport: ViewportState,
    val ui: CanvasState,
    /** Mide desde la pantalla lo que hace falta para ajustar tablas. */
    private val measurer: ParagraphMeasurer,
    /** Las imágenes del documento, para dibujarlas. */
    val images: ImageStore,
    /** La paginación más reciente. */
    val layout: () -> DocumentLayout?,
) {
    /** Las dudas de gramática encontradas, para subrayarlas y listarlas. */
    val grammar = GrammarMarks()

    private var measuredTable: Pair<DocumentLayout, TableGeometry>? = null

    /**
     * La página de cada título del índice tal como quedará el documento con el índice puesto. Se
     * pagina un borrador dos veces: el índice ocupa páginas y mueve los títulos que le siguen.
     * Es una paginación completa que corre al pulsar el botón, no al escribir.
     */
    fun tocPages(): List<Int> {
        val document = session.state.document
        val after = session.state.selection.end.blockIndex
        var pages = List(References.tocHeadingCount(document)) { 1 }
        repeat(2) {
            val draft = References.insertToc(document, after, pages).first
            val laidOut = LayoutEngine(measurer).layout(draft)
            val headings = Outline.of(draft).filter { it.level < References.TOC_LEVELS }
            pages = headings.mapIndexed { index, heading ->
                (laidOut.pageOfBlock(heading.position.blockIndex) ?: pages.getOrElse(index) { 0 }) + 1
            }
        }
        return pages
    }

    /**
     * La página de cada leyenda de [label] tal como quedará el documento con su índice puesto. Igual
     * que [tocPages]: se pagina un borrador dos veces porque el índice mueve lo que le sigue.
     */
    fun figuresPages(label: String): List<Int> {
        val document = session.state.document
        val after = session.state.selection.end.blockIndex
        var pages = List(References.figuresCount(document, label)) { 1 }
        repeat(2) {
            val draft = References.insertFigures(document, after, label, pages).first
            val laidOut = LayoutEngine(measurer).layout(draft)
            pages = References.captionBlocks(draft, label).mapIndexed { index, block ->
                (laidOut.pageOfBlock(block) ?: pages.getOrElse(index) { 0 }) + 1
            }
        }
        return pages
    }

    /**
     * La página de cada marca del índice analítico (en el orden de [SubjectIndex.marks]) tal como
     * quedará el documento con su índice puesto. Se pagina un borrador dos veces, como [tocPages].
     */
    fun subjectPages(): List<Int> {
        val document = session.state.document
        val after = session.state.selection.end.blockIndex
        var pages = List(SubjectIndex.marks(document).size) { 1 }
        repeat(2) {
            val draft = SubjectIndex.insert(document, after, pages).first
            val laidOut = LayoutEngine(measurer).layout(draft)
            pages = SubjectIndex.marks(draft).mapIndexed { index, mark ->
                (laidOut.pageOfBlock(mark.block) ?: pages.getOrElse(index) { 0 }) + 1
            }
        }
        return pages
    }

    /** La tabla donde está el cursor, medida sobre la paginación actual. */
    fun activeTable(): TableGeometry? {
        val current = layout() ?: return null
        val selection = session.state.selection
        val block = selection.focus.blockIndex
        if (selection.focus.cell == null || selection.anchor.cell == null || selection.anchor.blockIndex != block) {
            return null
        }
        // Se pide en cada cuadro al desplazar: solo se mide al cambiar la paginación o la tabla.
        measuredTable?.let { (from, geometry) -> if (from === current && geometry.blockIndex == block) return geometry }
        return current.tableGeometry(block)?.also { measuredTable = current to it }
    }

    /**
     * Lo que se puede arrastrar de la tabla activa al tocar en [touch]. Las distancias van en
     * píxeles: [offset] separa los puntos de la tabla y los alcances dicen cuán cerca hay que tocar.
     */
    fun tableAt(touch: Offset, offset: Float, dotReach: Float, lineReach: Float): TableDrag? {
        if (!viewport.ready) return null
        val geometry = activeTable()?.takeIf(::isUpToDate) ?: return null
        val point = viewport.toPage(touch)
        val hit = geometry.hitAt(
            point.page,
            point.x,
            point.y,
            offset = viewport.toUnits(offset),
            dotReach = viewport.toUnits(dotReach),
            lineReach = viewport.toUnits(lineReach),
        ) ?: return null
        return TableDrag(geometry, hit.grip, hit.onDot)
    }

    /** Con la paginación atrasada las medidas serían las de antes. */
    private fun isUpToDate(geometry: TableGeometry): Boolean {
        val document = session.state.document
        return geometry.blockIndex < document.blockCount && document.block(geometry.blockIndex) === geometry.table
    }

    /** [delta] es lo que se ha movido el dedo desde que tocó, en píxeles. */
    fun moveTableDrag(drag: TableDrag, delta: Offset) {
        drag.resize = drag.geometry.drag(drag.grip, viewport.toUnits(delta.x), viewport.toUnits(delta.y))
    }

    /** Aplica el arrastre de una vez, como un solo paso de deshacer. */
    fun finishTableDrag(drag: TableDrag) {
        val resize = drag.resize
        val unchanged = resize.rowHeights.isEmpty() &&
            resize.columnWidths == drag.geometry.drag(drag.grip, 0f, 0f).columnWidths
        if (unchanged || !isUpToDate(drag.geometry)) return
        if (session.state.selection.focus.blockIndex != drag.geometry.blockIndex) return
        session.execute("tabla.redimensionar", CommandArgs.TableShape(resize.columnWidths, resize.rowHeights))
    }

    /** Las medidas que ajustan la tabla activa a lo que contiene, o null fuera de una tabla. */
    fun autofitShape(): CommandArgs.TableShape? {
        val block = activeTable()?.blockIndex ?: return null
        return autofitWidths(session.state.document, block, measurer)?.let { CommandArgs.TableShape(it) }
    }

    /** Las medidas que igualan las filas elegidas (con una sola, todas), o null si ya son iguales. */
    fun evenRowsShape(): CommandArgs.TableShape? {
        val geometry = activeTable()?.takeIf(::isUpToDate) ?: return null
        val selection = session.state.selection
        val from = selection.anchor.cell ?: return null
        val to = selection.focus.cell ?: return null
        val region = geometry.table.regionOf(from, to)
        val rows = if (region.top == region.bottom) geometry.table.rows.indices else region.top..region.bottom
        return geometry.distributedHeights(rows)?.let { CommandArgs.TableShape(geometry.table.columnWidths, it) }
    }

    /** La imagen seleccionada entera, con su página, o null si lo seleccionado es otra cosa. */
    fun selectedImage(): Pair<Int, ImageFragment>? {
        val current = layout() ?: return null
        val selection = session.state.selection
        if (selection.isCollapsed || selection.start.copy(offset = 0) != selection.end.copy(offset = 0)) return null
        return current.imagePlacement(selection.start)
    }

    /** El punto de la imagen seleccionada que hay bajo [touch], si lo hay. */
    fun imageGripAt(touch: Offset, reach: Float): ImageDrag? {
        if (!viewport.ready) return null
        val (page, fragment) = selectedImage() ?: return null
        val point = viewport.toPage(touch)
        if (point.page != page) return null
        val grip = ImageGeometry.gripAt(
            fragment.bounds, point.x, point.y, viewport.toUnits(reach),
            cropAllowed = fragment.image.rotationDegrees == 0,
        ) ?: return null
        val setup = layout()?.pages?.getOrNull(page)?.setup ?: return null
        return ImageDrag(fragment.position, page, fragment, grip, LayoutUnits.fromTwips(setup.contentWidth))
    }

    /** [delta] es lo que se ha movido el dedo desde que tocó, en píxeles. */
    fun moveImageDrag(drag: ImageDrag, delta: Offset) {
        val result = ImageGeometry.reshape(
            drag.fragment.image, drag.fragment.bounds, drag.grip,
            viewport.toUnits(delta.x), viewport.toUnits(delta.y), drag.maxWidth, ui.cropMode,
        )
        val preview = ImageGeometry.resultingBounds(drag.fragment.image, drag.fragment.bounds, drag.grip, result)
        ui.imageDrag = drag.copy(preview = preview, result = result)
    }

    fun finishImageDrag(drag: ImageDrag) {
        val result = drag.result ?: return
        val image = drag.fragment.image
        if (result.width == image.width && result.height == image.height && result.crop == image.crop) return
        session.execute("imagen.deformar", CommandArgs.ImageShape(result.width, result.height, result.crop))
    }

    /** Selecciona entera la imagen de [position], para darle formato o moverla. */
    fun selectImage(position: DocPosition) {
        val chosen = Selection(position.copy(offset = 0), position.copy(offset = 1))
        session.execute("seleccion.fijar", CommandArgs.Select(chosen))
    }

    private fun isFree(image: com.amaranto.core.model.block.Image) =
        image.wrap == com.amaranto.core.model.block.TextWrap.BEHIND ||
            image.wrap == com.amaranto.core.model.block.TextWrap.IN_FRONT

    /** Si [screen] cae sobre la imagen seleccionada y esta ya flota: se mueve arrastrando su cuerpo. */
    fun freeImageBodyAt(screen: Offset): Boolean {
        if (!viewport.ready) return false
        val (page, fragment) = selectedImage() ?: return false
        if (!isFree(fragment.image)) return false
        val point = viewport.toPage(screen)
        return point.page == page && fragment.bounds.contains(point.x, point.y)
    }

    /** Anota cuánto lleva recorrido el objeto que se mueve, para dibujar dónde quedaría. */
    fun moveObjectDrag(drag: ObjectDrag) {
        ui.objectDrag = drag
    }

    /** Aplica el movimiento de una vez, como un solo paso de deshacer. */
    fun finishObjectDrag(drag: ObjectDrag) {
        moveWithinPage(drag.page, drag.fragment, viewport.toUnits(drag.delta.x), viewport.toUnits(drag.delta.y))
    }

    /** Empuja el objeto seleccionado (flechas de la cinta) sin sacarlo de su hoja. */
    fun nudgeSelected(dxTwips: Int, dyTwips: Int) {
        val (page, fragment) = selectedImage() ?: return
        moveWithinPage(page, fragment, LayoutUnits.fromTwips(dxTwips), LayoutUnits.fromTwips(dyTwips))
    }

    /**
     * Mueve [fragment] lo que pida el gesto, pero limitado a la hoja [page] en la que está anclado:
     * un objeto flotante no puede quedar fuera del papel.
     */
    private fun moveWithinPage(page: Int, fragment: ImageFragment, requestedX: Float, requestedY: Float) {
        var moveX = requestedX
        var moveY = requestedY
        layout()?.pages?.getOrNull(page)?.setup?.let { setup ->
            val box = fragment.bounds
            val pageWidth = LayoutUnits.fromTwips(setup.width)
            val pageHeight = LayoutUnits.fromTwips(setup.height)
            // Si el objeto es más grande que la hoja, el tope inferior nunca queda por debajo del superior.
            moveX = moveX.coerceIn(-box.left, maxOf(pageWidth - box.right, -box.left))
            moveY = moveY.coerceIn(-box.top, maxOf(pageHeight - box.bottom, -box.top))
        }
        val dx = LayoutUnits.toTwips(moveX)
        val dy = LayoutUnits.toTwips(moveY)
        if (dx == 0 && dy == 0) return
        session.execute("imagen.mover", CommandArgs.Nudge(dx, dy))
    }

    /**
     * Alinea el objeto seleccionado con la página: [horizontal] de -1 (izquierda) a 1 (derecha)
     * y [vertical] de -1 (arriba) a 1 (abajo), 0 es el centro; null deja ese eje como está.
     */
    fun alignSelected(horizontal: Int?, vertical: Int?) {
        val (page, fragment) = selectedImage() ?: return
        val setup = layout()?.pages?.getOrNull(page)?.setup ?: return
        val box = fragment.bounds
        if (horizontal != null && !isFree(fragment.image) && vertical == null) {
            // Una imagen que va en el renglón se alinea como un párrafo.
            val side = when (horizontal) {
                -1 -> com.amaranto.core.model.style.Alignment.START
                0 -> com.amaranto.core.model.style.Alignment.CENTER
                else -> com.amaranto.core.model.style.Alignment.END
            }
            session.execute("imagen.alinear", CommandArgs.ImageAlign(side))
            return
        }
        val left = LayoutUnits.fromTwips(setup.margins.start)
        val contentWidth = LayoutUnits.fromTwips(setup.contentWidth)
        val top = LayoutUnits.fromTwips(setup.margins.top)
        val bottom = LayoutUnits.fromTwips(setup.height - setup.margins.bottom)
        val dx = when (horizontal) {
            null -> 0f
            -1 -> left - box.left
            0 -> left + (contentWidth - box.width) / 2 - box.left
            else -> left + contentWidth - box.width - box.left
        }
        val dy = when (vertical) {
            null -> 0f
            -1 -> top - box.top
            0 -> top + (bottom - top - box.height) / 2 - box.top
            else -> bottom - box.height - box.top
        }
        val moveX = LayoutUnits.toTwips(dx)
        val moveY = LayoutUnits.toTwips(dy)
        if (moveX != 0 || moveY != 0) session.execute("imagen.mover", CommandArgs.Nudge(moveX, moveY))
    }

    /** La posición de la imagen que hay bajo un punto de la pantalla, si la hay. */
    fun imageAt(screen: Offset): DocPosition? {
        val current = layout() ?: return null
        if (!viewport.ready) return null
        val point = viewport.toPage(screen)
        val page = current.pages.getOrNull(point.page) ?: return null
        val hit = page.fragments.lastOrNull { it is ImageFragment && it.bounds.contains(point.x, point.y) }
        return (hit as? ImageFragment)?.position
    }

    /** Posición del texto más cercana a un punto de la pantalla. */
    fun positionAt(screen: Offset): DocPosition? {
        val current = layout() ?: return null
        if (!viewport.ready) return null
        val point = viewport.toPage(screen)
        return current.positionAt(point.page, point.x, point.y)
    }

    /**
     * Si el punto cae sobre un párrafo (y no en un margen o entre hojas). [slack] es la
     * tolerancia en píxeles: con la hoja entera a la vista, las líneas son muy finas.
     */
    fun isOnText(screen: Offset, slack: Float): Boolean {
        val current = layout() ?: return false
        if (!viewport.ready) return false
        val point = viewport.toPage(screen)
        val page = current.pages.getOrNull(point.page) ?: return false
        val extra = viewport.toUnits(slack)
        return page.fragments.any {
            it is TextFragment && it.role == TextRole.BODY &&
                point.x >= it.bounds.left - extra && point.x <= it.bounds.right + extra &&
                point.y >= it.bounds.top - extra && point.y <= it.bounds.bottom + extra
        }
    }

    /** Rectángulo del cursor en la pantalla, como par (arriba, abajo). */
    fun caretOnScreen(position: DocPosition): Pair<Offset, Offset>? {
        val current = layout() ?: return null
        val box = current.caret(position) ?: return null
        if (!viewport.ready || box.page >= viewport.stack.count) return null
        return viewport.toScreen(box.page, box.x, box.top) to viewport.toScreen(box.page, box.x, box.bottom)
    }

    /**
     * Asas visibles, con la del final primero porque gana si se superponen. Como en el diseño
     * de referencia, la del final va encima de la línea y las demás debajo.
     */
    fun handles(radius: Float): List<HandlePlace> {
        val selection = session.state.selection
        val wanted = when {
            !selection.isCollapsed -> listOf(Handle.END to selection.end, Handle.START to selection.start)
            ui.caretHandle -> listOf(Handle.CARET to selection.focus)
            else -> emptyList()
        }
        return wanted.mapNotNull { (handle, position) ->
            val (top, bottom) = caretOnScreen(position) ?: return@mapNotNull null
            val center = if (handle == Handle.END) top - Offset(0f, radius) else bottom + Offset(0f, radius)
            HandlePlace(handle, center, top, bottom)
        }
    }

    /**
     * El asa que se agarra al tocar en [touch], o null. Cada asa solo responde del lado de la
     * línea en el que cuelga: así tocar el texto junto a ella sigue siendo tocar el texto.
     */
    fun handleAt(touch: Offset, radius: Float, reach: Float, overlap: Float): HandlePlace? =
        handles(radius).firstOrNull {
            val onItsSide = if (it.handle == Handle.END) {
                touch.y <= it.caretTop.y + overlap
            } else {
                touch.y >= it.caretBottom.y - overlap
            }
            onItsSide && (it.center - touch).getDistance() <= reach
        }

    /** Mueve la selección hasta donde lleva el dedo que arrastra un asa. */
    fun applyDrag(drag: HandleDrag) {
        val position = positionAt(drag.pointer - drag.grab) ?: return
        val fixed = drag.fixed
        when {
            fixed == null -> session.select(Selection(position))
            // Las asas no se pueden juntar: la selección nunca queda vacía.
            position != fixed -> session.select(Selection(fixed, position))
        }
        magnify(position)
    }

    fun magnify(position: DocPosition) {
        val (top, bottom) = caretOnScreen(position) ?: return
        ui.magnifier = Offset(bottom.x, (top.y + bottom.y) / 2)
    }
}
