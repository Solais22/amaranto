package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapePoint
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.io.DocumentCodec
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PaperStyle
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.review.Comment
import com.amaranto.core.model.review.CommentReply
import com.amaranto.core.model.review.FormatChange
import com.amaranto.core.model.review.Revision
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.StyleType
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import com.amaranto.core.model.style.VerticalPosition
import com.amaranto.core.model.references.Bookmarks
import com.amaranto.core.model.references.Footnotes
import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RoundTripTest {

    private fun roundTrip(document: Document, media: Map<String, ByteArray> = emptyMap()): DocxImport =
        DocxReader.read(DocxWriter.write(document, media, "Prueba")).also {
            // Lo importado también tiene que sobrevivir al formato propio de Amaranto.
            assertEquals(it.document, DocumentCodec.decode(DocumentCodec.encode(it.document)))
        }

    /** Compara por partes para que un fallo diga qué se ha perdido. */
    private fun assertSame(expected: Document, actual: Document) {
        assertEquals(expected.styles.defaultCharFormat, actual.styles.defaultCharFormat)
        assertEquals(expected.styles.defaultParagraphProperties, actual.styles.defaultParagraphProperties)
        assertEquals(expected.styles.styles.keys, actual.styles.styles.keys)
        expected.styles.styles.forEach { (id, style) -> assertEquals(style, actual.styles[id]) }
        assertEquals(expected.numbering, actual.numbering)
        assertEquals(expected.comments, actual.comments)
        assertEquals(expected.sections.size, actual.sections.size)
        expected.sections.zip(actual.sections).forEachIndexed { index, (a, b) ->
            assertEquals(a.pageSetup, b.pageSetup, "hoja de la sección $index")
            assertEquals(a.header, b.header, "encabezado de la sección $index")
            assertEquals(a.footer, b.footer, "pie de la sección $index")
            assertEquals(a.differentFirstPage, b.differentFirstPage, "primera página de la sección $index")
            assertEquals(a.firstHeader, b.firstHeader, "encabezado de la primera página de la sección $index")
            assertEquals(a.firstFooter, b.firstFooter, "pie de la primera página de la sección $index")
            assertEquals(a.differentOddEven, b.differentOddEven, "pares e impares de la sección $index")
            assertEquals(a.evenHeader, b.evenHeader, "encabezado par de la sección $index")
            assertEquals(a.evenFooter, b.evenFooter, "pie par de la sección $index")
            a.blocks.zip(b.blocks).forEachIndexed { block, (x, y) ->
                assertEquals(x, y, "bloque $block de la sección $index")
            }
            assertEquals(a.blocks.size, b.blocks.size, "bloques de la sección $index")
        }
    }

    private fun text(value: String, format: CharFormat = CharFormat()) = Paragraph(listOf(Run(value, format)))

    @Test
    fun elEstiloDeFondoDeCadaSeccionVuelveDeWord() {
        val document = Document(
            listOf(
                Section(listOf(text("uno")), PageSetup(paperStyle = PaperStyle.GRID)),
                Section(listOf(text("dos")), PageSetup()),
                Section(listOf(text("tres")), PageSetup(paperStyle = PaperStyle.MILLIMETER)),
            ),
        )
        val result = roundTrip(document)
        assertEquals(
            listOf(PaperStyle.GRID, PaperStyle.PLAIN, PaperStyle.MILLIMETER),
            result.document.sections.map { it.pageSetup.paperStyle },
        )
        // Un documento sin fondo no lleva la propiedad personalizada.
        val plain = DocxWriter.write(Document(listOf(Section(listOf(text("a"))))), emptyMap(), "x")
        assertTrue(java.util.zip.ZipInputStream(plain.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.none { it.name == "docProps/custom.xml" }
        })
    }

    @Test
    fun lasEtiquetasYLosSobresCombinadosSobrevivenAlFormato() {
        val data = com.amaranto.core.model.merge.Csv.parse("n,c\nAna,Morelia\nLuis,Mérida\nEva,Puebla\n")
        val template = Document(listOf(Section(listOf(text("«n»"), text("«c»")))))
        val labels = com.amaranto.core.model.merge.MailMerge.create(
            template,
            data,
            com.amaranto.core.model.merge.MergeJob.LabelSheets(
                com.amaranto.core.model.merge.LabelLayout("t", 2, 2),
                com.amaranto.core.model.page.PageSize.A4,
                skip = 1,
            ),
        )
        val back = roundTrip(labels).document
        assertEquals(labels.plainText(), back.plainText())
        assertEquals(labels.sections.single().pageSetup.margins, back.sections.single().pageSetup.margins)

        val envelopes = com.amaranto.core.model.merge.MailMerge.create(
            template,
            data,
            com.amaranto.core.model.merge.MergeJob.Envelopes(com.amaranto.core.model.merge.EnvelopeSize.DL, "Yo\nAquí"),
        )
        val returned = roundTrip(envelopes).document.sections.single().pageSetup
        assertEquals(com.amaranto.core.model.page.Orientation.LANDSCAPE, returned.orientation)
        assertEquals(12472, returned.width)
        assertEquals(envelopes.plainText(), roundTrip(envelopes).document.plainText())
    }

    @Test
    fun lasEntradasDelIndiceConservanSuEnlaceInternoAlVolver() {
        val titulo = RunAnnotations(bookmark = "_Toc1")
        val entrada = RunAnnotations(link = "#_Toc1")
        val document = Document(
            listOf(
                Section(
                    listOf(
                        Paragraph(listOf(Run("Intro", annotations = entrada))),
                        Paragraph(listOf(Run("Intro", annotations = titulo))),
                    ),
                ),
            ),
        )
        val result = roundTrip(document)
        assertEquals("#_Toc1", (result.document.block(0) as Paragraph).runs.single().annotations.link)
        assertEquals(1, com.amaranto.core.model.references.Bookmarks.find(result.document, "_Toc1")?.blockIndex)
        // Los marcadores ocultos no aparecen en la lista de la persona.
        assertTrue(Bookmarks.list(result.document).isEmpty())
    }

    @Test
    fun lasNotasAlPieYLosMarcadoresVuelvenIgual() {
        val mark = CharFormat(verticalPosition = VerticalPosition.SUPERSCRIPT)
        val bookmarked = RunAnnotations(bookmark = "Mi marcador")
        val document = Document(
            listOf(
                Paragraph(
                    listOf(
                        Run("Texto "),
                        Run("1", mark, field = FieldType.FOOTNOTE, note = "Primera nota"),
                        Run(" y más", annotations = bookmarked),
                        Run(" cierre", annotations = bookmarked, format = CharFormat(bold = true)),
                        Run(" fin"),
                    ),
                ),
                Paragraph(listOf(Run("Otro"), Run("2", mark, field = FieldType.FOOTNOTE, note = "Segunda & <nota>"))),
            ).let { listOf(Section(it)) },
        )
        val result = roundTrip(document)
        assertEquals(listOf("Primera nota", "Segunda & <nota>"), Footnotes.list(result.document).map { it.text })
        // Word solo admite letras, cifras y guion bajo en el nombre.
        assertEquals(listOf("Mi_marcador"), Bookmarks.list(result.document).map { it.name })
        assertEquals(com.amaranto.core.model.position.DocPosition(0, 7), Bookmarks.list(result.document).single().position)
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun elTotalDePaginasYLaFechaDelPieVuelvenIgual() {
        val footer = HeaderFooter(
            listOf(
                Paragraph(listOf(Run("Página "), Run("1", field = FieldType.PAGE_NUMBER), Run(" de "), Run("1", field = FieldType.TOTAL_PAGES))),
                Paragraph(listOf(Run("1", field = FieldType.TODAY).copy(text = "1"))),
            ),
        )
        val document = Document(listOf(Section(listOf(text("cuerpo")), footer = footer)))
        val result = roundTrip(document)
        val back = result.document.sections.single().footer!!.paragraphs
        assertEquals(listOf(FieldType.PAGE_NUMBER, FieldType.TOTAL_PAGES), back[0].runs.mapNotNull { it.field })
        assertEquals(listOf(FieldType.TODAY), back[1].runs.mapNotNull { it.field })
        assertTrue(result.losses.isEmpty())
    }

    @Test
    fun elMargenInternoYLaDescripcionDeUnaTablaVuelvenIgual() {
        val table = com.amaranto.core.model.block.Table(
            listOf(3000),
            listOf(com.amaranto.core.model.block.TableRow(listOf(com.amaranto.core.model.block.TableCell()))),
            altText = "Ventas & gastos",
            cellMargin = 216,
        )
        val result = roundTrip(Document(listOf(Section(listOf(table, text("fin"))))))
        val back = result.document.block(0) as com.amaranto.core.model.block.Table
        assertEquals("Ventas & gastos", back.altText)
        assertEquals(216, back.cellMargin)
    }

    @Test
    fun elGrupoDeUnaImagenSueltaVuelveIgual() {
        val image = com.amaranto.core.model.block.Image(
            "m", 2000, 1000, wrap = com.amaranto.core.model.block.TextWrap.IN_FRONT, group = 3,
        )
        val result = roundTrip(
            Document(listOf(Section(listOf(image, text("fin"))))),
            mapOf("m" to byteArrayOf(1, 2, 3)),
        )
        val back = result.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>().single()
        assertEquals(3, back.group)
    }

    @Test
    fun unaFotoRedondaSigueRedondaAlGuardarYAbrir() {
        val foto = com.amaranto.core.model.block.Image("m", 2000, 2000, oval = true)
        val result = roundTrip(
            Document(listOf(Section(listOf(foto, text("fin"))))),
            mapOf("m" to byteArrayOf(1, 2, 3)),
        )
        val back = result.document.blocks.filterIsInstance<com.amaranto.core.model.block.Image>().single()
        assertTrue(back.oval)
    }

    @Test
    fun documentoVacio() {
        val result = roundTrip(Document())
        assertSame(Document(), result.document)
        assertTrue(result.losses.isEmpty())
        assertTrue(result.media.isEmpty())
    }

    @Test
    fun formatoDeTextoYParrafo() {
        val everything = CharFormat(
            bold = true, italic = true, underline = true, strikethrough = true,
            verticalPosition = VerticalPosition.SUPERSCRIPT, fontFamily = "Arial",
            fontSizeHalfPoints = 31, color = 0xFF123456.toInt(), highlight = 0xFFFFFF00.toInt(),
        )
        val off = CharFormat(
            bold = false, italic = false, underline = false, strikethrough = false,
            verticalPosition = VerticalPosition.BASELINE,
        )
        val document = Document(
            sections = listOf(
                Section(
                    blocks = listOf(
                        Paragraph(
                            runs = listOf(
                                Run("Todo ", everything),
                                Run("nada ", off),
                                Run("otro color ", CharFormat(highlight = 0xFFABCDEF.toInt())),
                                Run("x", CharFormat(verticalPosition = VerticalPosition.SUBSCRIPT)),
                                Run("\ttabulador\ny salto <&> \"comillas\" 😀 ñandú  "),
                            ),
                            properties = ParagraphProperties(
                                alignment = Alignment.JUSTIFY, indentStart = 720, indentEnd = 360,
                                firstLineIndent = -360, lineSpacing = 360, spaceBefore = 120, spaceAfter = 0,
                                outlineLevel = 2,
                            ),
                            markFormat = CharFormat(bold = true, fontSizeHalfPoints = 40),
                        ),
                        Paragraph(styleId = "Title", properties = ParagraphProperties(alignment = Alignment.CENTER)),
                        Paragraph(
                            listOf(Run("Encabezado")),
                            styleId = "Heading2",
                            properties = ParagraphProperties(alignment = Alignment.END, firstLineIndent = 240),
                        ),
                        Paragraph(),
                        PageBreak,
                        PageBreak,
                        text("Fin"),
                    ),
                ),
            ),
        )
        assertSame(document, roundTrip(document).document)
    }

    @Test
    fun estilosPropiosYListas() {
        val (first, bullets) = Numbering().addList(ListKind.BULLET)
        val (second, ordered) = first.addList(ListKind.LOWER_LETTER)
        val (numbering, restarted) = second.restart(ordered, 0, 4)
        val styles = StyleSheet.builtIn()
            .put(Style("Cita", "Mi cita", basedOn = "Normal", nextStyleId = "Normal", charFormat = CharFormat(italic = true)))
            .put(Style("Fuerte", "Fuerte", StyleType.CHARACTER, charFormat = CharFormat(bold = true, highlight = 0xFF00FF00.toInt())))
        fun item(value: String, numId: Int, level: Int = 0) =
            Paragraph(listOf(Run(value)), properties = ParagraphProperties(numbering = NumberingRef(numId, level)))
        val document = Document(
            sections = listOf(
                Section(
                    blocks = listOf(
                        item("uno", bullets),
                        item("dos", bullets, 1),
                        item("a", ordered),
                        item("d", restarted),
                        Paragraph(listOf(Run("cita "), Run("fuerte", styleId = "Fuerte")), styleId = "Cita"),
                    ),
                ),
            ),
            styles = styles,
            numbering = numbering,
        )
        assertSame(document, roundTrip(document).document)
    }

    @Test
    fun encabezadosDeLaPrimeraPaginaYDePaginasPares() {
        fun side(value: String) = HeaderFooter(listOf(Paragraph(listOf(Run(value)))))
        val section = Section(
            listOf(text("uno")),
            PageSetup(),
            header = side("Impar"),
            footer = side("Pie impar"),
            differentFirstPage = true,
            firstHeader = side("Portada"),
            differentOddEven = true,
            evenHeader = side("Par"),
            evenFooter = side("Pie par"),
        )
        val document = Document(sections = listOf(section))
        assertSame(document, roundTrip(document).document)
    }

    @Test
    fun marcoFondoYMayusculasDeParrafo() {
        val border = com.amaranto.core.model.block.Border(com.amaranto.core.model.block.BorderStyle.DOUBLE, 6, 0xFFC00000.toInt())
        val paragraph = Paragraph(
            listOf(Run("Aviso", com.amaranto.core.model.style.CharFormat(allCaps = true))),
            properties = com.amaranto.core.model.style.ParagraphProperties(shading = 0xFFFFF2CC.toInt(), border = border),
        )
        val back = roundTrip(Document(sections = listOf(Section(blocks = listOf(paragraph))))).document.block(0) as Paragraph
        assertEquals(border, back.properties.border)
        assertEquals(0xFFFFF2CC.toInt(), back.properties.shading)
        assertEquals(true, back.runs.first().format.allCaps)
    }

    @Test
    fun tablaConTextoAlrededor() {
        val table = Table(
            listOf(3000),
            listOf(TableRow(listOf(TableCell(listOf(text("A")))))),
            alignment = TableAlignment.END,
            wrapAround = true,
        )
        val back = roundTrip(Document(sections = listOf(Section(blocks = listOf(table, Paragraph()))))).document.block(0) as Table
        assertEquals(true, back.wrapAround)
        assertEquals(TableAlignment.END, back.alignment)
    }

    @Test
    fun tablas() {
        val thick = Border(BorderStyle.DOUBLE, 12, 0xFFFF0000.toInt())
        val table = Table(
            columnWidths = listOf(2000, 3000, 4000),
            rows = listOf(
                TableRow(
                    listOf(
                        TableCell(listOf(text("A")), verticalMerge = VerticalMerge.RESTART, shading = 0xFFEEEEEE.toInt(), verticalAlign = VerticalAlign.CENTER),
                        TableCell(listOf(text("B"), text("B2"), Paragraph()), gridSpan = 2),
                    ),
                    isHeader = true,
                    minHeight = 600,
                ),
                TableRow(
                    listOf(
                        TableCell(verticalMerge = VerticalMerge.CONTINUE),
                        TableCell(borders = CellBorders.all(thick), verticalAlign = VerticalAlign.BOTTOM),
                        TableCell(borders = CellBorders.all(Border(BorderStyle.NONE, 4, null))),
                    ),
                ),
                TableRow(listOf(TableCell(borders = CellBorders(top = Border(BorderStyle.DASHED))), TableCell(), TableCell())),
            ),
            alignment = TableAlignment.CENTER,
        )
        // Una tabla al principio, dos seguidas, una al final de una sección y otra al final.
        val document = Document(
            sections = listOf(
                Section(listOf(table, table, text("entre"), table)),
                Section(listOf(text("otra"), Paragraph(), table)),
                Section(listOf(table, Paragraph())),
                Section(listOf(table)),
            ),
        )
        assertSame(document, roundTrip(document).document)
    }

    @Test
    fun losAdornosDeUnEncabezadoVuelvenIgualQueSalieron() {
        val outline = ShapeOutline.encode(
            listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 0.5f), ShapePoint(0f, 1f))),
        )
        fun shape(spec: ShapeSpec, x: Int, y: Int, w: Int, h: Int, rotation: Int = 0, layer: Int = 0) = Image(
            mediaId = ShapeOutline.MediaId, width = w, height = h, wrap = TextWrap.BEHIND, shape = spec,
            offsetX = x, offsetY = y, fromPageTop = true, rotationDegrees = rotation, layer = layer,
        )
        val tab = shape(ShapeSpec(ShapeOutline.Kind, 0xFF000000.toInt(), 0xFF111111.toInt(), 0, outline = outline), 0, 600, 3000, 1200, layer = 1)
        val frame = shape(ShapeSpec("FRAME", 0xFFE3AB47.toInt(), 0xFFE3AB47.toInt(), 0, adjust = 0.026f), 111, 77, 11000, 15000)
        val turned = shape(ShapeSpec("OVAL", 0xFF336699.toInt(), 0xFF336699.toInt(), 0), 2000, 3000, 1000, 2000, rotation = 90, layer = 2)
        val header = HeaderFooter(listOf(Paragraph(listOf(Run("Informe")))), listOf(frame, tab, turned))
        val document = Document(listOf(Section(listOf(text("cuerpo")), PageSetup(PageSize(12000, 16000)), header)))
        val back = roundTrip(document).document.sections.single().header
        val shapes = assertNotNull(back).shapes
        assertEquals(3, shapes.size)
        assertEquals("Informe", back.paragraphs.single().text)
        val byKind = shapes.associateBy { it.shape?.kind }
        val readTab = assertNotNull(byKind[ShapeOutline.Kind])
        assertEquals(3000 to 1200, readTab.width to readTab.height)
        assertEquals(0 to 600, readTab.offsetX to readTab.offsetY)
        assertEquals(0xFF111111.toInt(), readTab.shape?.fill)
        assertNotNull(readTab.shape?.outline)
        val readFrame = assertNotNull(byKind["FRAME"])
        assertEquals(111 to 77, readFrame.offsetX to readFrame.offsetY)
        assertEquals(0.026f, readFrame.shape?.adjust ?: 0f, 0.0005f)
        val readOval = assertNotNull(byKind["OVAL"])
        assertEquals(90, readOval.rotationDegrees)
        assertEquals(2000 to 3000, readOval.offsetX to readOval.offsetY)
        assertTrue(shapes.all { it.fromPageTop && it.wrap == TextWrap.BEHIND })
    }

    @Test
    fun `el texto de una forma del encabezado vuelve a leerse como rotulo`() {
        val outline = assertNotNull(ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f)))))
        val spec = ShapeSpec(ShapeOutline.Kind, 0xFF000000.toInt(), 0xFFE3AB47.toInt(), 0, label = "Informe anual", labelColor = 0xFF224466.toInt(), outline = outline)
        val box = Image(
            mediaId = ShapeOutline.MediaId, width = 4000, height = 600, wrap = TextWrap.IN_FRONT, shape = spec,
            offsetX = 900, offsetY = 500, fromPageTop = true,
        )
        val document = Document(listOf(Section(listOf(text("cuerpo")), PageSetup(PageSize(12000, 16000)), HeaderFooter(emptyList(), listOf(box)))))
        val back = assertNotNull(roundTrip(document).document.sections.single().header)
        val read = back.shapes.single()
        assertEquals("Informe anual", read.shape?.label)
        assertEquals(0xFF224466.toInt(), read.shape?.labelColor)
        assertEquals(900 to 500, read.offsetX to read.offsetY)
    }

    @Test
    fun unLogotipoDelEncabezadoVuelveConSuImagen() {
        val logo = Image("logo.png", 3000, 1500, wrap = TextWrap.BEHIND, offsetX = 900, offsetY = 400, fromPageTop = true, oval = true, rotationDegrees = 0)
        val header = HeaderFooter(emptyList(), listOf(logo))
        val document = Document(listOf(Section(listOf(text("cuerpo")), PageSetup(PageSize(12000, 16000)), header)))
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        val back = roundTrip(document, mapOf("logo.png" to bytes))
        val shape = assertNotNull(back.document.sections.single().header).shapes.single()
        assertEquals(3000 to 1500, shape.width to shape.height)
        assertEquals(900 to 400, shape.offsetX to shape.offsetY)
        assertTrue(shape.oval && shape.fromPageTop)
        assertTrue(bytes.contentEquals(back.media.getValue(shape.mediaId)))
    }

    @Test
    fun unaRayaOUnFondoLibreDelCuerpoVuelvenAlGuardar() {
        val outline = ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f))))!!
        val color = 0xFFC0504D.toInt()
        val bar = Image(
            ShapeOutline.MediaId, 9000, 60, wrap = TextWrap.BEHIND, offsetY = 80,
            shape = ShapeSpec(ShapeOutline.Kind, color, color, 0, outline = outline),
        )
        val back = roundTrip(Document(listOf(Section(listOf(text("a"), bar, text("b")), PageSetup(PageSize(12000, 16000))))))
        val shape = back.document.blocks.filterIsInstance<Image>().single()
        assertEquals(9000 to 60, shape.width to shape.height)
        assertEquals(80, shape.offsetY)
        assertEquals(color, shape.shape?.fill)
        assertTrue(back.losses.isEmpty())
    }

    @Test
    fun elRotuloDeUnaFormaLibreVuelve() {
        val outline = ShapeOutline.encode(listOf(listOf(ShapePoint(0f, 0f), ShapePoint(1f, 0f), ShapePoint(1f, 1f), ShapePoint(0f, 1f))))!!
        val pill = Image(
            ShapeOutline.MediaId, 3000, 900, wrap = TextWrap.BEHIND,
            shape = ShapeSpec(ShapeOutline.Kind, 0xFF000000.toInt(), 0xFFFFF2D5.toInt(), 0, label = "Abrahán", labelColor = 0xFF4A340F.toInt(), outline = outline),
        )
        val back = roundTrip(Document(listOf(Section(listOf(text("a"), pill), PageSetup(PageSize(12000, 16000))))))
        val shape = back.document.blocks.filterIsInstance<Image>().single()
        assertEquals("Abrahán", shape.shape?.label)
        assertEquals(0xFF4A340F.toInt(), shape.shape?.labelColor)
    }

    @Test
    fun unSaltoDeSeccionContinuoVuelve() {
        val setup = PageSetup(PageSize(12000, 16000))
        val back = roundTrip(Document(listOf(Section(listOf(text("a")), setup), Section(listOf(text("b")), setup, continuous = true))))
        assertEquals(listOf(false, true), back.document.sections.map { it.continuous })
    }

    @Test
    fun elInterlineadoExactoVuelve() {
        val p = Paragraph(listOf(Run("a")), properties = ParagraphProperties(lineExact = 300))
        val back = roundTrip(Document(listOf(Section(listOf(p), PageSetup(PageSize(12000, 16000))))))
        assertEquals(300, (back.document.blocks.single() as Paragraph).properties.lineExact)
        assertTrue(back.losses.isEmpty())
    }

    @Test
    fun seccionesEncabezadosYColor() {
        val color = 0xFFFFF8E1.toInt()
        val header = HeaderFooter(listOf(Paragraph(listOf(Run("Informe")), properties = ParagraphProperties(alignment = Alignment.END))))
        val footer = HeaderFooter(
            listOf(
                Paragraph(listOf(Run("Página "), Run("1", CharFormat(bold = true), field = FieldType.PAGE_NUMBER))),
            ),
        )
        val landscape = PageSetup(PageSize.A4, Orientation.LANDSCAPE, Margins(720, 800, 900, 1000), color)
        val document = Document(
            sections = listOf(
                Section(listOf(text("uno")), PageSetup(color = color), header, footer),
                // Sin encabezado aunque la anterior lo tenga.
                Section(listOf(text("dos"), PageBreak), landscape, null, footer),
                Section(listOf(text("tres")), PageSetup(color = color), header, null),
                Section(listOf(Paragraph()), PageSetup(color = color)),
            ),
        )
        assertSame(document, roundTrip(document).document)
    }

    @Test
    fun imagenes() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 9, 9)
        val blocks = buildList {
            add(Image("foto.png", 2880, 2160, altText = "Una foto <bonita>"))
            add(Image("otra.jpg", 1440, 720, rotationDegrees = 90, crop = Crop(0.1f, 0.2f, 0.3f, 0.25f)))
            TextWrap.entries.forEach { add(Image("foto.png", 1000, 1000, wrap = it)) }
            add(Image("foto.png", 1000, 600, brightness = 30, contrast = -20, tone = ImageTone.GRAYSCALE))
            add(Image("foto.png", 900, 500, wrap = TextWrap.BEHIND, offsetX = 1200, offsetY = -400))
            add(Image("foto.png", 1000, 600, align = Alignment.CENTER))
            add(Image("otra.jpg", 1000, 600, align = Alignment.END))
            add(Table(listOf(4000), listOf(TableRow(listOf(TableCell(listOf(Image("otra.jpg", 600, 600))))))))
            add(text("fin"))
            add(Image("foto.png", 500, 500))
        }
        val document = Document(sections = listOf(Section(blocks), Section(listOf(text("x")))))
        val result = roundTrip(document, mapOf("foto.png" to png, "otra.jpg" to jpg))
        assertSame(document, result.document)
        assertEquals(setOf("foto.png", "otra.jpg"), result.media.keys)
        assertContentEquals(png, result.media["foto.png"])
        assertContentEquals(jpg, result.media["otra.jpg"])
    }

    @Test
    fun cambiosControladosYComentarios() {
        val ana = Revision(1, "Ana", 1_700_000_000_000)
        val luis = Revision(2, "Luis & Co", 1_700_000_100_000)
        fun commented(value: String, vararg ids: Int) =
            Run(value, annotations = RunAnnotations(commentIds = ids.toSet()))
        val document = Document(
            sections = listOf(
                Section(
                    listOf(
                        Paragraph(
                            listOf(
                                Run("nuevo ", annotations = RunAnnotations(insertion = ana)),
                                Run("viejo\ty\nmás ", annotations = RunAnnotations(deletion = luis)),
                                Run("ambos ", annotations = RunAnnotations(insertion = ana, deletion = luis)),
                                Run("negrita", CharFormat(bold = true), annotations = RunAnnotations(formatChange = FormatChange(luis, CharFormat(italic = true)))),
                                Run("3", annotations = RunAnnotations(insertion = ana), field = FieldType.PAGE_NUMBER).copy(text = "1"),
                            ),
                            markInsertion = ana,
                        ),
                        Paragraph(listOf(Run("antes "), commented("empieza", 1)), markDeletion = luis),
                        Paragraph(listOf(commented("sigue ", 1), commented("los dos", 1, 2), commented(" solo dos", 2))),
                        Table(listOf(5000), listOf(TableRow(listOf(TableCell(listOf(Paragraph(listOf(commented("en tabla", 3))))))))),
                        text("fin"),
                    ),
                ),
            ),
            comments = mapOf(
                1 to Comment(1, "Ana", 1_700_000_000_000, "Primera línea\nSegunda", listOf(CommentReply("Luis", 1_700_000_200_000, "De acuerdo"))),
                2 to Comment(2, "Luis", 1_700_000_300_000, "Otro", resolved = true),
                3 to Comment(3, "Eva", 0, "En la tabla"),
            ),
        )
        assertSame(document, roundTrip(document).document)
    }

    @Test
    fun caracteresQueXmlNoAdmiteSeDescartan() {
        val result = roundTrip(Document(listOf(Section(listOf(text("a\u0000b\u0001c\uD800d"))))))
        assertEquals("abcd", result.document.plainText())
    }

    @Test
    fun unaImagenSinDatosDejaSuDescripcion() {
        val result = roundTrip(Document(listOf(Section(listOf(Image("falta.png", 100, 100, altText = "Mapa"))))))
        assertEquals("[Imagen: Mapa]", result.document.plainText())
    }

    @Test
    fun unaFormaLibreImportadaNoDejaTextoAlGuardarComoWord() {
        val shape = com.amaranto.core.model.block.ShapeSpec(
            "CUSTOM", 0, 0xFFF05535.toInt(), 0, outline = "0.000,0.000 1.000,0.000 0.500,1.000",
        )
        val free = Image("forma-libre", 1000, 500, shape = shape, wrap = com.amaranto.core.model.block.TextWrap.BEHIND)
        val result = roundTrip(Document(listOf(Section(listOf(free, text("hola"))))))
        assertEquals("hola", result.document.plainText().trim())
    }

    @Test
    fun losEnlacesConservanSuDestino() {
        val web = RunAnnotations(link = "https://ejemplo.com/a?b=1&c=2")
        val correo = RunAnnotations(link = "mailto:ana@ejemplo.com")
        val document = Document(
            listOf(
                Section(
                    listOf(
                        Paragraph(
                            listOf(
                                Run("Visita "), Run("la web", annotations = web), Run(" o escribe a "),
                                Run("Ana", CharFormat(bold = true), annotations = correo), Run(" y "),
                                Run("otra vez", annotations = web),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val result = roundTrip(document)
        val runs = (result.document.blocks[0] as Paragraph).runs
        assertEquals(
            listOf(null, web.link, null, correo.link, null, web.link),
            runs.map { it.annotations.link },
        )
        assertEquals("Visita la web o escribe a Ana y otra vez", (result.document.blocks[0] as Paragraph).text)
        assertTrue(result.losses.none { "enlaces" in it.lowercase() }, "ya no se pierde el destino")
        // Se escribe una sola relación por dirección.
        val rels = String(java.util.zip.ZipInputStream(DocxWriter.write(document, emptyMap(), "Prueba").inputStream()).let { zip ->
            generateSequence { zip.nextEntry }.first { it.name == "word/_rels/document.xml.rels" }.let { zip.readBytes() }
        })
        assertEquals(1, Regex("ejemplo.com/a").findAll(rels).count())
        assertTrue("TargetMode=\"External\"" in rels)
    }

    @Test
    fun lasColumnasDeLaSeccionSeConservan() {
        val setup = PageSetup(columns = 2, columnGap = 500)
        val document = Document(listOf(Section(listOf(Paragraph(listOf(Run("Texto")))), setup)))
        val result = roundTrip(document)
        assertEquals(2, result.document.sections[0].pageSetup.columns)
        assertEquals(500, result.document.sections[0].pageSetup.columnGap)
    }

    @Test
    fun laAlineacionVerticalDeLaHojaSeConserva() {
        for (align in com.amaranto.core.model.block.VerticalAlign.entries) {
            val result = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup(verticalAlign = align)))))
            assertEquals(align, result.document.sections[0].pageSetup.verticalAlign)
        }
    }

    @Test
    fun laLetraCapitalSeConserva() {
        val parrafo = Paragraph(listOf(Run("Había una vez")), properties = ParagraphProperties(dropCap = 3))
        val result = roundTrip(Document(listOf(Section(listOf(parrafo, Paragraph(listOf(Run("Otro")))))))) 
        val blocks = result.document.sections[0].blocks
        assertEquals(2, blocks.size)
        val first = blocks[0] as Paragraph
        assertEquals("Había una vez", first.runs.joinToString("") { it.text })
        assertEquals(3, first.properties.dropCap)
        assertEquals(null, (blocks[1] as Paragraph).properties.dropCap)
    }

    @Test
    fun lasVersalitasYElEspaciadoSeConservan() {
        val format = CharFormat(smallCaps = true, letterSpacing = 20)
        val result = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("Hola", format))))))))
        val run = (result.document.sections[0].blocks[0] as Paragraph).runs[0]
        assertEquals(true, run.format.smallCaps)
        assertEquals(20, run.format.letterSpacing)
        assertTrue(result.losses.none { it.startsWith("Formato") })
    }

    @Test
    fun laMarcaDeAguaSeConserva() {
        val con = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup(watermark = "BORRADOR")))))
        assertEquals("BORRADOR", con.document.sections[0].pageSetup.watermark)
        // La forma no cuenta como encabezado con contenido ni como pérdida.
        assertEquals(null, con.document.sections[0].header)
        assertTrue(con.losses.none { it.startsWith("Formas") })
        val sin = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup()))))
        assertEquals(null, sin.document.sections[0].pageSetup.watermark)
    }

    @Test
    fun losGuionesAutomaticosSeConservan() {
        val on = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup(hyphenation = true)))))
        assertTrue(on.document.sections[0].pageSetup.hyphenation)
        val off = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup()))))
        assertFalse(off.document.sections[0].pageSetup.hyphenation)
    }

    @Test
    fun losNumerosDeLineaSeConservan() {
        val on = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup(lineNumbers = true)))))
        assertTrue(on.document.sections[0].pageSetup.lineNumbers)
        val off = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("T")))), PageSetup()))))
        assertFalse(off.document.sections[0].pageSetup.lineNumbers)
    }

    @Test
    fun elBordeDePaginaSeConserva() {
        val border = com.amaranto.core.model.block.Border(com.amaranto.core.model.block.BorderStyle.SINGLE, 12, 0xFF112233.toInt())
        val document = Document(listOf(Section(listOf(Paragraph(listOf(Run("Texto")))), PageSetup(pageBorder = border))))
        assertEquals(border, roundTrip(document).document.sections[0].pageSetup.pageBorder)
        val without = roundTrip(Document(listOf(Section(listOf(Paragraph(listOf(Run("Texto")))), PageSetup()))))
        assertEquals(null, without.document.sections[0].pageSetup.pageBorder)
    }

    @Test
    fun losTabuladoresPersonalizadosSeConservan() {
        val stops = listOf(
            TabStop(2880),
            TabStop(5760, TabAlign.CENTER, TabLeader.LINE),
            TabStop(9000, TabAlign.RIGHT, TabLeader.DOTS),
        )
        val document = Document(
            listOf(Section(listOf(Paragraph(listOf(Run("Total\t12\t34")), properties = ParagraphProperties(tabStops = stops))))),
        )
        val result = roundTrip(document)
        val paragraph = result.document.blocks[0] as Paragraph
        assertEquals(stops, paragraph.properties.tabStops)
        assertEquals("Total\t12\t34", paragraph.text)
    }
}
