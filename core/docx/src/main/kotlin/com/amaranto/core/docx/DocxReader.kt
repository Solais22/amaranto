package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.references.Footnotes
import com.amaranto.core.model.ModelPool
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.page.PageColumn
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.model.page.Section

/**
 * Un documento de Word ya leído. [media] son los bytes de las imágenes por su `mediaId`.
 * [losses] describe, en español, lo que el archivo traía y no se ha podido conservar.
 */
class DocxImport(val document: Document, val media: Map<String, ByteArray>, val losses: List<String>)

/** Lee archivos `.docx` (Office Open XML). El contenido del archivo se trata como no fiable. */
object DocxReader {

    /** El tamaño más grande de archivo que se intenta abrir. */
    const val MaxFileBytes: Int = DocxPackage.MaxFileBytes

    /** @throws DocxException si el archivo no es un documento de Word legible. */
    fun read(file: ByteArray): DocxImport = try {
        parse(DocxPackage.open(file))
    } catch (error: IllegalArgumentException) {
        throw DocxException("El documento tiene una estructura que no se puede leer", error)
    } catch (error: IndexOutOfBoundsException) {
        throw DocxException("El documento tiene una estructura que no se puede leer", error)
    } catch (error: OutOfMemoryError) {
        throw DocxException("El documento es demasiado grande para este teléfono", error)
    }

    private fun parse(pkg: DocxPackage): DocxImport {
        val mainPath = pkg.relationships("").firstOrNull { it.type == "officeDocument" && !it.external }?.target
            ?: "word/document.xml"
        val relationships = pkg.relationships(mainPath)

        fun part(type: String): XmlNode? =
            relationships.firstOrNull { it.type == type && !it.external }?.let { pkg.xml(it.target) }

        val losses = LossReport()
        val theme = ThemeFonts.read(part("theme"))
        // Lo que solo aparece en la lista de estilos no se anuncia: puede que nadie lo use.
        val quiet = PropertyReader(theme, LossReport())
        val stylesPart = part("styles")
        val styles = StylesReader.read(stylesPart, quiet)
        val numbering = NumberingReader.read(part("numbering"), stylesPart)
        val comments = CommentsReader.read(part("comments"), part("commentsExtended"))
        val media = MediaCollector(pkg)
        val context = ReadContext(styles, PropertyReader(theme, losses), losses, media, comments.keys, FootnotesReader.read(part("footnotes")), ThemePalette.read(part("theme")))
        val evenHeaders = Ooxml.toggle(part("settings")?.child("w:evenAndOddHeaders")) == true
        val hyphenation = Ooxml.toggle(part("settings")?.child("w:autoHyphenation")) == true
        val mirror = Ooxml.toggle(part("settings")?.child("w:mirrorMargins")) == true

        // `w:background` va antes del cuerpo en el archivo: se conoce cuando llega el primer bloque.
        var pageColor: Int? = null
        val sections = ArrayList<Section>()
        var header: HeaderFooter? = null
        var footer: HeaderFooter? = null
        // La marca de agua de Word es una forma de texto dentro del encabezado; también se hereda.
        var watermark: String? = null

        /** El tamaño y los márgenes de la hoja de una sección, en EMU, para colocar las formas de sus encabezados. */
        fun sheetOf(settings: XmlNode?, footer: Boolean = false): Sheet {
            fun emu(node: XmlNode?, attribute: String, fallback: Int) =
                (node?.get(attribute)?.toIntOrNull() ?: fallback).toDouble() * Ooxml.EmuPerTwip
            val size = settings?.child("w:pgSz")
            val margins = settings?.child("w:pgMar")
            val height = emu(size, "w:h", 16838)
            // El párrafo de un encabezado empieza a la distancia del encabezado; el de un pie, una línea sobre su borde.
            val paragraphTop = if (footer) height - emu(margins, "w:footer", 720) - FooterLine else emu(margins, "w:header", 720)
            return Sheet(
                width = emu(size, "w:w", 11906), height = height,
                left = emu(margins, "w:left", 1440), right = emu(margins, "w:right", 1440),
                top = emu(margins, "w:top", 1440), bottom = emu(margins, "w:bottom", 1440),
                paragraphTop = paragraphTop,
            )
        }

        /** El encabezado o pie propio de la sección; si no declara ninguno, el de la anterior. */
        fun side(settings: XmlNode?, name: String, inherited: HeaderFooter?, type: String = "default"): HeaderFooter? {
            val references = settings?.all(name).orEmpty()
            val reference = references.firstOrNull { (it["w:type"] ?: "default") == type } ?: return inherited
            val relation = relationships.firstOrNull { it.id == reference["r:id"] && !it.external } ?: return null
            val root = pkg.xml(relation.target) ?: return null
            if (type == "default" && name == "w:headerReference") {
                watermark = root.find("v:shape")?.find("v:textpath")?.get("string")?.trim()?.takeIf { it.isNotEmpty() }
            }
            val reader = BodyReader(context, pkg.relationships(relation.target))
            reader.sheet = sheetOf(settings, footer = name == "w:footerReference")
            val blocks = reader.readContainer(root, Place.SIDE)
            val paragraphs = blocks.filterIsInstance<Paragraph>()
            // Las formas sueltas de un encabezado o pie (marcos, pestañas, bandas) son adornos de página.
            val shapes = blocks.filterIsInstance<Image>().take(HeaderFooter.MaxShapes)
            if (paragraphs.size + shapes.size != blocks.size) losses.add(Loss.HEADER_CONTENT)
            val text = paragraphs.any { it.runs.isNotEmpty() }
            return if (!text && shapes.isEmpty()) null else HeaderFooter(if (text) paragraphs else emptyList(), shapes)
        }

        /** Lo anclado a la hoja se guarda medido desde su columna: se resta dónde empieza esta. */
        fun inColumns(blocks: List<Block>, setup: PageSetup): List<Block> {
            if (setup.columns == 1) return blocks
            var column = 0
            var broken = -1
            return blocks.mapIndexed { index, block ->
                var holder = index
                while (blocks.getOrNull(holder) is Image) holder++
                val paragraph = blocks.getOrNull(holder) as? Paragraph
                if (paragraph?.properties?.columnBreakBefore == true && broken != holder) {
                    broken = holder
                    column = (column + 1) % setup.columns
                }
                if (column > 0 && block is Image && block in context.fromSheetLeft) {
                    block.copy(offsetX = (block.offsetX - setup.startOfColumn(column)).coerceIn(-20000, 20000))
                } else {
                    block
                }
            }
        }

        fun close(settings: XmlNode?, blocks: List<Block>) {
            val columns = settings?.child("w:cols")?.get("w:num")?.toIntOrNull() ?: 1
            // Las columnas se importan; solo se avisa de las que Amaranto no puede reproducir.
            val unequal = settings?.child("w:cols")?.get("w:equalWidth") in listOf("0", "false", "off")
            if (columns > PageSetup.MaxColumns || (columns > 1 && unequal && unevenColumns(settings?.child("w:cols"), columns).isEmpty())) {
                losses.add(Loss.COLUMNS)
            }
            header = side(settings, "w:headerReference", header)
            footer = side(settings, "w:footerReference", footer)
            val titlePage = Ooxml.toggle(settings?.child("w:titlePg")) == true
            val setup = pageSetup(settings, pageColor, hyphenation, watermark).copy(mirrorMargins = mirror)
            sections.add(
                Section(
                    blocks = inColumns(blocks, setup).ifEmpty { listOf(Paragraph()) },
                    pageSetup = setup,
                    header = header,
                    footer = footer,
                    differentFirstPage = titlePage,
                    firstHeader = if (titlePage) side(settings, "w:headerReference", null, "first") else null,
                    firstFooter = if (titlePage) side(settings, "w:footerReference", null, "first") else null,
                    differentOddEven = evenHeaders,
                    continuous = settings?.child("w:type")?.get("w:val") == "continuous",
                    evenHeader = if (evenHeaders) side(settings, "w:headerReference", null, "even") else null,
                    evenFooter = if (evenHeaders) side(settings, "w:footerReference", null, "even") else null,
                ),
            )
        }

        val reader = BodyReader(context, relationships)
        // El margen izquierdo de la primera sección: se busca (una sola vez) solo si una forma lo necesita.
        val firstMargin by lazy {
            var found: Double? = null
            runCatching {
                pkg.stream(mainPath)?.use { input ->
                    Xml.streamBody(input) { _, child ->
                        if (found == null) {
                            val settings = if (child.name == "w:sectPr") child else child.child("w:pPr")?.child("w:sectPr")
                            if (settings != null) found = sheetOf(settings).left
                        }
                    }
                }
            }
            found ?: (1440.0 * Ooxml.EmuPerTwip)
        }
        reader.pageMargin = { firstMargin }
        val pool = ModelPool()
        var blocks = ArrayList<Block>()
        var last: XmlNode? = null
        /** Lee un nodo del cuerpo; [previous] y [next] son los nombres de sus vecinos. */
        fun handle(node: XmlNode, previous: String?, next: String?) {
            if (node.name == "w:sectPr") {
                last = node
                return
            }
            val ending = if (node.name == "w:p") node.child("w:pPr")?.child("w:sectPr") else null
            // En un salto continuo, Word no da altura al párrafo vacío que solo lleva la sección.
            val collapses = ending != null && ending.child("w:type")?.get("w:val") == "continuous" &&
                node.children.all { it.name == "w:pPr" } && node.child("w:pPr")?.child("w:numPr") == null
            val onlyCarrier = ending != null && blocks.isNotEmpty() &&
                (collapses && blocks.last() is Paragraph || Nodes.isSectionCarrier(node) && blocks.last() !is Paragraph)
            if (!onlyCarrier) {
                // Solo hace falta saber cómo se llaman los vecinos, no leerlos.
                val around = ArrayList<XmlNode>(3)
                if (previous != null) around.add(XmlNode(previous, emptyMap()))
                val index = around.size
                around.add(node)
                if (next != null) around.add(XmlNode(next, emptyMap()))
                val before = blocks.size
                reader.readNode(around, index, Place.BODY, blocks)
                // Lo recién leído comparte sus formatos con lo anterior: así un documento enorme cabe.
                for (position in before until blocks.size) blocks[position] = pool.block(blocks[position])
            }
            if (ending != null) {
                close(ending, blocks)
                blocks = ArrayList()
            }
        }

        // El cuerpo se lee por partes: en memoria solo hay el bloque que se está leyendo y el siguiente
        // (hace falta mirar uno adelante para reconocer el párrafo vacío que Word pone tras una tabla).
        var held: XmlNode? = null
        var heldPrevious: String? = null
        var started = false
        val stream = pkg.stream(mainPath) ?: throw DocxException("No es un documento de Word (.docx)")
        stream.use {
            Xml.streamBody(it) { root, child ->
                if (!started) {
                    started = true
                    pageColor = Ooxml.color(root.child("w:background")?.get("w:color"))
                }
                val wrapper = XmlNode("w:body", emptyMap())
                wrapper.children.add(child)
                for (node in Nodes.blocks(wrapper)) {
                    held?.let { current ->
                        handle(current, heldPrevious, node.name)
                        heldPrevious = current.name
                    }
                    held = node
                }
            }
        }
        held?.let { handle(it, heldPrevious, null) }
        if (blocks.isNotEmpty() || last != null || sections.isEmpty()) close(last, blocks)

        val used = comments.filterKeys { it in context.usedComments }
        val papers = paperStyles(pkg)
        val styled = if (papers.isEmpty()) {
            sections
        } else {
            sections.mapIndexed { index, section ->
                val style = papers.getOrNull(index) ?: return@mapIndexed section
                section.copy(pageSetup = section.pageSetup.copy(paperStyle = style))
            }
        }
        return DocxImport(
            document = Footnotes.renumber(Document(styled, styles.sheet, numbering, used)),
            media = media.files,
            losses = losses.messages(),
        )
    }

    /** El estilo de fondo de cada sección, si el archivo lo trae en su propiedad propia. */
    private fun paperStyles(pkg: DocxPackage): List<PaperStyle> {
        val target = pkg.relationships("").firstOrNull { it.type == "custom-properties" && !it.external }?.target
            ?: return emptyList()
        val property = pkg.xml(target)?.children
            ?.firstOrNull { it["name"] == DocxWriter.PaperStyleProperty } ?: return emptyList()
        val value = property.children.firstOrNull()?.text.orEmpty()
        return value.split(',').map { name -> PaperStyle.entries.firstOrNull { it.name == name } ?: PaperStyle.PLAIN }
    }

    /** Los anchos propios de `w:cols`; vacío si son iguales o no cuadran con el número de columnas. */
    private fun unevenColumns(cols: XmlNode?, count: Int): List<PageColumn> {
        if (cols?.get("w:equalWidth") !in listOf("0", "false", "off")) return emptyList()
        val columns = cols?.all("w:col").orEmpty().mapNotNull { column ->
            val width = Ooxml.twips(column["w:w"])?.coerceIn(1, MaxPage) ?: return@mapNotNull null
            PageColumn(width, (Ooxml.twips(column["w:space"]) ?: 0).coerceIn(0, MaxPage))
        }
        return if (count > 1 && columns.size == count) columns else emptyList()
    }

    private fun pageSetup(settings: XmlNode?, color: Int?, hyphenation: Boolean = false, watermark: String? = null): PageSetup {
        val page = settings?.child("w:pgSz")
        val width = (Ooxml.twips(page?.get("w:w")) ?: PageSize.LETTER.width).coerceIn(MinPage, MaxPage)
        val height = (Ooxml.twips(page?.get("w:h")) ?: PageSize.LETTER.height).coerceIn(MinPage, MaxPage)
        val landscape = width > height
        val margins = settings?.child("w:pgMar")

        fun margin(vararg names: String): Int =
            (names.firstNotNullOfOrNull { Ooxml.twips(margins?.get("w:$it")) } ?: 1440)
                // Un margen negativo en Word solo cambia cómo se solapa el encabezado.
                .let { if (it < 0) -it else it }
                .coerceIn(0, MaxPage)

        /** Garantiza que los dos márgenes enfrentados dejen sitio para escribir. */
        fun fit(first: Int, second: Int, length: Int): Pair<Int, Int> {
            if (first.toLong() + second < length - MinContent) return first to second
            val half = (length - MinContent) / 2
            return minOf(first, half) to minOf(second, half)
        }

        val (top, bottom) = fit(margin("top"), margin("bottom"), height)
        val (start, end) = fit(margin("left", "start"), margin("right", "end"), width)
        val contentWidth = width - start - end
        val cols = settings?.child("w:cols")
        val count = (cols?.get("w:num")?.toIntOrNull() ?: 1).coerceIn(1, PageSetup.MaxColumns)
        val gap = (Ooxml.twips(cols?.get("w:space")) ?: PageSetup.DefaultColumnGap).coerceAtLeast(0)
            .coerceAtMost((contentWidth - PageSetup.MinColumnWidth * count) / maxOf(1, count - 1))
            .coerceAtLeast(0)
        val uneven = unevenColumns(cols, count)
        return PageSetup(
            size = if (landscape) PageSize(height, width) else PageSize(width, height),
            orientation = if (landscape) Orientation.LANDSCAPE else Orientation.PORTRAIT,
            margins = Margins(top, bottom, start, end),
            color = color,
            columns = if (count > 1 && (uneven.isNotEmpty() || contentWidth - gap * (count - 1) >= PageSetup.MinColumnWidth * count)) count else 1,
            unevenColumns = uneven,
            columnGap = gap,
            lineNumbers = settings?.child("w:lnNumType") != null,
            hyphenation = hyphenation,
            watermark = watermark?.take(PageSetup.MaxWatermark),
            verticalAlign = when (settings?.child("w:vAlign")?.get("w:val")) {
                "center" -> com.amaranto.core.model.block.VerticalAlign.CENTER
                "bottom" -> com.amaranto.core.model.block.VerticalAlign.BOTTOM
                else -> com.amaranto.core.model.block.VerticalAlign.TOP
            },
            pageBorder = settings?.child("w:pgBorders")?.let { borders ->
                // Amaranto guarda un solo borde para los cuatro lados: se toma el primero que exista.
                listOf("w:top", "w:left", "w:bottom", "w:right").firstNotNullOfOrNull { borders.child(it) }
            }?.takeIf { it.get("w:val").let { value -> value != null && value != "nil" && value != "none" } }?.let { side ->
                val color = side.get("w:color")?.takeIf { it.length == 6 }?.toIntOrNull(16)?.let { 0xFF000000.toInt() or it }
                Border(BorderStyle.SINGLE, (side.get("w:sz")?.toIntOrNull() ?: 4).coerceIn(2, 96), color)
            },
        )
    }

    /** Alto de una línea de pie (12 puntos) en EMU, para calcular dónde empieza su párrafo. */
    private const val FooterLine = 240.0 * Ooxml.EmuPerTwip
    private const val MinPage = 1440
    private const val MaxPage = 63_360
    private const val MinContent = 360
}
