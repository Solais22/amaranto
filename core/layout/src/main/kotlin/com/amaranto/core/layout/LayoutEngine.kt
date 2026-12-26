package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.VerticalPosition
import com.amaranto.core.model.style.KeepWithNextStyles
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import java.util.IdentityHashMap

/**
 * Reparte un documento en páginas. Recuerda las medidas de la pasada anterior, así que al
 * escribir solo se vuelve a medir el párrafo que cambió. No es seguro entre hilos: úsese
 * siempre desde el mismo hilo de fondo.
 */
class LayoutEngine(private val measurer: ParagraphMeasurer) {

    /** La fecha de hoy, para el campo de fecha de encabezados y pies (las pruebas la fijan). */
    internal var today: () -> java.time.LocalDate = { java.time.LocalDate.now() }

    /** Falso fuerza el reparto completo de las tablas (sirve para comparar en las pruebas). */
    internal var lazyTables = true

    private var measured = HashMap<ParagraphRequest, MeasuredParagraph>()
    private var used = HashMap<ParagraphRequest, MeasuredParagraph>()

    /** Alturas de filas de tabla ya calculadas (por identidad de la fila) y las usadas en esta pasada. */
    private var rowHeights = IdentityHashMap<TableRow, RowHeight>()
    private var usedRowHeights = IdentityHashMap<TableRow, RowHeight>()

    /** Lo medido al dibujar páginas de tabla; otro hilo lo usa, así que es concurrente. */
    private var later = java.util.concurrent.ConcurrentHashMap<ParagraphRequest, java.lang.ref.SoftReference<MeasuredParagraph>>()

    /** Párrafos medidos de verdad desde que se creó el motor. */
    var measureCount: Int = 0
        private set

    /** La última maquetación completa y lo que se usó para hacerla, para rehacer solo lo que cambió. */
    private var lastDocument: Document? = null
    private var lastLayout: DocumentLayout? = null
    private var lastLabels: Map<DocPosition, String> = emptyMap()

    /** Pasadas parciales seguidas desde la última completa; cada cierto número se hace una completa. */
    private var partialRuns = 0

    /** Páginas que se reutilizaron de la maquetación anterior desde que se creó el motor. */
    var reusedPages: Int = 0
        private set

    /** Pasadas que solo rehicieron una parte del documento. */
    var partialCount: Int = 0
        private set

    /** Hasta dónde llega lo que puede reutilizarse de la maquetación anterior en la pasada actual. */
    private var resync: Resync? = null

    /** Cómo reanudar una pasada: desde qué página y bloque, y qué bloques son idénticos al final. */
    private class Resync(val old: DocumentLayout, val page: Int, val firstBlock: Int, val dirtyEnd: Int, val canJoin: Boolean)

    /** Señal interna: la página nueva empieza igual que la [oldPage] de antes, el resto vale tal cual. */
    private class Converged(val oldPage: Int) : RuntimeException(null, null, false, false)

    /** Páginas que se pueden crear en la pasada actual; más allá se corta la maquetación. */
    private var pageLimit = Int.MAX_VALUE

    /** Señal interna: se alcanzó [pageLimit]. Sin traza, porque solo sirve para salir del reparto. */
    private class LimitReached : RuntimeException(null, null, false, false)

    /**
     * Reparte el documento. Con [maxPages] solo se maqueta el principio: las primeras [maxPages]
     * páginas, completas, y [DocumentLayout.complete] es falso si quedó documento por repartir.
     * Sirve para enseñar enseguida un documento enorme mientras se calcula el resto.
     */
    fun layout(document: Document, maxPages: Int = Int.MAX_VALUE): DocumentLayout {
        if (maxPages == Int.MAX_VALUE) partial(document)?.let { return it }
        return pass(document, maxPages, ListLabels.compute(document), null)
    }

    /**
     * Rehace solo lo que cambió respecto a la última maquetación completa: las páginas anteriores a
     * la edición se reutilizan y, cuando una página nueva empieza exactamente como una de antes,
     * también todas las siguientes. Null si no se puede y hay que repartir todo.
     */
    private fun partial(document: Document): DocumentLayout? {
        val before = lastDocument ?: return null
        val old = lastLayout ?: return null
        if (!old.complete || partialRuns >= FullEvery) return null
        // Una banda reservada depende de lo que ya hay en la hoja: esos documentos se reparten enteros.
        if (document.blocks.any { it is Image && it.reserve != TextReserve.NONE }) return null
        if (document.styles !== before.styles && document.styles != before.styles) return null
        if (document.numbering !== before.numbering && document.numbering != before.numbering) return null
        if (document.sections.size != before.sections.size) return null
        // El total de páginas está en cada encabezado o pie: si cambia, cambian todos.
        if (usesTotalPages(document)) return null
        // Con varias columnas el estado de la página al empezar un bloque no es siempre el de una página nueva.
        if (document.sections.any { it.pageSetup.columns > 1 }) return null
        // Con márgenes simétricos una página depende de si es par: no se reutilizan las anteriores.
        if (document.sections.any { it.pageSetup.mirrorMargins }) return null
        for (i in document.sections.indices) {
            val a = before.sections[i]
            val b = document.sections[i]
            if (a !== b && !sameFrame(a, b)) return null
        }
        val a = before.blocks
        val b = document.blocks
        var first = 0
        while (first < a.size && first < b.size && a[first] === b[first]) first++
        if (first == a.size && first == b.size) {
            // Los bloques son los mismos (cambió otra cosa, como un comentario): la misma disposición.
            return DocumentLayout(document, old.pages, true).also {
                lastDocument = document
                lastLayout = it
            }
        }
        var endOld = a.size
        var endNew = b.size
        while (endOld > first && endNew > first && a[endOld - 1] === b[endNew - 1]) {
            endOld--
            endNew--
        }
        val labels = ListLabels.compute(document)
        if (labels != lastLabels) return null
        val pages = old.pages
        // El bloque anterior al cambio también cuenta: si su página tenía hueco, lo nuevo puede caber en ella.
        val anchor = (first - 1).coerceAtLeast(0)
        var page = pages.indexOfFirst { it.lastBlock >= anchor }
        if (page < 0) page = pages.lastIndex
        // Se retrocede hasta una página que empieza con un bloque entero y no comparte bloque con la anterior.
        while (page > 0) {
            val previous = pages[page - 1].lastBlock
            val current = pages[page].firstBlock
            // Una página que acaba junto a una imagen puede dejar a su párrafo medido a medias para la siguiente.
            if (current != Int.MAX_VALUE && previous in 0 until current && current <= anchor && !pages[page - 1].endsBesideImage) break
            page--
        }
        val firstBlock = if (page == 0) 0 else pages[page].firstBlock
        val resume = Resync(old, page, firstBlock, endNew - 1, canJoin = a.size == b.size)
        return pass(document, Int.MAX_VALUE, labels, resume)
    }

    /** Si dos secciones tienen la misma hoja, encabezados y pies; los bloques se comparan aparte. */
    private fun sameFrame(a: Section, b: Section): Boolean =
        a.pageSetup == b.pageSetup && a.header == b.header && a.footer == b.footer &&
            a.differentFirstPage == b.differentFirstPage && a.firstHeader == b.firstHeader &&
            a.firstFooter == b.firstFooter && a.differentOddEven == b.differentOddEven &&
            a.evenHeader == b.evenHeader && a.evenFooter == b.evenFooter

    private fun pass(document: Document, maxPages: Int, labels: Map<DocPosition, String>, resume: Resync?): DocumentLayout {
        pageLimit = maxPages.coerceAtLeast(1)
        used = HashMap(if (resume == null) measured.size else 64)
        usedRowHeights = IdentityHashMap()
        later = java.util.concurrent.ConcurrentHashMap()
        resync = resume
        val labelled = labels.keys.mapTo(HashSet()) { it.blockIndex }
        val pages = ArrayList<PageBuilder>()
        val skipBefore = resume?.firstBlock ?: 0
        var sectionStart = 0
        var complete = true
        var joined = -1
        try {
            document.sections.forEachIndexed { sectionIndex, section ->
                val count = section.blocks.size
                val start = sectionStart
                sectionStart += count
                if (start + count <= skipBefore && count > 0) return@forEachIndexed
                val from = (skipBefore - start).coerceAtLeast(0)
                if (from == 0) {
                    startSection(pages, sectionIndex, section)
                } else if (pages.isEmpty()) {
                    // Se reanuda en mitad de una sección: la página donde empieza ya existía.
                    addPage(pages, PageBuilder(sectionIndex, section, even = false))
                }
                var broken = -1
                for (offset in from until count) {
                    val block = section.blocks[offset]
                    val blockIndex = start + offset
                    val position = DocPosition(blockIndex, 0)
                    // Los dibujos van antes que su párrafo: el salto de columna de este los lleva consigo.
                    if (block is Paragraph || block is Image) {
                        var holder = offset
                        while (section.blocks.getOrNull(holder) is Image) holder++
                        val paragraph = section.blocks.getOrNull(holder) as? Paragraph
                        if (paragraph?.properties?.columnBreakBefore == true && broken != holder) {
                            broken = holder
                            if (pages.last().hasContent) newPage(pages)
                        }
                    }
                    when (block) {
                        is Paragraph -> placeParagraph(pages, document, block, position, labels[position])
                        is PageBreak -> placeBreak(pages, position)
                        is Image -> if (block.reserve == TextReserve.NONE) {
                            placeImage(pages, block, position)
                        } else if (offset == from || (section.blocks[offset - 1] as? Image)?.reserve.let { it == null || it == TextReserve.NONE }) {
                            // Los objetos seguidos que apartan el texto comparten origen: se colocan juntos.
                            placeReserved(pages, document, section.blocks, offset, blockIndex, labels)
                        }
                        is Table -> {
                            clearSide(pages.last())
                            pages.last().closeBands()
                            placeTable(pages, document, block, blockIndex, labels, labelled)
                            pages.last().let { it.inkBottom = it.y }
                        }
                    }
                }
            }
        } catch (_: LimitReached) {
            // La página que iba a abrirse no existe: las anteriores están completas.
            complete = false
        } catch (found: Converged) {
            // La página en construcción es idéntica a una anterior: se descarta y se reutilizan las viejas.
            joined = found.oldPage
            pages.removeAt(pages.lastIndex)
        } finally {
            pageLimit = Int.MAX_VALUE
            resync = null
        }
        pages.forEach { page ->
            // Entre objetos sueltos manda la capa; con la misma capa, el orden del documento.
            page.front.sortBy { it.image.layer }
            page.fragments.addAll(page.front)
            orderBehind(page.fragments)
        }
        val offset = resume?.page ?: 0
        // Para saber si una página abre sección hace falta la sección de la que la precede.
        var previousSection = if (offset == 0) -1 else document.sectionIndexOf(resume!!.old.pages[offset - 1].lastBlock)
        val fields = PageFields(offset + pages.size, todayText())
        pages.forEachIndexed { index, page ->
            val firstOfSection = offset + index == 0 || previousSection != page.sectionIndex
            placeHeaderAndFooter(document, page, offset + index, firstOfSection, fields)
            placeNotes(document, page)
            previousSection = page.sectionIndex
        }
        if (complete) {
            if (resume == null) {
                // Copia: el reparto de tablas sigue leyendo [used] desde otro hilo y [measured] se amplía.
                measured = HashMap(used)
                rowHeights = usedRowHeights
            } else {
                // Solo se midió lo tocado: lo anterior sigue valiendo y se añade lo nuevo.
                measured.putAll(used)
                rowHeights.putAll(usedRowHeights)
            }
        } else {
            // Una pasada cortada no vio todo el documento: se conserva también lo anterior.
            // Se copia en vez de añadir, porque las páginas ya entregadas leen el mapa viejo.
            measured = HashMap(measured).also { it.putAll(used) }
            rowHeights = IdentityHashMap(rowHeights).also { it.putAll(usedRowHeights) }
        }
        val finished = ArrayList<PageLayout>()
        if (resume != null) finished.addAll(resume.old.pages.subList(0, offset))
        pages.mapTo(finished) { finish(it) }
        if (joined >= 0) finished.addAll(resume!!.old.pages.subList(joined, resume.old.pages.size))
        if (resume != null) {
            reusedPages += offset + (if (joined >= 0) resume.old.pages.size - joined else 0)
            partialCount++
            partialRuns++
        } else if (complete) {
            partialRuns = 0
        }
        val result = DocumentLayout(document, finished, complete)
        if (complete) {
            lastDocument = document
            lastLayout = result
            lastLabels = labels
        }
        return result
    }

    /** La página terminada: sus fragmentos, o la receta para crearlos si hay tablas por dibujar. */
    /** El mismo fragmento [dy] unidades más abajo. */
    private fun Fragment.shifted(dy: Float): Fragment {
        val moved = bounds.copy(top = bounds.top + dy, bottom = bounds.bottom + dy)
        return when (this) {
            is TextFragment -> TextFragment(position, text, measured, firstLine, lastLine, x, paragraphTop + dy, moved, role, shading, border)
            is ImageFragment -> ImageFragment(position, image, moved)
            is BreakFragment -> BreakFragment(position, moved)
            is CellFragment -> CellFragment(position, moved, shading, top, bottom, start, end, corners)
        }
    }

    /**
     * Baja el contenido de la hoja si la sección lo pide centrado o abajo. Solo se hace en hojas de
     * una columna, sin notas al pie y sin tablas diferidas: ahí no se conoce el alto o chocaría.
     */
    private fun alignVertically(page: PageBuilder) {
        val setup = page.section.pageSetup
        if (setup.verticalAlign == VerticalAlign.TOP || setup.columns != 1) return
        if (page.chunks.isNotEmpty() || page.notes.isNotEmpty() || page.fragments.isEmpty()) return
        var top = Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        for (fragment in page.fragments) {
            if (fragment is TextFragment && (fragment.role == TextRole.HEADER || fragment.role == TextRole.FOOTER)) continue
            top = minOf(top, fragment.bounds.top)
            bottom = maxOf(bottom, fragment.bounds.bottom)
        }
        if (top > bottom) return
        val free = page.baseLimit - bottom
        val spare = (page.contentTop - top).coerceAtMost(0f)
        val shift = when (setup.verticalAlign) {
            VerticalAlign.CENTER -> (free + spare) / 2f
            else -> free
        }
        if (shift <= 0f) return
        for (index in page.fragments.indices) {
            val fragment = page.fragments[index]
            if (fragment is TextFragment && (fragment.role == TextRole.HEADER || fragment.role == TextRole.FOOTER)) continue
            page.fragments[index] = fragment.shifted(shift)
        }
    }

    private fun finish(page: PageBuilder): PageLayout {
        alignVertically(page)
        val setup = page.section.pageSetup
        val fragments = page.fragments
        val chunks = page.chunks
        var first = Int.MAX_VALUE
        var last = -1
        for (fragment in fragments) {
            val block = bodyBlockOf(fragment) ?: continue
            if (block < first) first = block
            if (block > last) last = block
        }
        for (chunk in chunks) {
            if (chunk.block < first) first = chunk.block
            if (chunk.block > last) last = chunk.block
        }
        // Cómo empieza la página: solo vale si lo primero que lleva es texto de un párrafo.
        var startLine = -1
        var startMeasured: MeasuredParagraph? = null
        if (first != Int.MAX_VALUE && chunks.none { it.block == first }) {
            var line = Int.MAX_VALUE
            var onlyText = true
            for (fragment in fragments) {
                if (bodyBlockOf(fragment) != first) continue
                if (fragment is TextFragment) {
                    if (fragment.firstLine < line) {
                        line = fragment.firstLine
                        startMeasured = fragment.measured
                    }
                } else {
                    onlyText = false
                }
            }
            if (onlyText && line != Int.MAX_VALUE) startLine = line
        }
        val startBlock = if (startLine >= 0) first else -1
        val besideImage = page.side != null
        if (chunks.isEmpty()) return PageLayout(setup, fragments, null, first, last, startBlock, startLine, startMeasured, besideImage)
        val parts = ArrayList(chunks)
        return PageLayout(setup, null, { assemble(fragments, parts) }, first, last, startBlock, startLine, startMeasured, besideImage)
    }

    /** Los fragmentos en su orden, con cada tramo de tabla en el sitio donde se colocó. */
    private fun assemble(fragments: List<Fragment>, chunks: List<Chunk>): List<Fragment> {
        val result = ArrayList<Fragment>(fragments.size + chunks.size * 64)
        var next = 0
        for (chunk in chunks) {
            val at = chunk.atIndex.coerceIn(next, fragments.size)
            result.addAll(fragments.subList(next, at))
            result.addAll(chunk.build())
            next = at
        }
        result.addAll(fragments.subList(next, fragments.size))
        return result
    }

    private fun measure(request: ParagraphRequest): MeasuredParagraph =
        used[request] ?: (
            measured[request] ?: measurer.measure(request).also { measureCount++ }
            ).also { used[request] = it }

    /** Una nota al pie ya medida, lista para dibujarse. */
    private class PageNote(val request: ParagraphRequest, val height: Float)

    /** La marca de una nota al pie dentro de un párrafo, con el offset donde está. */
    private class NoteMark(val offset: Int, val number: String, val text: String)

    private fun noteMarks(paragraph: Paragraph): List<NoteMark> {
        var result: ArrayList<NoteMark>? = null
        var offset = 0
        for (run in paragraph.runs) {
            val note = run.note
            if (run.field == FieldType.FOOTNOTE && note != null) {
                val list = result ?: ArrayList<NoteMark>().also { result = it }
                list.add(NoteMark(offset, run.text, note))
            }
            offset += run.length
        }
        return result ?: emptyList()
    }

    private fun noteStyle(document: Document): TextStyle =
        RequestBuilder.style(document, CharFormat(fontSizeHalfPoints = NoteHalfPoints), null, StyleSheet.NORMAL)

    private fun noteRequest(document: Document, mark: NoteMark, width: Float): ParagraphRequest {
        val style = noteStyle(document)
        return ParagraphRequest(
            runs = listOf(
                StyledRun(mark.number, style.copy(verticalPosition = VerticalPosition.SUPERSCRIPT)),
                StyledRun(" " + mark.text, style),
            ),
            emptyStyle = style,
            width = width,
        )
    }

    private fun separatorRequest(document: Document, width: Float): ParagraphRequest {
        val style = noteStyle(document)
        return ParagraphRequest(
            runs = listOf(StyledRun("_".repeat(SeparatorChars), style)),
            emptyStyle = style,
            width = width,
        )
    }

    /** Dibuja las notas de la página pegadas al fondo, bajo un separador corto. */
    private fun placeNotes(document: Document, page: PageBuilder) {
        if (page.notes.isEmpty()) return
        val separator = separatorRequest(document, page.pageWidth)
        var y = page.baseLimit - page.noteSpace
        for (request in listOf(separator) + page.notes.map { it.request }) {
            val result = measure(request)
            page.fragments.add(
                TextFragment(
                    position = DocPosition(0, 0),
                    text = request.text,
                    measured = result,
                    firstLine = 0,
                    lastLine = result.lines.lastIndex,
                    x = page.contentLeft,
                    paragraphTop = y,
                    bounds = LayoutRect(page.contentLeft, y, page.contentLeft + request.width, y + result.height),
                    role = TextRole.FOOTER,
                ),
            )
            y += result.height
        }
    }

    /** El hueco de una imagen con texto alrededor: de qué lado está, cuánto ocupa y hasta dónde baja. */
    private class SideZone(
        val atStart: Boolean,
        val width: Float,
        val bottom: Float,
        /** Dónde empieza la zona; con [contour] el hueco sigue la figura en vez de ser un rectángulo. */
        val top: Float = 0f,
        val contour: List<Float>? = null,
    )

    /** Página en construcción. [y] es donde empieza el siguiente elemento. */
    private class PageBuilder(val sectionIndex: Int, private val source: Section, val even: Boolean) {
        /** La sección tal como se ve en esta página: con márgenes simétricos, las pares los invierten. */
        val section: Section = if (even && source.pageSetup.mirrorMargins) {
            val margins = source.pageSetup.margins
            source.copy(pageSetup = source.pageSetup.copy(margins = margins.copy(start = margins.end, end = margins.start)))
        } else {
            source
        }
        private val setup = section.pageSetup

        /** Borde izquierdo y ancho de toda la hoja útil (encabezado y pie ocupan todo el ancho). */
        val pageLeft = LayoutUnits.fromTwips(setup.margins.start)
        val pageWidth = LayoutUnits.fromTwips(setup.contentWidth)

        /** Alto de la hoja entera: ninguna imagen suelta baja más allá de él. */
        val sheetHeight = LayoutUnits.fromTwips(setup.height)

        /** Ancho de la hoja entera: una imagen suelta puede llegar hasta sus bordes. */
        val sheetWidth = LayoutUnits.fromTwips(setup.width)
        val contentTop = LayoutUnits.fromTwips(setup.margins.top)
        val contentHeight = LayoutUnits.fromTwips(setup.contentHeight)
        val baseLimit = contentTop + contentHeight

        /** Notas al pie de esta página y el alto que se les reserva abajo (con el separador). */
        val notes = ArrayList<PageNote>()
        var noteSpace = 0f

        /** Hasta dónde llega el texto: lo que queda sobre las notas al pie. */
        val limit: Float get() = baseLimit - noteSpace
        val fragments = ArrayList<Fragment>()

        /** Tramos de tabla que se dibujan bajo demanda; cada uno va en el hueco [Chunk.atIndex] de [fragments]. */
        val chunks = ArrayList<Chunk>()
        var y = contentTop

        /** Hasta dónde llega lo que se ve en la columna (texto, tablas y bandas), sin contar renglones vacíos. */
        var inkBottom = contentTop

        /** La disposición en columnas del tramo de hoja que se escribe; cambia en los saltos continuos. */
        private var flow = setup

        /** Dónde empieza ese tramo y hasta dónde han llegado sus columnas. */
        private var regionTop = contentTop
        private var regionBottom = contentTop
        private var regionInk = contentTop

        /** Columna en la que se escribe y cuántas hay. */
        var column = 0
        val columns: Int get() = flow.columns

        /** Borde izquierdo y ancho de la columna actual. */
        val contentLeft: Float
            get() = pageLeft + LayoutUnits.fromTwips(flow.startOfColumn(column))
        val contentWidth: Float get() = LayoutUnits.fromTwips(flow.widthOfColumn(column))

        /** Empieza un tramo con otras columnas debajo de todo lo escrito. */
        fun changeFlow(next: PageSetup) {
            closeBands()
            if (columns > 1) {
                y = maxOf(y, regionBottom)
                inkBottom = maxOf(inkBottom, regionInk)
            }
            side?.let { y = maxOf(y, it.bottom) }
            side = null
            flow = next
            column = 0
            regionTop = y
            regionBottom = y
            regionInk = inkBottom
        }

        /** Si la columna actual ya tiene algo; [pageHasContent] mira toda la página. */
        var hasContent = false
            set(value) {
                field = value
                if (value) pageHasContent = true
            }
        var pageHasContent = false
            private set

        /** Imagen con el texto alrededor que aún ocupa un lado de la página. */
        var side: SideZone? = null

        /** Franjas apartadas que quedan por debajo de la línea de escritura: (arriba, abajo). */
        val bands = ArrayList<Pair<Float, Float>>()

        /** Lo que mida [height] baja de cada franja con la que se cruzaría; si cabe encima, se queda. */
        fun skipBands(height: Float) {
            while (bands.isNotEmpty() && y + height > bands.first().first + Tolerance) {
                y = maxOf(y, bands.removeAt(0).second)
            }
        }

        /** Todo lo que venga va debajo de las franjas pendientes. */
        fun closeBands() {
            for (band in bands) y = maxOf(y, band.second)
            bands.clear()
        }

        /** Imágenes delante del texto: se añaden al final para dibujarse encima. */
        val front = ArrayList<ImageFragment>()

        /** Si la página aún no tiene nada colocado y se escribe en su primera columna. */
        val isFresh: Boolean
            get() = fragments.isEmpty() && chunks.isEmpty() && front.isEmpty() && column == 0

        /** Pasa a la columna siguiente. Devuelve false si esta era la última de la página. */
        fun nextColumn(): Boolean {
            if (column >= columns - 1) return false
            closeBands()
            regionBottom = maxOf(regionBottom, y)
            regionInk = maxOf(regionInk, inkBottom)
            column++
            y = regionTop
            inkBottom = regionTop
            hasContent = false
            side = null
            return true
        }

        /** Si una sección continua se abrió en esta página, las páginas siguientes siguen con ella. */
        var continued: Pair<Int, Section>? = null

        fun next() = continued?.let { PageBuilder(it.first, it.second, !even) } ?: PageBuilder(sectionIndex, source, !even)

        /**
         * Si [section] puede seguir en esta misma hoja: es del mismo tamaño y tiene el mismo ancho de texto
         * (las columnas de una sección continua no se mezclan con las de la hoja: sigue con las de la hoja).
         * Los márgenes de arriba y abajo no cuentan: en Word valen para la página siguiente, no para la que
         * ya está empezada (las plantillas de Adobe alternan 900 y 1860 y siguen en la misma hoja).
         */
        fun accepts(section: Section): Boolean {
            val mine = setup
            val other = section.pageSetup
            return mine.size == other.size && mine.orientation == other.orientation &&
                mine.margins.start == other.margins.start && mine.margins.end == other.margins.end
        }
    }

    private fun startSection(pages: MutableList<PageBuilder>, index: Int, section: Section) {
        val current = pages.lastOrNull()
        // Un salto continuo sigue en la hoja donde está el texto, sin abrir otra.
        if (section.continuous && current != null && current.pageHasContent && current.accepts(section)) {
            current.continued = index to section
            current.changeFlow(section.pageSetup)
            return
        }
        // La segunda hoja, la cuarta… son las pares; una página en blanco que se adopta conserva su lugar.
        val place = if (current != null && !current.pageHasContent) pages.lastIndex else pages.size
        val page = PageBuilder(index, section, even = place % 2 == 1)
        // Una página que aún está en blanco adopta la sección nueva.
        if (current != null && !current.pageHasContent) pages[pages.lastIndex] = page else addPage(pages, page)
    }

    /** Añade una página, o corta el reparto si ya se llegó al límite pedido. */
    private fun addPage(pages: MutableList<PageBuilder>, page: PageBuilder): PageBuilder {
        if (pages.size >= pageLimit) throw LimitReached()
        pages.add(page)
        return page
    }

    /** Pasa a la columna siguiente o, si no hay más, a una página nueva. */
    private fun newPage(pages: MutableList<PageBuilder>): PageBuilder {
        val current = pages.last()
        if (current.nextColumn()) return current
        return addPage(pages, current.next())
    }

    /** Un salto de página siempre pasa a la página siguiente, aunque haya columnas libres. */
    private fun newRealPage(pages: MutableList<PageBuilder>): PageBuilder =
        addPage(pages, pages.last().next())

    /** Si una imagen ocupa un lado de la página, la mide con las primeras líneas apartadas de ella. */
    private fun measureBesideImage(page: PageBuilder, plan: ParagraphPlan): MeasuredParagraph {
        val zone = page.side
        if (zone != null && page.y >= zone.bottom - Tolerance) page.side = null
        val active = page.side ?: return measure(plan.request)
        if (plan.label != null) return measure(plan.request)
        val samples = active.contour
        val contour = samples?.let { WrapContour(active.atStart, it, ContourStep, page.y - active.top) }
        val beside = plan.request.copy(
            wrapLines = Int.MAX_VALUE / 2,
            wrapStart = if (active.atStart) active.width else 0f,
            wrapEnd = if (active.atStart) 0f else active.width,
            wrapContour = contour,
        )
        val narrow = measure(beside)
        val firstTop = narrow.lines.first().top
        val remaining = active.bottom - page.y
        val count = narrow.lines.count { it.top - firstTop < remaining - Tolerance }
        if (count >= narrow.lines.size) return narrow
        if (count == 0) return measure(plan.request)
        return measure(beside.copy(wrapLines = count))
    }

    private fun clearSide(page: PageBuilder) {
        val zone = page.side ?: return
        if (page.y < zone.bottom) page.y = zone.bottom
        page.side = null
    }

    private fun placeParagraph(
        pages: MutableList<PageBuilder>,
        document: Document,
        paragraph: Paragraph,
        position: DocPosition,
        label: String?,
    ) {
        var page = pages.last()
        val plan = RequestBuilder.plan(document, paragraph, page.contentWidth, label, hyphenate = page.section.pageSetup.hyphenation)
        if (plan.pageBreakBefore && page.hasContent) page = newPage(pages)
        val minSplit = if (plan.widowControl) MinSplitLines else 1
        // Con espaciado contextual no se deja espacio entre dos párrafos del mismo estilo.
        val spaceBefore = if (plan.contextual && sameStyle(document, position.blockIndex - 1, paragraph)) 0f else plan.spaceBefore
        val spaceAfter = if (plan.contextual && sameStyle(document, position.blockIndex + 1, paragraph)) 0f else plan.spaceAfter
        if (page.hasContent || paragraph.properties.columnBreakBefore == true) page.y += spaceBefore
        val result = measureBesideImage(page, plan)
        page.skipBands(result.height)
        val lines = result.lines
        // Notas al pie: cada marca va a la línea que la contiene y su nota a esa misma página.
        val marks = noteMarks(paragraph)
        val markLines = IntArray(marks.size) { i ->
            val at = marks[i].offset
            lines.indexOfFirst { at < it.end }.let { if (it < 0) lines.lastIndex else it }
        }
        val markRequests = marks.map { noteRequest(document, it, page.contentWidth) }
        val markHeights = markRequests.map { measure(it).height }
        val separatorHeight = if (marks.isEmpty()) 0f else measure(separatorRequest(document, page.pageWidth)).height
        var first = 0
        while (first < lines.size) {
            val top = lines[first].top
            fun bottomOf(line: Int): Float {
                val bottom = if (line == lines.lastIndex) maxOf(result.height, lines[line].bottom) else lines[line].bottom
                return page.y + bottom - top
            }
            /** Lo que las notas de las líneas [from]..[to] añaden a lo ya reservado en la página. */
            fun noteCost(from: Int, to: Int): Float {
                var cost = 0f
                var any = false
                for (i in marks.indices) {
                    if (markLines[i] in from..to) {
                        cost += markHeights[i]
                        any = true
                    }
                }
                return if (any && page.notes.isEmpty()) cost + separatorHeight else cost
            }
            if (bottomOf(first) + noteCost(first, first) > page.limit + Tolerance && page.hasContent) {
                page = newPage(pages)
                continue
            }
            var last = first
            while (last < lines.lastIndex && bottomOf(last + 1) + noteCost(first, last + 1) <= page.limit + Tolerance) last++
            if (first == 0 && last == lines.lastIndex && page.hasContent && (plan.keepWithNext ?: (paragraph.styleId in KeepWithNextStyles))) {
                // Un título no se queda solo al pie de la página: pasa con las líneas que le siguen.
                val lineHeight = lines[last].bottom - lines[last].top
                if (bottomOf(last) + spaceAfter + MinSplitLines * lineHeight > page.limit + Tolerance) {
                    page = newPage(pages)
                        continue
                }
            }
            if (first == 0 && last < lines.lastIndex && plan.keepLinesTogether && page.hasContent &&
                bottomOf(lines.lastIndex) - page.y <= page.contentHeight
            ) {
                // Un párrafo que pide no partirse y cabe en una página pasa entero a la siguiente.
                page = newPage(pages)
                continue
            }
            if (last < lines.lastIndex) {
                // Control de viudas y huérfanas, como en Word: ni una sola línea al final de
                // una página (huérfana) ni al principio de la siguiente (viuda).
                val remaining = lines.lastIndex - last
                val adjusted = if (remaining < minSplit) last - (minSplit - remaining) else last
                val needed = if (first == 0) minSplit else 1
                if (adjusted - first + 1 >= needed) {
                    last = adjusted
                } else if (page.hasContent) {
                    // No hay forma de partirlo bien aquí: pasa entero a la página siguiente.
                    page = newPage(pages)
                        continue
                }
            }
            val bottom = bottomOf(last)
            if (marks.isNotEmpty()) {
                val cost = noteCost(first, last)
                for (i in marks.indices) {
                    if (markLines[i] in first..last) page.notes.add(PageNote(markRequests[i], markHeights[i]))
                }
                page.noteSpace += cost
            }
            val x = page.contentLeft + plan.left
            if (resync != null && page.isFresh) checkJoin(pages, position.blockIndex, first, result)
            if (first == 0) plan.label?.let { page.fragments.add(labelFragment(it, result, position, page)) }
            page.fragments.add(
                TextFragment(
                    position = position,
                    text = paragraph.text,
                    measured = result,
                    firstLine = first,
                    lastLine = last,
                    x = x,
                    paragraphTop = page.y - top,
                    bounds = LayoutRect(x, page.y, x + plan.request.width, page.y + lines[last].bottom - top),
                    shading = plan.shading,
                    border = plan.border,
                ),
            )
            if (paragraph.text.isNotBlank() || plan.label != null) page.inkBottom = maxOf(page.inkBottom, bottom)
            page.hasContent = true
            page.y = bottom
            first = last + 1
            if (first < lines.size) page = newPage(pages)
        }
        page.y += spaceAfter
    }

    /** Si el bloque [index] de [blocks] es un párrafo del mismo estilo que [paragraph]. */
    private fun sameStyleIn(blocks: List<Block>, index: Int, paragraph: Paragraph): Boolean =
        (blocks.getOrNull(index) as? Paragraph)?.styleId == paragraph.styleId

    /** Si el bloque [index] del documento es un párrafo del mismo estilo que [paragraph]. */
    private fun sameStyle(document: Document, index: Int, paragraph: Paragraph): Boolean =
        index in 0 until document.blockCount && (document.block(index) as? Paragraph)?.styleId == paragraph.styleId

    /** Si esta página nueva empieza como la del mismo número de la maquetación anterior, se une a ella. */
    private fun checkJoin(pages: List<PageBuilder>, block: Int, line: Int, result: MeasuredParagraph) {
        val resume = resync ?: return
        if (!resume.canJoin || block <= resume.dirtyEnd) return
        val index = resume.page + pages.size - 1
        val old = resume.old.pages.getOrNull(index) ?: return
        // El mismo objeto medido garantiza que el párrafo se partió igual (junto a una imagen o no).
        if (old.startBlock == block && old.startLine == line && old.startMeasured === result) throw Converged(index)
    }

    /** Cuánto se corre una imagen de [width] hacia la derecha dentro de [available] según su alineación. */
    private fun alignedOffset(image: Image, available: Float, width: Float): Float = when (image.align) {
        Alignment.CENTER -> maxOf(0f, (available - width) / 2)
        Alignment.END -> maxOf(0f, available - width)
        else -> 0f
    }

    /** Viñeta o número, alineado con la línea base de la primera línea. */
    private fun labelFragment(
        label: LabelPlan,
        text: MeasuredParagraph,
        position: DocPosition,
        page: PageBuilder,
    ): TextFragment = labelFragment(label, text, position, page.contentLeft, page.y)

    private fun labelFragment(
        label: LabelPlan,
        text: MeasuredParagraph,
        position: DocPosition,
        containerLeft: Float,
        paragraphTop: Float,
    ): TextFragment {
        val result = measure(label.request)
        val textLine = text.lines.first()
        val labelLine = result.lines.first()
        val top = paragraphTop + (textLine.baseline - textLine.top) - labelLine.baseline
        val x = containerLeft + label.left
        return TextFragment(
            position = position,
            text = label.request.text,
            measured = result,
            firstLine = 0,
            lastLine = 0,
            x = x,
            paragraphTop = top,
            bounds = LayoutRect(x, top + labelLine.top, x + label.request.width, top + labelLine.bottom),
            role = TextRole.LIST_LABEL,
        )
    }

    private fun placeBreak(pages: MutableList<PageBuilder>, position: DocPosition) {
        val page = pages.last()
        val top = minOf(page.y, page.limit - BreakHeight)
        page.fragments.add(
            BreakFragment(
                position,
                LayoutRect(page.contentLeft, top, page.contentLeft + page.contentWidth, top + BreakHeight),
            ),
        )
        page.hasContent = true
        newRealPage(pages)
    }

    private fun fit(image: Image, maxWidth: Float, maxHeight: Float): Pair<Float, Float> {
        // Girada un cuarto de vuelta, la imagen ocupa el hueco con el ancho y el alto cambiados.
        val turned = image.rotationDegrees == 90 || image.rotationDegrees == 270
        val width = LayoutUnits.fromTwips(if (turned) image.height else image.width)
        val height = LayoutUnits.fromTwips(if (turned) image.width else image.height)
        val scale = minOf(1f, maxWidth / width, maxHeight / height)
        return width * scale to height * scale
    }

    /**
     * Coloca la tanda de objetos sueltos que apartan el texto y empieza en [first]. Todos miden desde
     * el mismo punto (el de su párrafo), así que conservan su sitio entre sí. La tanda nunca sube sobre
     * lo ya escrito (sí sobre renglones vacíos) y el texto que sigue empieza debajo de ella.
     */
    private fun placeReserved(
        pages: MutableList<PageBuilder>,
        document: Document,
        blocks: List<Block>,
        first: Int,
        blockIndex: Int,
        labels: Map<DocPosition, String>,
    ) {
        val run = ArrayList<Image>()
        var next = first
        while (next < blocks.size) {
            val image = blocks[next] as? Image ?: break
            if (image.reserve == TextReserve.NONE) break
            run.add(image)
            next++
        }
        var page = pages.last()
        clearSide(page)
        val sizes = run.map { fit(it, page.sheetWidth, page.sheetHeight) }
        val tops = run.map { LayoutUnits.fromTwips(it.offsetY) }
        val minTop = tops.min()
        val height = run.indices.maxOf { tops[it] + sizes[it].second } - minTop
        fun bandTop() = maxOf(page.y + minTop, page.inkBottom)
        if (bandTop() + height > page.limit + Tolerance && page.inkBottom > page.contentTop + Tolerance) {
            page = newPage(pages)
        }
        val top = bandTop()
        run.forEachIndexed { index, image ->
            val (width, tall) = sizes[index]
            val left = page.contentLeft + alignedOffset(image, page.contentWidth, width) + LayoutUnits.fromTwips(image.offsetX)
            val x = left.coerceIn(0f, maxOf(0f, page.sheetWidth - width))
            val y = (top + tops[index] - minTop).coerceIn(0f, maxOf(0f, page.sheetHeight - tall))
            val fragment = ImageFragment(DocPosition(blockIndex + index, 0), image, LayoutRect(x, y, x + width, y + tall))
            if (image.wrap == TextWrap.IN_FRONT) page.front.add(fragment) else page.fragments.add(fragment)
        }
        page.hasContent = true
        val bottom = top + height
        page.inkBottom = maxOf(page.inkBottom, bottom)
        // En línea con el texto, el renglón vacío que sostenía el dibujo forma parte de su altura.
        val holder = (blocks.getOrNull(next) as? Paragraph)?.takeIf { it.text.isBlank() }
        val shared = if (holder != null && run.all { it.reserve == TextReserve.LINE }) {
            val position = DocPosition(blockIndex + run.size, 0)
            val plan = RequestBuilder.plan(document, holder, page.contentWidth, labels[position])
            measure(plan.request).height + plan.spaceBefore + plan.spaceAfter
        } else {
            0f
        }
        // Con hueco encima (el dibujo va más abajo que su párrafo), los renglones que caben se quedan ahí.
        if (shared == 0f && top > page.y + Tolerance) {
            page.bands.add(top to bottom)
            page.bands.sortBy { it.first }
        } else {
            page.y = maxOf(page.y, bottom - shared)
        }
    }

    private fun placeImage(pages: MutableList<PageBuilder>, image: Image, position: DocPosition) {
        var page = pages.last()
        val free = image.wrap == TextWrap.BEHIND || image.wrap == TextWrap.IN_FRONT
        // Una imagen suelta no ocupa sitio: puede llegar a los márgenes y nunca abre otra página.
        var size = if (free) fit(image, page.sheetWidth, page.sheetHeight) else fit(image, page.contentWidth, page.contentHeight)
        if (!free) page.skipBands(size.second)
        if (!free && page.y + size.second > page.limit + Tolerance && page.hasContent) {
            page = newPage(pages)
            size = fit(image, page.contentWidth, page.contentHeight)
        }
        val (width, height) = size
        val left = page.contentLeft + alignedOffset(image, page.contentWidth, width)
        // Una imagen suelta se corre lo que pidió, sin salirse de la columna ni de la hoja.
        val dx = if (free) LayoutUnits.fromTwips(image.offsetX) else 0f
        val dy = if (free) LayoutUnits.fromTwips(image.offsetY) else 0f
        val shiftedLeft = (left + dx).coerceIn(0f, maxOf(0f, (if (free) page.sheetWidth else page.pageLeft + page.pageWidth) - width))
        // Con «desde la hoja» el desplazamiento cuenta desde el borde de arriba, no desde el párrafo.
        val top = if (free && image.fromPageTop) dy else page.y + dy
        val shiftedTop = top.coerceIn(0f, maxOf(0f, page.sheetHeight - height))
        val rect = LayoutRect(shiftedLeft, shiftedTop, shiftedLeft + width, shiftedTop + height)
        val fragment = ImageFragment(position, image, rect)
        when {
            image.wrap == TextWrap.BEHIND -> {
                // Detrás del texto: no ocupa sitio y se dibuja antes que lo que venga después.
                page.fragments.add(fragment)
                page.hasContent = true
            }
            image.wrap == TextWrap.IN_FRONT -> {
                // Delante del texto: no ocupa sitio y se dibuja al final, sobre todo lo demás.
                page.front.add(fragment)
                page.hasContent = true
            }
            floats(image, page, width) -> {
                clearSide(page)
                page.fragments.add(fragment)
                page.hasContent = true
                page.inkBottom = maxOf(page.inkBottom, page.y + height)
                page.side = SideZone(
                    atStart = image.align == Alignment.START,
                    width = width + WrapGap,
                    bottom = page.y + height + WrapGap,
                    top = page.y,
                    contour = if (image.wrap == TextWrap.TIGHT) contourOf(image.shape, width, height) else null,
                )
            }
            else -> {
                clearSide(page)
                page.fragments.add(fragment)
                page.hasContent = true
                page.y += height
                page.inkBottom = page.y
            }
        }
    }

    /**
     * Ancho que una figura ocupa, medido desde el borde de su lado, cada [ContourStep] de alto.
     * Solo el óvalo y el triángulo (con la punta arriba) tienen contorno propio; el resto es un
     * rectángulo y devuelve null para que el hueco sea el de siempre.
     */
    private fun contourOf(shape: ShapeSpec?, width: Float, height: Float): List<Float>? {
        val kind = shape?.kind ?: return null
        if (kind != "OVAL" && kind != "TRIANGLE") return null
        val rows = (height / ContourStep).toInt().coerceAtLeast(1)
        return List(rows) { row ->
            // Posición vertical al centro de la muestra, de 0 (arriba) a 1 (abajo).
            val t = ((row + 0.5f) * ContourStep / height).coerceIn(0f, 1f)
            val reach = if (kind == "OVAL") {
                val u = 2f * t - 1f
                0.5f * (1f + kotlin.math.sqrt(maxOf(0f, 1f - u * u)))
            } else {
                0.5f + 0.5f * t
            }
            width * reach + WrapGap
        }
    }

    /**
     * Pone las imágenes detrás del texto al principio de la lista, ordenadas por capa (estable):
     * lo que se dibuja primero queda debajo, también del texto que va antes en el documento.
     */
    private fun orderBehind(fragments: MutableList<Fragment>) {
        fun isBehind(fragment: Fragment) = (fragment as? ImageFragment)?.image?.wrap == TextWrap.BEHIND
        val behind = fragments.filter(::isBehind).map { it as ImageFragment }.sortedBy { it.image.layer }
        if (behind.isEmpty()) return
        fragments.removeAll(::isBehind)
        fragments.addAll(0, behind)
    }

    /** Una tabla con texto alrededor flota a un lado si es estrecha y está alineada a un borde. */
    private fun floatsAside(table: Table, page: PageBuilder): Boolean =
        table.wrapAround && table.alignment != TableAlignment.CENTER &&
            LayoutUnits.fromTwips(table.columnWidths.sum()) <= page.contentWidth * MaxFloatShare

    /** Una imagen con texto alrededor flota a un lado si no ocupa casi toda la columna. */
    private fun floats(image: Image, page: PageBuilder, width: Float): Boolean =
        (image.wrap == TextWrap.SQUARE || image.wrap == TextWrap.TIGHT) &&
            (image.align == Alignment.START || image.align == Alignment.END) &&
            width <= page.contentWidth * MaxFloatShare

    /**
     * Un trozo de contenido de celda: un párrafo (con sus líneas) o una imagen (una sola «línea»).
     * [lines] son (arriba, abajo) de cada línea respecto a la parte superior de la fila y
     * [draw] escribe las líneas [first]..[last] con la primera en [y].
     */
    private class Piece(
        val lines: List<Pair<Float, Float>>,
        /** Una imagen detrás del texto se dibuja antes que el resto de la celda. */
        val behind: Boolean = false,
        val draw: (y: Float, first: Int, last: Int, into: MutableList<Fragment>) -> Unit,
    )

    /**
     * Contenido de una celda, con posiciones relativas a la parte superior de la fila. Solo se
     * ve la ventana [from]..[to]: las líneas cuyo borde inferior cae dentro. Así una fila se
     * parte entre páginas por líneas de texto, y la ventana completa es la fila entera.
     */
    private class CellContent(
        val pieces: List<Piece>,
        /** Alto de todo el contenido, con el espacio tras el último párrafo. */
        val total: Float,
        val from: Float = 0f,
        val to: Float = Float.MAX_VALUE,
    ) {
        private fun visible(bottom: Float) = bottom > from + Tolerance && bottom <= to + Tolerance

        /** Lo que mide el contenido visible, contado desde el inicio de la ventana. */
        val height: Float = if (to == Float.MAX_VALUE) {
            maxOf(0f, total - from)
        } else {
            val bottom = pieces.maxOfOrNull { piece ->
                piece.lines.filter { visible(it.second) }.maxOfOrNull { it.second } ?: 0f
            } ?: 0f
            maxOf(0f, bottom - from)
        }

        /** El borde inferior más bajo de la fila entera, sin ventana. */
        val fullBottom: Float get() = pieces.maxOfOrNull { piece -> piece.lines.maxOfOrNull { it.second } ?: 0f } ?: 0f

        fun window(from: Float, to: Float) = CellContent(pieces, total, from, to)

        fun place(top: Float, into: MutableList<Fragment>) {
            for (piece in pieces.sortedByDescending { it.behind }) {
                val indices = piece.lines.indices.filter { visible(piece.lines[it].second) }
                if (indices.isEmpty()) continue
                val first = indices.first()
                piece.draw(top + maxOf(0f, piece.lines[first].first - from), first, indices.last(), into)
            }
        }
    }

    private fun layoutCell(
        document: Document,
        table: Table,
        blockIndex: Int,
        row: Int,
        cell: Int,
        left: Float,
        width: Float,
        labels: Map<DocPosition, String>,
        measureWith: (ParagraphRequest) -> MeasuredParagraph,
    ): CellContent {
        val source = table.cell(row, cell)
        if (source.verticalMerge == VerticalMerge.CONTINUE) return CellContent(emptyList(), 0f)
        // El margen interno nunca se come más de la mitad de una celda estrecha.
        val padding = minOf(LayoutUnits.fromTwips(table.cellMargin), width / 4)
        val inner = maxOf(1f, width - 2 * padding)
        val innerLeft = left + padding
        val pieces = ArrayList<Piece>()
        var height = 0f
        source.blocks.forEachIndexed { index, block ->
            val position = DocPosition(blockIndex, 0, CellAddress(row, cell, index))
            when (block) {
                is Paragraph -> {
                    val plan = RequestBuilder.plan(document, block, inner, labels[position], inCell = true)
                    val result = measureWith(plan.request)
                    val tight = plan.contextual
                    if (!(tight && sameStyleIn(source.blocks, index - 1, block))) height += plan.spaceBefore
                    val offset = height
                    val x = innerLeft + plan.left
                    pieces.add(
                        Piece(result.lines.map { offset + it.top to offset + it.bottom }) { y, first, last, into ->
                            val paragraphTop = y - result.lines[first].top
                            if (first == 0) {
                                plan.label?.let { into.add(labelFragment(it, result, position, innerLeft, paragraphTop)) }
                            }
                            into.add(
                                TextFragment(
                                    position = position,
                                    text = block.text,
                                    measured = result,
                                    firstLine = first,
                                    lastLine = last,
                                    x = x,
                                    paragraphTop = paragraphTop,
                                    bounds = LayoutRect(x, y, x + plan.request.width, y + result.lines[last].bottom - result.lines[first].top),
                                    shading = plan.shading,
                                    border = plan.border,
                                ),
                            )
                        },
                    )
                    height += result.height + if (tight && sameStyleIn(source.blocks, index + 1, block)) 0f else plan.spaceAfter
                }
                is Image -> if (block.wrap == TextWrap.BEHIND || block.wrap == TextWrap.IN_FRONT) {
                    // Una imagen suelta no ocupa sitio en la celda: conserva su tamaño y se corre lo
                    // que se la movió desde donde caería dentro de ella.
                    val (w, h) = fit(block, Float.MAX_VALUE, Float.MAX_VALUE)
                    val offset = height
                    pieces.add(
                        // Con algo de alto: una «línea» sin él no cuenta como visible en la ventana de la fila.
                        Piece(listOf(offset to offset + 2 * Tolerance), behind = block.wrap == TextWrap.BEHIND) { y, _, _, into ->
                            val x = innerLeft + alignedOffset(block, inner, w) + LayoutUnits.fromTwips(block.offsetX)
                            val top = y + LayoutUnits.fromTwips(block.offsetY)
                            into.add(ImageFragment(position, block, LayoutRect(x, top, x + w, top + h)))
                        },
                    )
                } else {
                    val (w, h) = fit(block, inner, Float.MAX_VALUE)
                    val offset = height
                    pieces.add(
                        Piece(listOf(offset to offset + h)) { y, _, _, into ->
                            val x = innerLeft + alignedOffset(block, inner, w)
                            into.add(ImageFragment(position, block, LayoutRect(x, y, x + w, y + h)))
                        },
                    )
                    height += h
                }
                // Las celdas no admiten tablas ni saltos de página.
                is Table, is PageBreak -> Unit
            }
        }
        return CellContent(pieces, height)
    }

    /** Altura de una fila ya calculada, válida mientras no cambien la fila, las columnas ni los estilos. */
    private class RowHeight(val edges: List<Float>, val styles: Any, val height: Float)

    /** Un tramo de filas de una tabla que cae en una misma página y se dibuja bajo demanda. */
    private class Chunk(val atIndex: Int, val block: Int, val build: () -> List<Fragment>)

    /** Lo que ocupa una fila: dónde cae cada celda, su contenido y la altura de la fila. */
    private class RowPlan(val columns: List<Pair<Float, Float>>, val contents: List<CellContent>, val height: Float) {
        /** La parte de la fila entre [from] y [to] (alturas de la fila entera); sin tope, hasta el final. */
        fun window(from: Float, to: Float): RowPlan {
            val part = contents.map { it.window(from, to) }
            val size = if (to == Float.MAX_VALUE) maxOf(part.maxOf { it.height }, MinRowHeight) else to - from
            return RowPlan(columns, part, size)
        }
    }

    /**
     * Dónde partir la fila [plan] a partir de [from] si solo caben [avail] unidades: el borde
     * inferior más bajo de una línea que entra, o null si ninguna entra o no queda nada para después.
     */
    private fun cutFor(plan: RowPlan, from: Float, avail: Float): Float? {
        val limit = from + avail + Tolerance
        var cut = 0f
        var rest = false
        for (content in plan.contents) for (piece in content.pieces) for (line in piece.lines) {
            if (line.second <= from + Tolerance) continue
            if (line.second <= limit) cut = maxOf(cut, line.second) else rest = true
        }
        return cut.takeIf { rest && it > from + Tolerance }
    }

    /** Cómo planificar una fila ([row], borde izquierdo, quién mide) y cómo escribir sus fragmentos. */
    private class TableTools(
        val plan: (row: Int, left: Float, measureWith: (ParagraphRequest) -> MeasuredParagraph) -> RowPlan,
        val emit: (row: Int, plan: RowPlan, left: Float, top: Float, into: MutableList<Fragment>) -> Unit,
    )

    /** Una fila que no cabe se parte entre páginas por líneas de texto (salvo con celdas combinadas en vertical). */
    private fun placeTable(
        pages: MutableList<PageBuilder>,
        document: Document,
        table: Table,
        blockIndex: Int,
        labels: Map<DocPosition, String>,
        labelled: Set<Int>,
    ) {
        var page = pages.last()
        val edges = tableEdges(table, tableOffset(table, page.contentWidth), page.contentWidth)

        // Celdas combinadas en vertical: el contenido de la celda de arriba reparte su alto entre todas
        // las filas que cubre, y la última fila crece solo si todavía no le cabe.
        val spanHeights = HashMap<Int, Float>()
        val spanContents = HashMap<Pair<Int, Int>, Float>()

        fun continuesBelow(r: Int, c: Int): Boolean {
            val row = table.rows[r]
            return table.rows.getOrNull(r + 1)?.cellMatching(row.gridStart(c), row.cells[c].gridSpan)
                ?.verticalMerge == VerticalMerge.CONTINUE
        }

        /** La fila y la celda que abren la combinación a la que pertenece la celda [c] de la fila [r]. */
        fun opening(r: Int, c: Int): Pair<Int, Int>? {
            val column = table.rows[r].gridStart(c)
            val span = table.rows[r].cells[c].gridSpan
            var row = r
            var index = c
            while (table.rows[row].cells[index].verticalMerge == VerticalMerge.CONTINUE) {
                row--
                if (row < 0) return null
                val above = table.rows[row]
                index = above.cellIndexAt(column)
                if (index < 0 || above.gridStart(index) != column || above.cells[index].gridSpan != span) return null
            }
            return row to index
        }

        lateinit var planRow: (Int, Float, (ParagraphRequest) -> MeasuredParagraph) -> RowPlan

        fun heightOfRow(r: Int, measureWith: (ParagraphRequest) -> MeasuredParagraph): Float =
            spanHeights[r] ?: planRow(r, 0f, measureWith).height.also { spanHeights[r] = it }

        fun plan(r: Int, left: Float, measureWith: (ParagraphRequest) -> MeasuredParagraph): RowPlan {
            val row = table.rows[r]
            val columns = row.cells.indices.map { c ->
                val start = row.gridStart(c)
                edges[start] to edges[start + row.cells[c].gridSpan]
            }
            val contents = row.cells.indices.map { c ->
                val (from, to) = columns[c]
                layoutCell(document, table, blockIndex, r, c, left + from, to - from, labels, measureWith)
            }
            // Lo que abre una combinación hacia abajo no estira su propia fila: lo reparte la combinación.
            var height = maxOf(
                contents.indices.maxOf { c ->
                    if (row.cells[c].verticalMerge == VerticalMerge.RESTART && continuesBelow(r, c)) 0f else contents[c].height
                },
                MinRowHeight,
                LayoutUnits.fromTwips(row.minHeight),
            )
            row.cells.forEachIndexed { c, cell ->
                if (cell.verticalMerge != VerticalMerge.CONTINUE || continuesBelow(r, c)) return@forEachIndexed
                val (start, index) = opening(r, c) ?: return@forEachIndexed
                val total = spanContents.getOrPut(start to index) {
                    val from = edges[table.rows[start].gridStart(index)]
                    val to = edges[table.rows[start].gridStart(index) + table.rows[start].cells[index].gridSpan]
                    layoutCell(document, table, blockIndex, start, index, 0f, to - from, labels, measureWith).height
                }
                var covered = 0f
                for (k in start until r) covered += heightOfRow(k, measureWith)
                height = maxOf(height, total - covered)
            }
            return RowPlan(columns, contents, height)
        }
        planRow = ::plan
        val spans = spanGroups(table)

        /** Escribe en [into] los fragmentos de la fila [r], cuya parte de arriba queda en [top]. */
        fun emit(r: Int, plan: RowPlan, left: Float, top: Float, into: MutableList<Fragment>) {
            val row = table.rows[r]
            row.cells.forEachIndexed { c, cell ->
                val (from, to) = plan.columns[c]
                val below = table.rows.getOrNull(r + 1)?.cellMatching(row.gridStart(c), cell.gridSpan)
                into.add(
                    CellFragment(
                        position = DocPosition(blockIndex, 0, CellAddress(r, c, 0)),
                        bounds = LayoutRect(left + from, top, left + to, top + plan.height),
                        shading = cell.shading,
                        top = cell.borders.top.takeIf { cell.verticalMerge != VerticalMerge.CONTINUE },
                        bottom = cell.borders.bottom.takeIf { below?.verticalMerge != VerticalMerge.CONTINUE },
                        start = cell.borders.start,
                        end = cell.borders.end,
                        corners = CellCorners.of(
                            LayoutUnits.fromTwips(table.cornerRadius), r, table.rows.size, c, row.cells.size,
                        ),
                    ),
                )
                val free = maxOf(0f, plan.height - plan.contents[c].height)
                val shift = when (cell.verticalAlign) {
                    VerticalAlign.TOP -> 0f
                    VerticalAlign.CENTER -> free / 2
                    VerticalAlign.BOTTOM -> free
                }
                plan.contents[c].place(top + shift, into)
            }
        }

        fun emit(r: Int, plan: RowPlan, target: PageBuilder) {
            emit(r, plan, target.contentLeft, target.y, target.fragments)
            target.hasContent = true
            target.y += plan.height
        }

        if (floatsAside(table, page)) {
            // Tabla con texto alrededor: se coloca entera a un lado y el texto sigue a su lado.
            val plans = table.rows.indices.map { plan(it, page.contentLeft, ::measure) }
            val height = plans.sumOf { it.height.toDouble() }.toFloat()
            if (page.y + height > page.limit + Tolerance && page.hasContent) page = newPage(pages)
            val top = page.y
            plans.forEachIndexed { r, p -> emit(r, p, page) }
            page.y = top
            val width = LayoutUnits.fromTwips(table.columnWidths.sum())
            page.side = SideZone(table.alignment == TableAlignment.START, width + WrapGap, top + height + WrapGap)
            return
        }
        // Las filas de encabezado iniciales se repiten al empezar cada página nueva.
        val headerRows = table.rows.takeWhile { it.isHeader }.size.takeIf { it < table.rows.size } ?: 0

        // Con una sola columna y sin listas numeradas, las páginas se reparten con alturas recordadas.
        if (lazyTables && page.columns == 1 && blockIndex !in labelled) {
            placeTableLazily(pages, table, blockIndex, edges, headerRows, document.styles, TableTools(::plan, ::emit))
            return
        }
        val splittable = canSplitRows(table)
        table.rows.indices.forEach { r ->
            val full = plan(r, page.contentLeft, ::measure)
            var from = 0f
            var moved = false
            fun nextPage() {
                page = newPage(pages)
                if (headerRows in 1..r) {
                    val repeated = (0 until headerRows).map { plan(it, page.contentLeft, ::measure) }
                    // Si el encabezado casi llena la página, repetirlo dejaría sin sitio a los datos.
                    if (repeated.sumOf { it.height.toDouble() } < (page.limit - page.y) / 2) {
                        repeated.forEachIndexed { h, p -> emit(h, p, page) }
                    }
                }
            }
            // Una combinación en vertical que cabe en una hoja no se parte: pasa entera a la siguiente.
            spans[r]?.let { end ->
                val unit = (r..end).sumOf { heightOfRow(it, ::measure).toDouble() }.toFloat()
                if (unit <= page.contentHeight && page.y + unit > page.limit + Tolerance && page.hasContent) {
                    nextPage()
                    moved = true
                }
            }
            while (true) {
                val part = if (from == 0f) full else full.window(from, Float.MAX_VALUE)
                if (page.y + part.height <= page.limit + Tolerance) {
                    emit(r, part, page)
                    break
                }
                val cut = if (splittable && !table.rows[r].isHeader) cutFor(full, from, page.limit - page.y) else null
                if (cut != null) {
                    emit(r, full.window(from, cut), page)
                    nextPage()
                    from = cut
                    moved = true
                    continue
                }
                if (page.hasContent && !moved) {
                    nextPage()
                    moved = true
                    continue
                }
                // No cabe ni en una hoja nueva y no se puede partir: sobresale por abajo.
                emit(r, part, page)
                break
            }
        }
    }

    /**
     * Los grupos de filas unidos por celdas combinadas en vertical: la primera fila de cada grupo y la
     * última. Las combinaciones que se cruzan forman un solo grupo.
     */
    private fun spanGroups(table: Table): Map<Int, Int> {
        val groups = HashMap<Int, Int>()
        var r = 0
        while (r < table.rows.size) {
            var end = r
            var i = r
            while (i <= end) {
                val row = table.rows[i]
                row.cells.forEachIndexed { c, cell ->
                    if (cell.verticalMerge == VerticalMerge.NONE) return@forEachIndexed
                    var k = i
                    while (table.rows.getOrNull(k + 1)?.cellMatching(row.gridStart(c), cell.gridSpan)
                            ?.verticalMerge == VerticalMerge.CONTINUE
                    ) k++
                    end = maxOf(end, k)
                }
                i++
            }
            if (end > r) groups[r] = end
            r = end + 1
        }
        return groups
    }

    /** Las filas solo se parten si ninguna celda se combina en vertical con otra fila. */
    private fun canSplitRows(table: Table): Boolean =
        table.rows.none { row -> row.cells.any { it.verticalMerge != VerticalMerge.NONE } }

    /**
     * Reparte las filas de una tabla usando solo sus alturas (que se recuerdan de una pasada a otra)
     * y deja para después los fragmentos de cada página: se crean cuando algo los pide, es decir,
     * solo para las páginas que se ven. Da las mismas páginas que el reparto completo.
     */
    private fun placeTableLazily(
        pages: MutableList<PageBuilder>,
        table: Table,
        blockIndex: Int,
        edges: List<Float>,
        headerRows: Int,
        styles: Any,
        tools: TableTools,
    ) {
        var page = pages.last()
        val snapshot = used
        val remembered = later

        /**
         * Quién mide al dibujar una página: lo medido en esta pasada o, si no estaba (la fila se saltó
         * por tener su altura recordada), el medidor; lo que mide lo recuerda mientras haya memoria.
         */
        val laterMeasure: (ParagraphRequest) -> MeasuredParagraph = { request ->
            snapshot[request] ?: remembered[request]?.get() ?: measurer.measure(request).also {
                remembered[request] = java.lang.ref.SoftReference(it)
            }
        }

        fun heightOf(r: Int): Float {
            val row = table.rows[r]
            // Con celdas combinadas en vertical una fila depende de las de arriba: no se recuerda su altura.
            val known = if (canSplitRows(table)) rowHeights[row] else null
            val entry = if (known != null && known.styles === styles && known.edges == edges) {
                known
            } else {
                RowHeight(edges, styles, tools.plan(r, page.contentLeft, ::measure).height)
            }
            usedRowHeights[row] = entry
            return entry.height
        }

        /** Un trozo de fila (la fila entera si [to] no tiene tope) y la página donde cae. */
        class Seg(val row: Int, val from: Float, val to: Float)
        class Run(val page: PageBuilder, val top: Float, val atIndex: Int, val headers: Int) {
            val segs = ArrayList<Seg>()
        }
        val runs = ArrayList<Run>()
        var run: Run? = null
        var pendingHeaders = 0
        val splittable = canSplitRows(table)

        fun nextPage(r: Int) {
            page = newPage(pages)
            run = null
            pendingHeaders = 0
            if (headerRows in 1..r) {
                val repeated = (0 until headerRows).sumOf { heightOf(it).toDouble() }
                // Si el encabezado casi llena la página, repetirlo dejaría sin sitio a los datos.
                if (repeated < (page.limit - page.y) / 2) pendingHeaders = headerRows
            }
        }

        fun put(r: Int, from: Float, to: Float, height: Float) {
            var current = run
            if (current == null || current.page !== page) {
                current = Run(page, page.y, page.fragments.size, pendingHeaders)
                runs.add(current)
                run = current
                for (h in 0 until pendingHeaders) page.y += heightOf(h)
                if (pendingHeaders > 0) page.hasContent = true
                pendingHeaders = 0
            }
            page.y += height
            page.hasContent = true
            current.segs.add(Seg(r, from, to))
        }

        val spans = spanGroups(table)
        for (r in table.rows.indices) {
            spans[r]?.let { end ->
                val unit = (r..end).sumOf { heightOf(it).toDouble() }.toFloat()
                if (unit <= page.contentHeight && page.y + unit > page.limit + Tolerance && page.hasContent) nextPage(r)
            }
            val height = heightOf(r)
            if (page.y + height <= page.limit + Tolerance) {
                put(r, 0f, Float.MAX_VALUE, height)
                continue
            }
            // La fila no cabe: se parte por líneas (hay que medirla) o pasa entera a la página siguiente.
            val full = if (splittable && !table.rows[r].isHeader) tools.plan(r, page.contentLeft, ::measure) else null
            var from = 0f
            var moved = false
            while (true) {
                val rest = if (from == 0f) height else full!!.window(from, Float.MAX_VALUE).height
                if (page.y + rest <= page.limit + Tolerance) {
                    put(r, from, Float.MAX_VALUE, rest)
                    break
                }
                val cut = if (full != null) cutFor(full, from, page.limit - page.y) else null
                if (cut != null) {
                    put(r, from, cut, cut - from)
                    nextPage(r)
                    from = cut
                    moved = true
                    continue
                }
                if (page.hasContent && !moved) {
                    nextPage(r)
                    moved = true
                    continue
                }
                // No cabe ni en una hoja nueva y no se puede partir: sobresale por abajo.
                put(r, from, Float.MAX_VALUE, rest)
                break
            }
        }
        for (done in runs) {
            val left = done.page.contentLeft
            done.page.chunks.add(
                Chunk(done.atIndex, blockIndex) {
                    val out = ArrayList<Fragment>()
                    var y = done.top
                    for (h in 0 until done.headers) {
                        val laid = tools.plan(h, left, laterMeasure)
                        tools.emit(h, laid, left, y, out)
                        y += laid.height
                    }
                    for (seg in done.segs) {
                        val whole = tools.plan(seg.row, left, laterMeasure)
                        val laid = if (seg.from == 0f && seg.to == Float.MAX_VALUE) whole else whole.window(seg.from, seg.to)
                        tools.emit(seg.row, laid, left, y, out)
                        y += laid.height
                    }
                    out
                },
            )
        }
    }

    private fun todayText(): String {
        val date = today()
        val months = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
        )
        return "${date.dayOfMonth} de ${months[date.monthValue - 1]} de ${date.year}"
    }

    private fun usesTotalPages(document: Document): Boolean = document.sections.any { section ->
        listOfNotNull(section.header, section.footer, section.firstHeader, section.firstFooter, section.evenHeader, section.evenFooter)
            .any { side -> side.paragraphs.any { p -> p.runs.any { it.field == FieldType.TOTAL_PAGES } } }
    }

    private fun placeHeaderAndFooter(document: Document, page: PageBuilder, index: Int, firstOfSection: Boolean, fields: PageFields) {
        val setup = page.section.pageSetup
        val number = index + 1
        page.section.headerFor(number, firstOfSection)?.let { header ->
            placeDecorations(page, header)
            placeMargin(document, page, header, number, HeaderDistance, TextRole.HEADER, fields)
        }
        page.section.footerFor(number, firstOfSection)?.let { footer ->
            placeDecorations(page, footer)
            val height = footer.paragraphs.sumOf {
                measure(RequestBuilder.plan(document, it, page.pageWidth, pageNumber = number, fields = fields).request)
                    .height.toDouble()
            }.toFloat()
            val top = LayoutUnits.fromTwips(setup.height) - HeaderDistance - height
            placeMargin(document, page, footer, number, top, TextRole.FOOTER, fields)
        }
    }

    /**
     * Los adornos de página de un encabezado o pie van detrás de todo lo demás: se ponen al principio
     * de la lista de la página. Sus desplazamientos cuentan desde la esquina de arriba a la izquierda de la hoja.
     */
    private fun placeDecorations(page: PageBuilder, content: HeaderFooter) {
        var slot = 0
        for (shape in content.shapes.sortedBy { it.layer }) {
            val sheetWidth = LayoutUnits.fromTwips(page.section.pageSetup.width)
            // Un adorno puede ocupar la hoja entera: cabe en ella, no solo entre los márgenes.
            val (width, height) = fit(shape, sheetWidth, page.sheetHeight)
            val left = LayoutUnits.fromTwips(shape.offsetX).coerceIn(0f, maxOf(0f, sheetWidth - width))
            val top = LayoutUnits.fromTwips(shape.offsetY).coerceIn(0f, maxOf(0f, page.sheetHeight - height))
            page.fragments.add(
                slot++,
                ImageFragment(DocPosition(-1, 0), shape, LayoutRect(left, top, left + width, top + height), decoration = true),
            )
        }
    }

    private fun placeMargin(
        document: Document,
        page: PageBuilder,
        content: HeaderFooter,
        number: Int,
        top: Float,
        role: TextRole,
        fields: PageFields,
    ) {
        var y = top
        for (paragraph in content.paragraphs) {
            val plan = RequestBuilder.plan(document, paragraph, page.pageWidth, pageNumber = number, fields = fields)
            val result = measure(plan.request)
            val x = page.pageLeft + plan.left
            page.fragments.add(
                TextFragment(
                    position = DocPosition(0, 0),
                    text = plan.request.text,
                    measured = result,
                    firstLine = 0,
                    lastLine = result.lines.lastIndex,
                    x = x,
                    paragraphTop = y,
                    bounds = LayoutRect(x, y, x + plan.request.width, y + result.height),
                    role = role,
                ),
            )
            y += result.height
        }
    }

    internal companion object {
        const val Tolerance = 0.5f

        /** Cada tantas pasadas parciales seguidas se hace una completa, que de paso limpia las cachés. */
        const val FullEvery = 200

        /** Hueco entre una imagen flotante y el texto que la rodea, en unidades de diseño. */
        const val WrapGap = 8f

        /** Alto entre muestras del contorno de una figura con texto estrecho. */
        const val ContourStep = 4f

        /** Parte máxima de la columna que puede ocupar una imagen para que el texto quepa a su lado. */
        const val MaxFloatShare = 0.7f

        /** Líneas mínimas de un párrafo en cada página al partirlo (viudas y huérfanas). */
        const val MinSplitLines = 2

        /** Cuerpo de las notas al pie (9 pt) y largo de su línea separadora. */
        const val NoteHalfPoints = 18
        const val SeparatorChars = 18

        val BreakHeight = LayoutUnits.fromTwips(240)
        val CellPadding = LayoutUnits.fromTwips(108)
        val MinRowHeight = LayoutUnits.fromTwips(200)
        val HeaderDistance = LayoutUnits.fromTwips(720)
    }
}
