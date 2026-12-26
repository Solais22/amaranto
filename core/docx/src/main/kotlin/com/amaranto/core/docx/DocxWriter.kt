package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.Section
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Escribe un [Document] como archivo `.docx` (Office Open XML). */
object DocxWriter {

    /** Tipo MIME de un `.docx`. */
    const val MimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    /** [media] son los bytes de las imágenes del documento por su `mediaId`. */
    fun write(document: Document, media: Map<String, ByteArray> = emptyMap(), title: String = ""): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip -> Export(document, media, title, zip).run() }
        return output.toByteArray()
    }

    private const val Package = "http://schemas.openxmlformats.org/package/2006"

    /** Nombre de la propiedad personalizada con el estilo de fondo de cada sección. */
    internal const val PaperStyleProperty = "AmarantoFondoHoja"
    private const val Office = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val CommentsExtendedType = "http://schemas.microsoft.com/office/2011/relationships/commentsExtended"
    private const val ContentPrefix = "application/vnd.openxmlformats-officedocument.wordprocessingml."
    private const val Compatibility = "http://schemas.openxmlformats.org/markup-compatibility/2006"

    private val Namespaces: Array<Pair<String, Any?>> = arrayOf(
        "xmlns:w" to "http://schemas.openxmlformats.org/wordprocessingml/2006/main",
        "xmlns:r" to Office,
        "xmlns:wp" to "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing",
        "xmlns:a" to "http://schemas.openxmlformats.org/drawingml/2006/main",
        "xmlns:pic" to "http://schemas.openxmlformats.org/drawingml/2006/picture",
        "xmlns:v" to "urn:schemas-microsoft-com:vml",
        "xmlns:o" to "urn:schemas-microsoft-com:office:office",
        "xmlns:wps" to "http://schemas.microsoft.com/office/word/2010/wordprocessingShape",
    )

    private const val WatermarkCharWidth = 58
    private const val WatermarkMaxWidth = 520

    /** Definición estándar de la forma «WordArt» que usan las marcas de agua de Word. */
    private const val WatermarkShapeType =
        "<v:shapetype id=\"_x0000_t136\" coordsize=\"21600,21600\" o:spt=\"136\" adj=\"10800\" " +
            "path=\"m@7,l@8,m@5,21600l@6,21600e\"><v:formulas><v:f eqn=\"sum #0 0 10800\"/>" +
            "<v:f eqn=\"prod #0 2 1\"/><v:f eqn=\"sum 21600 0 @1\"/><v:f eqn=\"sum 0 0 @2\"/>" +
            "<v:f eqn=\"sum 21600 0 @3\"/><v:f eqn=\"if @0 @3 0\"/><v:f eqn=\"if @0 21600 @1\"/>" +
            "<v:f eqn=\"if @0 0 @2\"/><v:f eqn=\"if @0 @4 21600\"/><v:f eqn=\"mid @5 @6\"/>" +
            "<v:f eqn=\"mid @8 @5\"/><v:f eqn=\"mid @7 @8\"/><v:f eqn=\"mid @6 @7\"/>" +
            "<v:f eqn=\"sum @6 0 @5\"/></v:formulas><v:path textpathok=\"t\" o:connecttype=\"custom\" " +
            "o:connectlocs=\"@9,0;@10,10800;@11,21600;@12,10800\" o:connectangles=\"270,180,90,0\"/>" +
            "<v:textpath on=\"t\" fitshape=\"t\"/><v:handles><v:h position=\"#0,bottomRight\" " +
            "xrange=\"6629,14971\"/></v:handles><o:lock v:ext=\"edit\" text=\"t\" shapetype=\"t\"/></v:shapetype>"

    private val ImageTypes = mapOf(
        "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "gif" to "image/gif",
        "bmp" to "image/bmp", "tif" to "image/tiff", "tiff" to "image/tiff", "webp" to "image/webp",
        "emf" to "image/x-emf", "wmf" to "image/x-wmf", "svg" to "image/svg+xml",
    )

    private class Link(val id: String, val type: String, val target: String, val external: Boolean = false)

    private class Export(
        private val document: Document,
        private val media: Map<String, ByteArray>,
        private val title: String,
        private val zip: ZipOutputStream,
    ) {
        private val links = ArrayList<Link>()

        /** Nombre de la parte y su tipo de contenido. */
        private val parts = ArrayList<Pair<String, String>>()
        private val imageLinks = HashMap<String, String>()
        private val mediaTargets = HashMap<String, String>()
        private val imageNames = HashSet<String>()
        private val imageExtensions = LinkedHashSet<String>()
        private var drawings = 0

        fun run() {
            val used = usedComments()
            // Las respuestas son comentarios aparte en el archivo: necesitan sus propios números.
            var next = (document.comments.keys.maxOrNull() ?: 0) + 1
            val ids: CommentIds = used.associateWith { id ->
                listOf(id) + List(document.comments.getValue(id).replies.size) { next++ }
            }
            val references = headersAndFooters()
            mainPart(ids, references)
            footnotes()
            styles()
            settings()
            if (document.numbering.abstracts.isNotEmpty()) numbering()
            if (ids.isNotEmpty()) comments(ids)
            val custom = paperStyles()
            relationships(custom)
            core()
            if (custom) customProperties()
            contentTypes(custom)
        }

        /** Textos de las notas al pie, en el orden en que se escriben; su número en Word es su posición. */
        private val footnoteTexts = ArrayList<String>()

        private fun footnoteId(text: String): Int {
            footnoteTexts.add(text)
            return footnoteTexts.size
        }

        /** Escribe `footnotes.xml` con las notas que salieron en el cuerpo, si hubo alguna. */
        private fun footnotes() {
            if (footnoteTexts.isEmpty()) return
            val bytes = XmlWriter.document("w:footnotes", *Namespaces) {
                element("w:footnote", "w:type" to "separator", "w:id" to -1) {
                    element("w:p") { element("w:r") { element("w:separator") } }
                }
                element("w:footnote", "w:type" to "continuationSeparator", "w:id" to 0) {
                    element("w:p") { element("w:r") { element("w:continuationSeparator") } }
                }
                footnoteTexts.forEachIndexed { index, text ->
                    element("w:footnote", "w:id" to index + 1) {
                        element("w:p") {
                            element("w:r") {
                                element("w:rPr") { element("w:vertAlign", "w:val" to "superscript") }
                                element("w:footnoteRef")
                            }
                            element("w:r") { textContent(this, " $text") }
                        }
                    }
                }
            }
            part("footnotes.xml", "footnotes", bytes)
            link("footnotes", "footnotes.xml")
        }

        private fun usedComments(): List<Int> {
            val found = LinkedHashSet<Int>()
            fun visit(paragraph: Paragraph) {
                paragraph.runs.forEach { found.addAll(it.annotations.commentIds) }
            }
            document.blocks.forEach { block ->
                if (block is Paragraph) visit(block)
                if (block is Table) {
                    block.rows.forEach { row ->
                        row.cells.forEach { cell -> cell.blocks.filterIsInstance<Paragraph>().forEach(::visit) }
                    }
                }
            }
            return found.filter { it in document.comments }
        }

        private fun put(path: String, bytes: ByteArray) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(bytes)
            zip.closeEntry()
        }

        private fun part(name: String, kind: String, bytes: ByteArray) {
            put("word/$name", bytes)
            parts.add("/word/$name" to ContentPrefix + kind + "+xml")
        }

        /** Relación de un enlace externo; una misma dirección usa siempre la misma. */
        private fun externalLink(url: String): String {
            links.firstOrNull { it.external && it.target == url }?.let { return it.id }
            val id = "rId${links.size + 1}"
            links.add(Link(id, "$Office/hyperlink", url, external = true))
            return id
        }

        private fun link(type: String, target: String): String {
            val id = "rId${links.size + 1}"
            links.add(Link(id, if (':' in type) type else "$Office/$type", target))
            return id
        }

        /**
         * Crea las partes de encabezado y pie. En Word una sección sin referencia hereda la de la
         * anterior, así que para quitarlo hay que escribir uno vacío.
         */
        private fun headersAndFooters(): List<SideReferences> {
            var headers = 0
            var footers = 0
            var hasHeader = false
            var hasFooter = false

            fun create(value: HeaderFooter?, kind: String, number: Int, watermark: String? = null): String {
                val root = if (kind == "header") "w:hdr" else "w:ftr"
                val body = BodyWriter(null, { null }, { ++drawings })
                val name = "$kind$number.xml"
                // Las imágenes del encabezado (logotipos) tienen sus propias relaciones, en la parte del encabezado.
                val headerLinks = ArrayList<Link>()
                fun relation(mediaId: String): String? {
                    val target = mediaTarget(mediaId) ?: return null
                    headerLinks.firstOrNull { it.target == target }?.let { return it.id }
                    val id = "rId${headerLinks.size + 1}"
                    headerLinks.add(Link(id, "$Office/image", target))
                    return id
                }
                val bytes = XmlWriter.document(root, *Namespaces) {
                    val marked = watermark != null && kind == "header"
                    val own = value?.paragraphs.orEmpty()
                    // Con marca de agua y sin texto propio, el párrafo de la forma basta como encabezado.
                    val paragraphs = if (marked && own.isEmpty()) emptyList() else own.ifEmpty { listOf(Paragraph()) }
                    // Los adornos de página (marcos, pestañas) van primero, en un párrafo que no ocupa alto.
                    DecorationWriter.paragraph(this, value?.shapes.orEmpty(), ::relation) { ++drawings }
                    paragraphs.forEach { body.paragraph(this, it) }
                    // La marca de agua de Word vive en el encabezado, como una forma de texto en diagonal.
                    if (watermark != null && kind == "header") watermark(watermark)
                }
                part(name, kind, bytes)
                if (headerLinks.isNotEmpty()) writeLinks("word/_rels/$name.rels", headerLinks)
                return link(kind, name)
            }

            return document.sections.map { section ->
                val mark = section.pageSetup.watermark
                val header = if (section.header != null || hasHeader || mark != null) {
                    create(section.header, "header", ++headers, mark)
                } else {
                    null
                }
                val footer = if (section.footer != null || hasFooter) {
                    create(section.footer, "footer", ++footers)
                } else {
                    null
                }
                hasHeader = section.header != null || mark != null
                hasFooter = section.footer != null
                // Con una variante activa se escribe siempre su parte, vacía si no hay contenido.
                val first = section.differentFirstPage
                val even = section.differentOddEven
                SideReferences(
                    header = header,
                    footer = footer,
                    firstHeader = if (first) create(section.firstHeader, "header", ++headers, mark) else null,
                    firstFooter = if (first) create(section.firstFooter, "footer", ++footers) else null,
                    evenHeader = if (even) create(section.evenHeader, "header", ++headers, mark) else null,
                    evenFooter = if (even) create(section.evenFooter, "footer", ++footers) else null,
                )
            }
        }

        /** Párrafo mínimo con la forma de texto que Word reconoce como marca de agua. */
        private fun XmlWriter.watermark(text: String) {
            val width = minOf(WatermarkCharWidth * text.length, WatermarkMaxWidth)
            val height = width * 2 / text.length
            element("w:p") {
                element("w:pPr") {
                    element("w:spacing", "w:before" to 0, "w:after" to 0, "w:line" to 20, "w:lineRule" to "exact")
                }
                element("w:r") {
                    element("w:pict") {
                        raw(WatermarkShapeType)
                        element(
                            "v:shape",
                            "id" to "PowerPlusWaterMarkObject1",
                            "o:spid" to "_x0000_s2049",
                            "type" to "#_x0000_t136",
                            "style" to "position:absolute;margin-left:0;margin-top:0;width:${width}pt;height:${height}pt;" +
                                "rotation:315;z-index:-251658752;mso-position-horizontal:center;" +
                                "mso-position-horizontal-relative:margin;mso-position-vertical:center;" +
                                "mso-position-vertical-relative:margin",
                            "o:allowincell" to "f",
                            "fillcolor" to "silver",
                            "stroked" to "f",
                        ) {
                            element("v:fill", "opacity" to ".5")
                            element("v:textpath", "style" to "font-family:Calibri;font-size:1pt", "string" to text)
                        }
                    }
                }
            }
        }

        private fun image(mediaId: String): String? {
            imageLinks[mediaId]?.let { return it }
            val target = mediaTarget(mediaId) ?: return null
            return link("image", target).also { imageLinks[mediaId] = it }
        }

        /** Guarda los bytes de la imagen en el archivo (una sola vez) y da su ruta desde `word/`. */
        private fun mediaTarget(mediaId: String): String? {
            mediaTargets[mediaId]?.let { return it }
            val bytes = media[mediaId] ?: return null
            var name = mediaId.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.').ifEmpty { "imagen" }
            if (name.substringAfterLast('.', "").lowercase() !in ImageTypes) name += "." + sniff(bytes)
            var unique = name
            var number = 2
            while (!imageNames.add(unique.lowercase())) unique = "${number++}-$name"
            imageExtensions.add(unique.substringAfterLast('.'))
            put("word/media/$unique", bytes)
            return "media/$unique".also { mediaTargets[mediaId] = it }
        }

        private fun sniff(bytes: ByteArray): String {
            fun starts(vararg prefix: Int) =
                bytes.size >= prefix.size && prefix.indices.all { bytes[it] == prefix[it].toByte() }
            return when {
                starts(0xFF, 0xD8) -> "jpg"
                starts(0x47, 0x49, 0x46) -> "gif"
                starts(0x42, 0x4D) -> "bmp"
                starts(0x52, 0x49, 0x46, 0x46) -> "webp"
                else -> "png"
            }
        }

        private fun mainPart(ids: CommentIds, references: List<SideReferences>) {
            val body = BodyWriter(CommentRanges(document.blocks, ids), ::image, { ++drawings }, ::externalLink, ::footnoteId)
            val color = document.sections.firstNotNullOfOrNull { it.pageSetup.color }
            val bytes = XmlWriter.document("w:document", *Namespaces) {
                if (color != null) element("w:background", "w:color" to Ooxml.hex(color))
                element("w:body") {
                    document.sections.forEachIndexed { index, section ->
                        val last = index == document.sections.lastIndex
                        val properties: XmlWriter.() -> Unit = { sectionProperties(this, section, references[index]) }
                        val blocks = section.blocks
                        // Un párrafo vacío al final de una sección continua no puede llevar el salto:
                        // se leería como el simple portador de la sección y se perdería.
                        val apart = blocks.last() !is Paragraph || section.continuous && blocks.size > 1 &&
                            (blocks.last() as Paragraph).runs.isEmpty() && blocks[blocks.lastIndex - 1] is Paragraph
                        blocks.forEachIndexed { position, block ->
                            val closes = !last && !apart && position == blocks.lastIndex
                            body.block(this, block, properties.takeIf { closes && block is Paragraph })
                            // Word exige un párrafo entre dos tablas y detrás de la última.
                            val next = blocks.getOrNull(position + 1)
                            if (block is Table && (next is Table || next == null && last)) element("w:p")
                        }
                        body.flushAnchors(this)
                        if (!last && apart) {
                            element("w:p") { element("w:pPr") { properties() } }
                        }
                        if (last) properties()
                    }
                }
            }
            put("word/document.xml", bytes)
            parts.add("/word/document.xml" to ContentPrefix + "document.main+xml")
        }

        private fun sectionProperties(xml: XmlWriter, section: Section, references: SideReferences) {
            val setup = section.pageSetup
            xml.element("w:sectPr") {
                references.header?.let { element("w:headerReference", "w:type" to "default", "r:id" to it) }
                references.footer?.let { element("w:footerReference", "w:type" to "default", "r:id" to it) }
                references.firstHeader?.let { element("w:headerReference", "w:type" to "first", "r:id" to it) }
                references.firstFooter?.let { element("w:footerReference", "w:type" to "first", "r:id" to it) }
                references.evenHeader?.let { element("w:headerReference", "w:type" to "even", "r:id" to it) }
                references.evenFooter?.let { element("w:footerReference", "w:type" to "even", "r:id" to it) }
                if (section.continuous) element("w:type", "w:val" to "continuous")
                element(
                    "w:pgSz",
                    "w:w" to setup.width,
                    "w:h" to setup.height,
                    "w:orient" to "landscape".takeIf { setup.orientation == Orientation.LANDSCAPE },
                )
                val margins = setup.margins
                element(
                    "w:pgMar",
                    "w:top" to margins.top,
                    "w:right" to margins.end,
                    "w:bottom" to margins.bottom,
                    "w:left" to margins.start,
                    "w:header" to minOf(708, margins.top),
                    "w:footer" to minOf(708, margins.bottom),
                    "w:gutter" to 0,
                )
                setup.pageBorder?.takeIf { it.style != com.amaranto.core.model.block.BorderStyle.NONE }?.let { border ->
                    element("w:pgBorders", "w:offsetFrom" to "page") {
                        val attributes = arrayOf(
                            "w:val" to "single",
                            "w:sz" to border.widthEighthPoints.coerceIn(2, 96),
                            "w:space" to 24,
                            "w:color" to (border.color?.let { String.format("%06X", it and 0xFFFFFF) } ?: "auto"),
                        )
                        for (side in listOf("w:top", "w:left", "w:bottom", "w:right")) element(side, *attributes)
                    }
                }
                if (setup.lineNumbers) element("w:lnNumType", "w:countBy" to 1, "w:restart" to "newPage")
                if (setup.columns > 1) {
                    if (setup.unevenColumns.size == setup.columns) {
                        element("w:cols", "w:num" to setup.columns, "w:space" to setup.columnGap, "w:equalWidth" to 0) {
                            for (column in setup.unevenColumns) element("w:col", "w:w" to column.width, "w:space" to column.space)
                        }
                    } else {
                        element("w:cols", "w:num" to setup.columns, "w:space" to setup.columnGap)
                    }
                }
                when (setup.verticalAlign) {
                    com.amaranto.core.model.block.VerticalAlign.TOP -> Unit
                    com.amaranto.core.model.block.VerticalAlign.CENTER -> element("w:vAlign", "w:val" to "center")
                    com.amaranto.core.model.block.VerticalAlign.BOTTOM -> element("w:vAlign", "w:val" to "bottom")
                }
                if (section.differentFirstPage) element("w:titlePg")
            }
        }

        private fun styles() {
            val sheet = document.styles
            val bytes = XmlWriter.document("w:styles", *Namespaces) {
                element("w:docDefaults") {
                    element("w:rPrDefault") { charProperties(sheet.defaultCharFormat, inStyle = true) }
                    element("w:pPrDefault") {
                        element("w:pPr") { paragraphElements(sheet.defaultParagraphProperties) }
                    }
                }
                for (style in sheet.styles.values) {
                    val character = style.type == com.amaranto.core.model.style.StyleType.CHARACTER
                    element(
                        "w:style",
                        "w:type" to if (character) "character" else "paragraph",
                        "w:styleId" to style.id,
                        "w:default" to "1".takeIf { style.id == com.amaranto.core.model.style.StyleSheet.NORMAL },
                    ) {
                        element("w:name", "w:val" to wordName(style.id, style.name))
                        style.basedOn?.let { element("w:basedOn", "w:val" to it) }
                        style.nextStyleId?.let { element("w:next", "w:val" to it) }
                        element("w:qFormat")
                        if (!character) element("w:pPr") { paragraphElements(style.paragraphProperties) }
                        charProperties(style.charFormat, inStyle = true)
                    }
                }
            }
            part("styles.xml", "styles", bytes)
            link("styles", "styles.xml")
        }

        /** Word reconoce sus estilos propios por el nombre en inglés. */
        private fun wordName(id: String, name: String): String = when {
            id == "Title" -> "Title"
            id == "Subtitle" -> "Subtitle"
            id.matches(Regex("Heading[1-9]")) -> "heading ${id.last()}"
            else -> name
        }

        private fun settings() {
            val bytes = XmlWriter.document("w:settings", *Namespaces) {
                if (document.sections.any { it.pageSetup.color != null }) element("w:displayBackgroundShape")
                element("w:defaultTabStop", "w:val" to 720)
                // Word guarda los guiones automáticos para todo el documento.
                if (document.sections.any { it.pageSetup.hyphenation }) element("w:autoHyphenation")
                if (document.sections.any { it.pageSetup.mirrorMargins }) element("w:mirrorMargins")
                if (document.sections.any { it.differentOddEven }) element("w:evenAndOddHeaders")
                element("w:compat") {
                    element(
                        "w:compatSetting",
                        "w:name" to "compatibilityMode",
                        "w:uri" to "http://schemas.microsoft.com/office/word",
                        "w:val" to 15,
                    )
                }
            }
            part("settings.xml", "settings", bytes)
            link("settings", "settings.xml")
        }

        private fun numbering() {
            val numbering = document.numbering
            val bytes = XmlWriter.document("w:numbering", *Namespaces) {
                for (abstract in numbering.abstracts.values) {
                    element("w:abstractNum", "w:abstractNumId" to abstract.id) {
                        element("w:multiLevelType", "w:val" to "hybridMultilevel")
                        abstract.levels.forEachIndexed { index, level ->
                            element("w:lvl", "w:ilvl" to index) {
                                element("w:start", "w:val" to level.start)
                                element("w:numFmt", "w:val" to Ooxml.NumberFormats.getValue(level.format))
                                element("w:lvlText", "w:val" to level.text)
                                element("w:lvlJc", "w:val" to "left")
                                element("w:pPr") {
                                    element("w:ind", "w:left" to level.indentStart, "w:hanging" to level.hanging)
                                }
                            }
                        }
                    }
                }
                for (instance in numbering.instances.values) {
                    element("w:num", "w:numId" to instance.numId) {
                        element("w:abstractNumId", "w:val" to instance.abstractId)
                        instance.startOverrides.forEach { (level, start) ->
                            element("w:lvlOverride", "w:ilvl" to level) {
                                element("w:startOverride", "w:val" to start)
                            }
                        }
                    }
                }
            }
            part("numbering.xml", "numbering", bytes)
            link("numbering", "numbering.xml")
        }

        private fun comments(ids: CommentIds) {
            var paragraphNumber = 0x10000000
            /** Identificador del último párrafo de cada comentario, su respuesta a quién y si está resuelto. */
            val extras = ArrayList<Triple<String, String?, Boolean>>()
            val bytes = XmlWriter.document(
                "w:comments",
                *Namespaces,
                "xmlns:w14" to "http://schemas.microsoft.com/office/word/2010/wordml",
                "xmlns:mc" to Compatibility,
                "mc:Ignorable" to "w14",
            ) {
                fun entry(id: Int, author: String, date: Long, text: String): String {
                    var last = ""
                    element("w:comment", "w:id" to id, "w:author" to author, "w:date" to Ooxml.date(date)) {
                        for (line in text.split('\n')) {
                            last = "%08X".format(++paragraphNumber)
                            element("w:p", "w14:paraId" to last) {
                                element("w:r") { textContent(this, line) }
                            }
                        }
                    }
                    return last
                }
                for ((id, all) in ids) {
                    val comment = document.comments.getValue(id)
                    val parent = entry(id, comment.author, comment.dateMillis, comment.text)
                    extras.add(Triple(parent, null, comment.resolved))
                    comment.replies.forEachIndexed { index, reply ->
                        val child = entry(all[index + 1], reply.author, reply.dateMillis, reply.text)
                        extras.add(Triple(child, parent, comment.resolved))
                    }
                }
            }
            part("comments.xml", "comments", bytes)
            link("comments", "comments.xml")
            val extended = XmlWriter.document(
                "w15:commentsEx",
                "xmlns:w15" to "http://schemas.microsoft.com/office/word/2012/wordml",
                "xmlns:mc" to Compatibility,
                "mc:Ignorable" to "w15",
            ) {
                for ((paragraph, parent, done) in extras) {
                    element(
                        "w15:commentEx",
                        "w15:paraId" to paragraph,
                        "w15:paraIdParent" to parent,
                        "w15:done" to if (done) 1 else 0,
                    )
                }
            }
            part("commentsExtended.xml", "commentsExtended", extended)
            link(CommentsExtendedType, "commentsExtended.xml")
        }

        /** Escribe un archivo de relaciones (`.rels`) con [list]. */
        private fun writeLinks(path: String, list: List<Link>) {
            val bytes = XmlWriter.document("Relationships", "xmlns" to "$Package/relationships") {
                list.forEach {
                    element(
                        "Relationship",
                        "Id" to it.id, "Type" to it.type, "Target" to it.target,
                        "TargetMode" to if (it.external) "External" else null,
                    )
                }
            }
            put(path, bytes)
        }

        private fun relationships(custom: Boolean) {
            val write = ::writeLinks
            write("word/_rels/document.xml.rels", links)
            write(
                "_rels/.rels",
                listOf(
                    Link("rId1", "$Office/officeDocument", "word/document.xml"),
                    Link("rId2", "$Package/relationships/metadata/core-properties", "docProps/core.xml"),
                ) + if (custom) listOf(Link("rId3", "$Office/custom-properties", "docProps/custom.xml")) else emptyList(),
            )
        }

        /** Word no tiene papel rayado ni cuadriculado de fondo: el estilo viaja en una propiedad propia. */
        private fun paperStyles(): Boolean = document.sections.any { it.pageSetup.paperStyle != PaperStyle.PLAIN }

        private fun customProperties() {
            val value = document.sections.joinToString(",") { it.pageSetup.paperStyle.name }
            val bytes = XmlWriter.document(
                "Properties",
                "xmlns" to "http://schemas.openxmlformats.org/officeDocument/2006/custom-properties",
                "xmlns:vt" to "http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes",
            ) {
                element(
                    "property",
                    "fmtid" to "{D5CDD505-2E9C-101B-9397-08002B2CF9AE}",
                    "pid" to 2,
                    "name" to PaperStyleProperty,
                ) {
                    element("vt:lpwstr") { text(value) }
                }
            }
            put("docProps/custom.xml", bytes)
        }

        private fun core() {
            val bytes = XmlWriter.document(
                "cp:coreProperties",
                "xmlns:cp" to "$Package/metadata/core-properties",
                "xmlns:dc" to "http://purl.org/dc/elements/1.1/",
            ) {
                element("dc:title") { text(title) }
            }
            put("docProps/core.xml", bytes)
        }

        private fun contentTypes(custom: Boolean) {
            val bytes = XmlWriter.document("Types", "xmlns" to "$Package/content-types") {
                fun default(extension: String, type: String) {
                    element("Default", "Extension" to extension, "ContentType" to type)
                }
                default("rels", "application/vnd.openxmlformats-package.relationships+xml")
                default("xml", "application/xml")
                imageExtensions.distinctBy { it.lowercase() }
                    .forEach { default(it, ImageTypes.getValue(it.lowercase())) }
                parts.forEach { (name, type) -> element("Override", "PartName" to name, "ContentType" to type) }
                element(
                    "Override",
                    "PartName" to "/docProps/core.xml",
                    "ContentType" to "application/vnd.openxmlformats-package.core-properties+xml",
                )
                if (custom) {
                    element(
                        "Override",
                        "PartName" to "/docProps/custom.xml",
                        "ContentType" to "application/vnd.openxmlformats-officedocument.custom-properties+xml",
                    )
                }
            }
            put("[Content_Types].xml", bytes)
        }
    }
}

/** Identificadores de relación de los encabezados y pies de una sección. */
private class SideReferences(
    val header: String?,
    val footer: String?,
    val firstHeader: String?,
    val firstFooter: String?,
    val evenHeader: String?,
    val evenFooter: String?,
)
