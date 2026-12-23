package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.edit.cellsIn
import com.amaranto.core.model.edit.isCellRange
import com.amaranto.core.model.edit.regionOf
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.text.Graphemes
import com.amaranto.core.model.text.codePointLength
import kotlin.math.abs

/** Rectángulo en unidades de maquetación, relativo a la esquina de su página. */
data class LayoutRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(x: Float, y: Float): Boolean = x >= left && x < right && y >= top && y < bottom

    /** Distancia de [x] al rectángulo en horizontal; 0 si cae dentro. */
    fun horizontalDistance(x: Float): Float = maxOf(left - x, x - right, 0f)

    fun verticalDistance(y: Float): Float = maxOf(top - y, y - bottom, 0f)
}

enum class TextRole { BODY, LIST_LABEL, HEADER, FOOTER }

/** Algo que se dibuja en una página. */
sealed interface Fragment {
    val bounds: LayoutRect
}

/**
 * Líneas consecutivas de un párrafo en una página. [position] apunta al párrafo con offset 0;
 * [paragraphTop] es donde quedaría el borde superior del párrafo completo.
 */
class TextFragment(
    val position: DocPosition,
    val text: String,
    val measured: MeasuredParagraph,
    val firstLine: Int,
    val lastLine: Int,
    val x: Float,
    val paragraphTop: Float,
    override val bounds: LayoutRect,
    val role: TextRole = TextRole.BODY,
    /** Fondo del párrafo (ARGB) y marco; los lleva cada trozo del párrafo en su página. */
    val shading: Int? = null,
    val border: com.amaranto.core.model.block.Border? = null,
) : Fragment {
    val length: Int = text.codePointLength

    val isStart: Boolean get() = firstLine == 0
    val isEnd: Boolean get() = lastLine == measured.lines.lastIndex

    fun lineTop(line: Int): Float = paragraphTop + measured.lines[line].top

    fun lineBottom(line: Int): Float = paragraphTop + measured.lines[line].bottom

    /** Línea (de las del párrafo) donde se dibuja el cursor en [offset]. */
    fun lineOf(offset: Int): Int = measured.lines.indexOfLast { it.start <= offset }.coerceAtLeast(0)

    /** Último offset en el que puede quedar el cursor sin saltar a otra línea. */
    fun lastCaretOffset(line: Int): Int {
        val metrics = measured.lines[line]
        return if (line == measured.lines.lastIndex) length else maxOf(metrics.start, metrics.end - 1)
    }

    /** Offset de la línea [line] más cercano a [pageX]. Nunca parte un emoji ni un acento. */
    fun offsetAt(line: Int, pageX: Float): Int {
        val metrics = measured.lines[line]
        val last = lastCaretOffset(line)
        val local = pageX - x
        var offset = metrics.start
        var best = offset
        var distance = abs(measured.caretX(line, offset) - local)
        while (offset < last) {
            val next = Graphemes.nextBoundary(text, offset)
            if (next > last || next <= offset) break
            offset = next
            val candidate = abs(measured.caretX(line, offset) - local)
            if (candidate < distance) {
                distance = candidate
                best = offset
            }
        }
        return best
    }
}

/**
 * Una imagen ya colocada. [decoration] es un adorno de página (de un encabezado o pie): se dibuja,
 * pero no se puede tocar, seleccionar ni mover como las imágenes del cuerpo.
 */
class ImageFragment(
    val position: DocPosition,
    val image: Image,
    override val bounds: LayoutRect,
    val decoration: Boolean = false,
) : Fragment

/** Marca de un salto de página manual. */
class BreakFragment(val position: DocPosition, override val bounds: LayoutRect) : Fragment

/** Fondo y bordes de una celda. Un borde nulo no se dibuja. */
class CellFragment(
    val position: DocPosition,
    override val bounds: LayoutRect,
    val shading: Int?,
    val top: Border?,
    val bottom: Border?,
    val start: Border,
    val end: Border,
    /** El radio de cada esquina de la celda que es esquina de la tabla; sin redondeo si no hay ninguna. */
    val corners: CellCorners = CellCorners.None,
) : Fragment

/** Radios, en unidades de maquetación, de las cuatro esquinas de una celda. */
data class CellCorners(
    val topStart: Float = 0f,
    val topEnd: Float = 0f,
    val bottomEnd: Float = 0f,
    val bottomStart: Float = 0f,
) {
    val isRound: Boolean get() = topStart > 0f || topEnd > 0f || bottomEnd > 0f || bottomStart > 0f

    /** Los radios sin pasar de la mitad del ancho ni del alto de una celda de [width] × [height]. */
    fun fitted(width: Float, height: Float): CellCorners {
        val limit = minOf(width, height) / 2f
        return CellCorners(minOf(topStart, limit), minOf(topEnd, limit), minOf(bottomEnd, limit), minOf(bottomStart, limit))
    }

    companion object {
        val None = CellCorners()

        /**
         * Las esquinas de la celda [c] de la fila [r] en una tabla de [rows] filas y [cells] celdas en esa
         * fila, con el radio [radius]: solo las de fuera de la tabla se redondean.
         */
        fun of(radius: Float, r: Int, rows: Int, c: Int, cells: Int): CellCorners {
            if (radius <= 0f) return None
            val first = r == 0
            val last = r == rows - 1
            val start = c == 0
            val end = c == cells - 1
            return CellCorners(
                topStart = if (first && start) radius else 0f,
                topEnd = if (first && end) radius else 0f,
                bottomEnd = if (last && end) radius else 0f,
                bottomStart = if (last && start) radius else 0f,
            )
        }
    }
}

/** El bloque del cuerpo al que pertenece [fragment], o null si es de un encabezado o pie. */
internal fun bodyBlockOf(fragment: Fragment): Int? = when (fragment) {
    is TextFragment -> fragment.position.blockIndex.takeIf { fragment.role == TextRole.BODY }
    is ImageFragment -> fragment.position.blockIndex
    is BreakFragment -> fragment.position.blockIndex
    is CellFragment -> fragment.position.blockIndex
}

/**
 * Una página. Sus [fragments] pueden crearse la primera vez que se piden: así una tabla de cientos
 * de miles de celdas solo gasta memoria y tiempo en las páginas que de verdad se ven. Las páginas
 * ya creadas se pueden soltar si falta memoria y se vuelven a crear al pedirlas.
 * [firstBlock] y [lastBlock] son el primer y último bloque del cuerpo que tocan la página.
 */
class PageLayout internal constructor(
    val setup: PageSetup,
    ready: List<Fragment>?,
    private val build: (() -> List<Fragment>)?,
    firstBlock: Int,
    lastBlock: Int,
    /** Bloque y línea con que empieza la página si lo primero que lleva es texto; -1 si no. */
    internal val startBlock: Int = -1,
    internal val startLine: Int = -1,
    /** La medida del párrafo con que empieza la página; sirve para saber si otra pasada lo partió igual. */
    internal val startMeasured: MeasuredParagraph? = null,
    /** Si al acabar la página aún había una imagen con texto alrededor. */
    internal val endsBesideImage: Boolean = false,
) {
    constructor(setup: PageSetup, fragments: List<Fragment>) : this(setup, fragments, null, -1, -1) {
        computeRange = true
    }

    val width: Float = LayoutUnits.fromTwips(setup.width)
    val height: Float = LayoutUnits.fromTwips(setup.height)

    private var computeRange = false
    private var first = firstBlock
    private var last = lastBlock

    @Volatile
    private var strong: List<Fragment>? = ready

    @Volatile
    private var soft: java.lang.ref.SoftReference<List<Fragment>>? = null

    val fragments: List<Fragment>
        get() {
            strong?.let { return it }
            soft?.get()?.let { return it }
            return synchronized(this) {
                strong ?: soft?.get() ?: build!!().also { soft = java.lang.ref.SoftReference(it) }
            }
        }

    /** Primer bloque del cuerpo que toca la página; [Int.MAX_VALUE] si no toca ninguno. */
    val firstBlock: Int get() = range().first

    /** Último bloque del cuerpo que toca la página; -1 si no toca ninguno. */
    val lastBlock: Int get() = range().second

    private fun range(): Pair<Int, Int> {
        if (computeRange) {
            synchronized(this) {
                if (computeRange) {
                    var low = Int.MAX_VALUE
                    var high = -1
                    for (fragment in fragments) {
                        val block = bodyBlockOf(fragment) ?: continue
                        if (block < low) low = block
                        if (block > high) high = block
                    }
                    first = low
                    last = high
                    computeRange = false
                }
            }
        }
        return first to last
    }
}

/** Dónde se dibuja el cursor. */
data class CaretBox(val page: Int, val x: Float, val top: Float, val bottom: Float)

/** Posición alcanzada al moverse en vertical, con la columna que hay que recordar. */
data class VerticalMove(val position: DocPosition, val goalX: Float)

/**
 * Documento repartido en páginas, con las consultas que convierten posiciones en coordenadas y
 * al revés. Las posiciones fuera de rango se ajustan: puede haber una edición más reciente
 * que esta maquetación.
 */
class DocumentLayout(
    val document: Document,
    val pages: List<PageLayout>,
    /** Falso si solo se maquetó el principio del documento: faltan páginas por calcular. */
    val complete: Boolean = true,
) {

    private class Placed(val page: Int, val fragment: Fragment)

    /** Mayor último bloque visto hasta cada página: crece siempre, así se puede buscar por mitades. */
    private val reach: IntArray by lazy {
        var top = -1
        IntArray(pages.size) { index ->
            top = maxOf(top, pages[index].lastBlock)
            top
        }
    }

    /** La página (desde 0) donde empieza el bloque [block] del cuerpo, o null si no está en la maquetación. */
    fun pageOfBlock(block: Int): Int? = pagesTouching(block).firstOrNull()

    /** Las páginas que tocan el bloque [block], sin crear los fragmentos de las demás. */
    private fun pagesTouching(block: Int): List<Int> {
        var low = 0
        var high = pages.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (reach[middle] >= block) high = middle else low = middle + 1
        }
        val result = ArrayList<Int>(2)
        var index = low
        while (index < pages.size) {
            val page = pages[index]
            if (page.lastBlock >= 0 && page.firstBlock > block) break
            if (block in page.firstBlock..page.lastBlock) result.add(index)
            index++
        }
        return result
    }

    private fun placedIn(key: DocPosition): List<Placed> {
        var result: MutableList<Placed>? = null
        for (page in pagesTouching(key.blockIndex)) {
            for (fragment in pages[page].fragments) {
                if (editableKey(fragment) != key) continue
                (result ?: ArrayList<Placed>(1).also { result = it }).add(Placed(page, fragment))
            }
        }
        return result ?: emptyList()
    }

    private fun editableKey(fragment: Fragment): DocPosition? = when (fragment) {
        is TextFragment -> fragment.position.takeIf { fragment.role == TextRole.BODY }
        is ImageFragment -> fragment.position
        is BreakFragment -> fragment.position
        is CellFragment -> null
    }

    /** La imagen que empieza en [position] y la página donde quedó, o null si no hay. */
    fun imagePlacement(position: DocPosition): Pair<Int, ImageFragment>? =
        placedFor(position)?.firstNotNullOfOrNull { placed ->
            (placed.fragment as? ImageFragment)?.let { placed.page to it }
        }

    private fun placedFor(position: DocPosition): List<Placed>? = placedIn(position.copy(offset = 0)).ifEmpty { null }

    fun caret(position: DocPosition): CaretBox? {
        val placed = placedFor(position) ?: return tableCaret(position)
        val first = placed.first()
        return when (val fragment = first.fragment) {
            is TextFragment -> {
                val offset = position.offset.coerceIn(0, fragment.length)
                val line = fragment.lineOf(offset)
                val owner = placed.firstOrNull { line <= (it.fragment as TextFragment).lastLine } ?: placed.last()
                val target = owner.fragment as TextFragment
                CaretBox(
                    owner.page,
                    target.x + target.measured.caretX(line, offset),
                    target.lineTop(line),
                    target.lineBottom(line),
                )
            }
            else -> {
                val bounds = fragment.bounds
                val x = if (position.offset == 0) bounds.left else bounds.right
                CaretBox(first.page, x, bounds.top, bounds.bottom)
            }
        }
    }

    /** Cursor antes o después de una tabla: en su primera o última celda. */
    private fun tableCaret(position: DocPosition): CaretBox? {
        if (position.cell != null) return null
        var result: CaretBox? = null
        for (page in pagesTouching(position.blockIndex)) {
            for (fragment in pages[page].fragments) {
                if (fragment !is CellFragment || fragment.position.blockIndex != position.blockIndex) continue
                val bounds = fragment.bounds
                if (position.offset == 0) return CaretBox(page, bounds.left, bounds.top, bounds.bottom)
                result = CaretBox(page, bounds.right, bounds.top, bounds.bottom)
            }
        }
        return result
    }

    /** Posición editable más cercana al punto ([x], [y]) de la página [page]. */
    fun positionAt(page: Int, x: Float, y: Float): DocPosition? {
        if (pages.isEmpty()) return null
        val index = page.coerceIn(0, pages.lastIndex)
        val fragments = pages[index].fragments
        var candidates = fragments.filter { editableKey(it) != null }
        if (candidates.isEmpty()) {
            // Página sin contenido: el final de la anterior.
            for (previous in index - 1 downTo 0) {
                val last = pages[previous].fragments.lastOrNull { editableKey(it) != null } ?: continue
                return endOf(last)
            }
            return null
        }
        val cell = fragments.firstOrNull { it is CellFragment && it.bounds.contains(x, y) } as CellFragment?
        if (cell != null) {
            val address = cell.position.cell
            val inside = candidates.filter {
                val key = editableKey(it)
                key != null && key.blockIndex == cell.position.blockIndex &&
                    key.cell?.row == address?.row && key.cell?.cell == address?.cell
            }
            if (inside.isNotEmpty()) candidates = inside
        }
        val target = candidates.minWith(
            compareBy<Fragment> { it.bounds.verticalDistance(y) }.thenBy { it.bounds.horizontalDistance(x) },
        )
        return when (target) {
            is TextFragment -> {
                var line = target.firstLine
                while (line < target.lastLine && y >= target.lineBottom(line)) line++
                target.position.copy(offset = target.offsetAt(line, x))
            }
            else -> {
                val bounds = target.bounds
                editableKey(target)?.copy(offset = if (x < (bounds.left + bounds.right) / 2) 0 else 1)
            }
        }
    }

    private fun endOf(fragment: Fragment): DocPosition? = when (fragment) {
        is TextFragment -> fragment.position.copy(offset = fragment.lastCaretOffset(fragment.lastLine))
        else -> editableKey(fragment)?.copy(offset = 1)
    }

    /** Rectángulos que resaltan en la página [page] el tramo entre [start] y [end]. */
    fun selectionRects(page: Int, start: DocPosition, end: DocPosition): List<LayoutRect> {
        val layout = pages.getOrNull(page) ?: return emptyList()
        val range = DocRange(start, end)
        if (range.isCellRange()) return cellRects(layout, range)
        val result = ArrayList<LayoutRect>()
        for (fragment in layout.fragments) {
            val key = editableKey(fragment) ?: continue
            val length = if (fragment is TextFragment) fragment.length else 1
            val first = key
            val last = key.copy(offset = length)
            if (end < first || start > last) continue
            val from = if (start > first) minOf(start.offset, length) else 0
            val to = if (end < last) end.offset else length
            val continues = end > last
            if (fragment !is TextFragment) {
                if (from == 0 && to == 1) result.add(fragment.bounds)
                continue
            }
            for (line in fragment.firstLine..fragment.lastLine) {
                val metrics = fragment.measured.lines[line]
                val isLast = line == fragment.measured.lines.lastIndex
                val lineFrom = maxOf(from, metrics.start)
                val lineTo = minOf(to, metrics.end)
                val showsBreak = continues && isLast
                if (lineFrom > lineTo || (lineFrom == lineTo && !showsBreak)) continue
                val a = fragment.x + fragment.measured.caretX(line, lineFrom)
                val b = fragment.x + fragment.measured.caretX(line, lineTo)
                val extra = if (showsBreak) (fragment.lineBottom(line) - fragment.lineTop(line)) * BreakMarkRatio else 0f
                result.add(
                    LayoutRect(minOf(a, b), fragment.lineTop(line), maxOf(a, b) + extra, fragment.lineBottom(line)),
                )
            }
        }
        return result
    }

    /** Entre celdas distintas se resalta el rectángulo de celdas, no el texto en orden de lectura. */
    private fun cellRects(layout: PageLayout, range: DocRange): List<LayoutRect> {
        val block = range.start.blockIndex
        val table = (if (block < document.blockCount) document.block(block) else null) as? Table
            ?: return emptyList()
        val from = range.start.cell ?: return emptyList()
        val to = range.end.cell ?: return emptyList()
        // La maquetación puede ir un paso atrás respecto a la selección.
        if (listOf(from, to).any { it.cell >= (table.rows.getOrNull(it.row)?.cells?.size ?: 0) }) return emptyList()
        val cells = table.cellsIn(table.regionOf(from, to)).toSet()
        return layout.fragments.filter { fragment ->
            val address = (fragment as? CellFragment)?.position?.takeIf { it.blockIndex == block }?.cell
            address != null && (address.row to address.cell) in cells
        }.map { it.bounds }
    }

    /** Principio de la línea visual donde está [position]. */
    fun lineStart(position: DocPosition): DocPosition {
        val (fragment, line) = lineAt(position) ?: return position.copy(offset = 0)
        return position.copy(offset = fragment.measured.lines[line].start)
    }

    fun lineEnd(position: DocPosition): DocPosition {
        val (fragment, line) = lineAt(position) ?: return position.copy(offset = 1)
        return position.copy(offset = fragment.lastCaretOffset(line))
    }

    private fun lineAt(position: DocPosition): Pair<TextFragment, Int>? {
        val fragment = placedFor(position)?.firstOrNull()?.fragment as? TextFragment ?: return null
        return fragment to fragment.lineOf(position.offset.coerceIn(0, fragment.length))
    }

    /**
     * Posición una línea arriba ([direction] -1) o abajo (+1). [goalX] mantiene la columna entre
     * pulsaciones. Devuelve null en la primera o la última línea.
     */
    fun moveVertically(position: DocPosition, direction: Int, goalX: Float? = null): VerticalMove? {
        val caret = caret(position) ?: return null
        val goal = goalX ?: caret.x
        var page = caret.page
        var edge: Float? = if (direction > 0) caret.bottom else caret.top
        while (page in pages.indices) {
            var best: TextFragment? = null
            var bestLine = 0
            var bestGap = Float.MAX_VALUE
            var bestSide = Float.MAX_VALUE
            for (fragment in pages[page].fragments) {
                if (fragment !is TextFragment || fragment.role != TextRole.BODY) continue
                for (line in fragment.firstLine..fragment.lastLine) {
                    val limit = edge
                    val gap = when {
                        direction > 0 -> fragment.lineTop(line) - (limit ?: 0f)
                        else -> (limit ?: pages[page].height) - fragment.lineBottom(line)
                    }
                    if (gap < -Tolerance) continue
                    // Entre columnas de una tabla gana la que está bajo el cursor. Fuera de las
                    // tablas manda la cercanía vertical, aunque el párrafo tenga sangría.
                    val side = if (fragment.position.cell == null) {
                        0f
                    } else {
                        maxOf(0f, fragment.bounds.horizontalDistance(goal) - CellMargin)
                    }
                    if (side < bestSide || (side == bestSide && gap < bestGap)) {
                        best = fragment
                        bestLine = line
                        bestGap = gap
                        bestSide = side
                    }
                }
            }
            val found = best
            if (found != null) {
                return VerticalMove(found.position.copy(offset = found.offsetAt(bestLine, goal)), goal)
            }
            page += direction
            edge = null
        }
        return null
    }

    private companion object {
        /** Ancho de la marca que muestra que la selección incluye el salto de párrafo. */
        const val BreakMarkRatio = 0.25f
        const val Tolerance = 0.5f

        /** Margen interior de las celdas de Word (108 twips), con holgura. */
        val CellMargin = LayoutUnits.fromTwips(120)
    }
}
