package com.amaranto.core.layout

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.HeaderFooter
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.style.ParagraphProperties
import com.amaranto.core.model.style.StyleSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LayoutEngineTest {

    @Test
    fun `con tope de paginas solo se maqueta el principio y se avisa`() {
        val document = documentOf(*Array(40) { p("a$it") })
        val full = layoutOf(document)
        val partial = LayoutEngine(MonoMeasurer).layout(document, maxPages = 3)
        assertTrue(full.complete)
        assertTrue(!partial.complete)
        assertEquals(3, partial.pages.size)
        assertTrue(full.pages.size > 3)
        // Las páginas que hay son idénticas a las del reparto completo.
        for (page in 0 until 3) assertEquals(full.bodyText(page), partial.bodyText(page))
    }

    @Test
    fun `un documento que cabe en el tope se maqueta entero`() {
        val document = documentOf(p("uno"), p("dos"))
        val layout = LayoutEngine(MonoMeasurer).layout(document, maxPages = 5)
        assertTrue(layout.complete)
        assertEquals(1, layout.pages.size)
    }

    @Test
    fun `un tope no deja huella y la pasada siguiente reparte todo`() {
        val document = documentOf(*Array(40) { p("a$it") })
        val engine = LayoutEngine(MonoMeasurer)
        engine.layout(document, maxPages = 2)
        val full = engine.layout(document)
        assertTrue(full.complete)
        assertEquals(layoutOf(document).pages.size, full.pages.size)
    }

    @Test
    fun `una tabla enorme se corta a mitad de filas cuando llega al tope`() {
        val rows = List(200) { row -> TableRow(listOf(TableCell(listOf(p("fila $row"))))) }
        val document = documentOf(Table(listOf(2000), rows))
        val partial = LayoutEngine(MonoMeasurer).layout(document, maxPages = 2)
        assertTrue(!partial.complete)
        assertEquals(2, partial.pages.size)
    }

    @Test
    fun `un documento vacio tiene una pagina con una linea`() {
        val layout = layoutOf(documentOf(p("")))
        assertEquals(1, layout.pages.size)
        val fragment = layout.pages[0].fragments.single() as TextFragment
        assertEquals(1, fragment.measured.lines.size)
        assertEquals(40f, fragment.x)
        assertEquals(40f, fragment.bounds.top)
    }

    @Test
    fun `un parrafo largo se reparte entre paginas por lineas`() {
        // Tres líneas de 20 caracteres en páginas de dos líneas.
        val text = "a".repeat(19) + " " + "b".repeat(19) + " " + "c".repeat(5)
        val layout = layoutOf(documentOf(p(text)))
        assertEquals(2, layout.pages.size)
        val first = layout.pages[0].fragments.single() as TextFragment
        val second = layout.pages[1].fragments.single() as TextFragment
        assertEquals(0 to 1, first.firstLine to first.lastLine)
        assertEquals(2 to 2, second.firstLine to second.lastLine)
        assertTrue(first.isStart && !first.isEnd && second.isEnd)
        // La parte que continúa se dibuja desde el margen superior de su página.
        assertEquals(40f, second.lineTop(2))
    }

    @Test
    fun `el espacio entre parrafos no se aplica al principio de la pagina`() {
        val spaced = ParagraphProperties(spaceBefore = 100)
        val layout = layoutOf(documentOf(p("uno", spaced), p("dos", spaced)))
        val fragments = layout.pages[0].fragments
        assertEquals(40f, fragments[0].bounds.top)
        assertEquals(40f + 40f + 20f, fragments[1].bounds.top)
    }

    @Test
    fun `el salto de pagina manda lo siguiente a otra hoja`() {
        val layout = layoutOf(documentOf(p("uno"), PageBreak, p("dos")))
        assertEquals(2, layout.pages.size)
        assertTrue(layout.pages[0].fragments.last() is BreakFragment)
        assertEquals(listOf("dos"), layout.bodyText(1))
    }

    @Test
    fun `cada seccion empieza en una pagina nueva`() {
        val document = Document(
            listOf(Section(listOf(p("uno")), smallPage), Section(listOf(p("dos")), smallPage)),
            plainStyles,
        )
        val layout = layoutOf(document)
        assertEquals(2, layout.pages.size)
        assertEquals(listOf("dos"), layout.bodyText(1))
    }

    @Test
    fun `las sangrias mueven y estrechan el parrafo`() {
        val properties = ParagraphProperties(indentStart = 500, indentEnd = 500, firstLineIndent = -200)
        val layout = layoutOf(documentOf(p("hola", properties)))
        val fragment = layout.pages[0].fragments.single() as TextFragment
        // Margen 40 + sangría 100 - francesa 40.
        assertEquals(100f, fragment.x)
        // 400 - 100 de la derecha - 60 a la izquierda.
        assertEquals(240f, fragment.bounds.width)
        assertEquals(0f, fragment.measured.caretX(0, 0))
    }

    @Test
    fun `las listas dibujan su numero en la sangria francesa`() {
        val (numbering, numId) = Numbering().addList(ListKind.DECIMAL)
        val item = ParagraphProperties(numbering = NumberingRef(numId))
        val document = documentOf(p("uno", item), p("dos", item)).copy(numbering = numbering)
        val layout = layoutOf(document)
        val fragments = layout.pages.flatMap { it.fragments }.filterIsInstance<TextFragment>()
        val labels = fragments.filter { it.role == TextRole.LIST_LABEL }
        assertEquals(listOf("1.", "2."), labels.map { it.text })
        val body = fragments.first { it.role == TextRole.BODY }
        // 720 twips de sangría = 144 unidades; la etiqueta queda 72 a la izquierda.
        assertEquals(40f + 144f, body.x)
        assertEquals(body.x - 72f, labels.first().x)
        assertEquals(body.lineTop(0), labels.first().lineTop(0))
    }

    @Test
    fun `una imagen se reduce hasta caber y pasa a la pagina siguiente si hace falta`() {
        val layout = layoutOf(documentOf(p("uno"), Image("m", width = 4000, height = 1000)))
        assertEquals(2, layout.pages.size)
        val image = layout.pages[1].fragments.single() as ImageFragment
        assertEquals(400f, image.bounds.width)
        assertEquals(100f, image.bounds.height)
    }

    @Test
    fun `una imagen girada un cuarto de vuelta cambia su ancho por su alto`() {
        val upright = layoutOf(documentOf(Image("m", width = 400, height = 200)))
        val turned = layoutOf(documentOf(Image("m", width = 400, height = 200, rotationDegrees = 90)))
        val a = upright.pages[0].fragments.single() as ImageFragment
        val b = turned.pages[0].fragments.single() as ImageFragment
        assertEquals(a.bounds.width, b.bounds.height, 0.01f)
        assertEquals(a.bounds.height, b.bounds.width, 0.01f)
    }

    @Test
    fun `las tablas colocan cada celda en su columna`() {
        val table = Table(
            columnWidths = listOf(1000, 1000),
            rows = listOf(
                TableRow(listOf(TableCell(listOf(p("A"))), TableCell(listOf(p("B"))))),
                TableRow(listOf(TableCell(listOf(p("C"))), TableCell(listOf(p("D"))))),
            ),
        )
        val layout = layoutOf(documentOf(table))
        val cells = layout.pages.flatMap { it.fragments }.filterIsInstance<CellFragment>()
        assertEquals(4, cells.size)
        assertEquals(cells[0].bounds.right, cells[1].bounds.left)
        assertEquals(1, layout.pages.size)
        assertEquals(listOf("A", "B", "C", "D"), layout.bodyText(0))
    }

    @Test
    fun `una fila respeta su alto minimo y crece si el contenido es mayor`() {
        val low = TableRow(listOf(TableCell(listOf(p("A")))), minHeight = 300)
        val short = TableRow(listOf(TableCell(listOf(p("B")))), minHeight = 1)
        val layout = layoutOf(documentOf(Table(listOf(1000), listOf(low, short))))
        val cells = layout.pages.flatMap { it.fragments }.filterIsInstance<CellFragment>()
        assertEquals(LayoutUnits.fromTwips(300), cells[0].bounds.height)
        // El segundo mínimo es menor que la línea de texto: manda el contenido.
        assertTrue(cells[1].bounds.height > LayoutUnits.fromTwips(1))
        assertEquals(cells[0].bounds.bottom, cells[1].bounds.top)
    }

    @Test
    fun `una tabla ancha se encoge y las filas saltan de pagina enteras`() {
        val row = TableRow(listOf(TableCell(listOf(p("x"))), TableCell(listOf(p("y")))))
        val table = Table(listOf(2000, 2000), listOf(row, row, row))
        val layout = layoutOf(documentOf(table))
        assertEquals(2, layout.pages.size)
        val last = layout.pages[1].fragments.filterIsInstance<CellFragment>().last()
        assertEquals(440f, last.bounds.right)
    }

    @Test
    fun `una celda combinada hacia abajo no repite el borde ni el contenido`() {
        val table = Table(
            listOf(1000),
            listOf(
                TableRow(listOf(TableCell(listOf(p("A")), verticalMerge = VerticalMerge.RESTART))),
                TableRow(listOf(TableCell(listOf(p("")), verticalMerge = VerticalMerge.CONTINUE))),
            ),
        )
        val layout = layoutOf(documentOf(table))
        val cells = layout.pages.flatMap { it.fragments }.filterIsInstance<CellFragment>()
        assertNull(cells[0].bottom)
        assertNull(cells[1].top)
        assertNotNull(cells[1].bottom)
        assertEquals(listOf("A"), layout.bodyText(0))
    }

    @Test
    fun `encabezado y pie se repiten con el numero de pagina`() {
        val footer = HeaderFooter(
            listOf(
                Paragraph(
                    listOf(Run("1", field = FieldType.PAGE_NUMBER)),
                    properties = ParagraphProperties(alignment = Alignment.CENTER),
                ),
            ),
        )
        val document = Document(
            listOf(
                Section(
                    listOf(p("uno"), PageBreak, p("dos")),
                    smallPage,
                    header = HeaderFooter(listOf(p("Informe"))),
                    footer = footer,
                ),
            ),
            plainStyles,
        )
        val layout = layoutOf(document)
        val margins = layout.pages.map { page ->
            page.fragments.filterIsInstance<TextFragment>().filter { it.role != TextRole.BODY }.map { it.text }
        }
        assertEquals(listOf(listOf("Informe", "1"), listOf("Informe", "2")), margins)
    }

    @Test
    fun `primera pagina distinta y paginas pares e impares`() {
        fun side(text: String) = HeaderFooter(listOf(p(text)))
        val section = Section(
            listOf(p("uno"), PageBreak, p("dos"), PageBreak, p("tres"), PageBreak, p("cuatro")),
            smallPage,
            header = side("Impar"),
            differentFirstPage = true,
            firstHeader = side("Portada"),
            differentOddEven = true,
            evenHeader = side("Par"),
        )
        val layout = layoutOf(Document(listOf(section), plainStyles))
        val headers = layout.pages.map { page ->
            page.fragments.filterIsInstance<TextFragment>().filter { it.role == TextRole.HEADER }.map { it.text }
        }
        // La primera manda sobre las pares/impares; el pie sin variante queda vacío.
        assertEquals(listOf(listOf("Portada"), listOf("Par"), listOf("Impar"), listOf("Par")), headers)
    }

    @Test
    fun `las variantes empiezan de nuevo en cada seccion`() {
        fun side(text: String) = HeaderFooter(listOf(p(text)))
        val first = Section(listOf(p("a"), PageBreak, p("b")), smallPage, header = side("Normal"))
        val second = Section(
            listOf(p("c"), PageBreak, p("d")),
            smallPage,
            header = side("Normal"),
            differentFirstPage = true,
            firstHeader = side("Capítulo"),
        )
        val layout = layoutOf(Document(listOf(first, second), plainStyles))
        val headers = layout.pages.map { page ->
            page.fragments.filterIsInstance<TextFragment>().filter { it.role == TextRole.HEADER }.map { it.text }
        }
        assertEquals(listOf(listOf("Normal"), listOf("Normal"), listOf("Capítulo"), listOf("Normal")), headers)
    }

    /** Hoja de tres líneas de alto; una línea de 20 letras seguidas ocupa exactamente una línea. */
    private val threeLines = smallPage.copy(margins = Margins(top = 200, bottom = 2000, start = 200, end = 200))

    private fun lines(count: Int, properties: ParagraphProperties = ParagraphProperties()) =
        p("a".repeat(20 * count), properties)

    @Test
    fun `salto de pagina antes manda el parrafo a una hoja nueva`() {
        val layout = layoutOf(documentOf(lines(1), p("b", ParagraphProperties(pageBreakBefore = true)), setup = threeLines))
        assertEquals(2, layout.pages.size)
        assertEquals(listOf("b"), layout.bodyText(1))
        // Al principio del documento no deja una hoja en blanco.
        val first = layoutOf(documentOf(p("b", ParagraphProperties(pageBreakBefore = true)), setup = threeLines))
        assertEquals(1, first.pages.size)
    }

    @Test
    fun `el control de viudas se puede quitar`() {
        val on = layoutOf(documentOf(lines(2), lines(2), setup = threeLines))
        assertEquals(1, on.bodyText(0).size)
        val off = layoutOf(documentOf(lines(2), lines(2, ParagraphProperties(widowControl = false)), setup = threeLines))
        assertEquals(2, off.bodyText(0).size)
    }

    @Test
    fun `lineas juntas pasa el parrafo entero a la hoja siguiente`() {
        val loose = ParagraphProperties(widowControl = false)
        val split = layoutOf(documentOf(lines(2), lines(2, loose), setup = threeLines))
        assertEquals(2, split.bodyText(0).size)
        val kept = layoutOf(documentOf(lines(2), lines(2, loose.copy(keepLinesTogether = true)), setup = threeLines))
        assertEquals(1, kept.bodyText(0).size)
        assertEquals(1, kept.bodyText(1).size)
    }

    @Test
    fun `mantener con el siguiente evita un parrafo solo al pie`() {
        val free = layoutOf(documentOf(lines(2), p("t"), lines(2), setup = threeLines))
        // Sin la propiedad, la hoja 1 lleva el párrafo de dos líneas y «t».
        assertEquals(2, free.bodyText(0).size)
        val kept = layoutOf(documentOf(lines(2), p("t", ParagraphProperties(keepWithNext = true)), lines(2), setup = threeLines))
        assertEquals(1, kept.bodyText(0).size)
        assertEquals("t", kept.bodyText(1)[0])
    }

    @Test
    fun `los cambios controlados se ven marcados`() {
        val document = documentOf(p("a")).let {
            val revision = com.amaranto.core.model.review.Revision(1, "x", 0)
            val annotations = com.amaranto.core.model.review.RunAnnotations(deletion = revision)
            it.replaceBlock(0, Paragraph(listOf(Run("a", annotations = annotations))))
        }
        val engine = LayoutEngine { request ->
            assertTrue(request.runs.single().style.strikethrough)
            MonoMeasurer.measure(request)
        }
        engine.layout(document)
        assertEquals(1, engine.measureCount)
    }

    @Test
    fun `al editar solo se vuelve a medir el parrafo que cambio`() {
        val engine = LayoutEngine(MonoMeasurer)
        val document = documentOf(*Array(30) { p("párrafo $it") })
        engine.layout(document)
        assertEquals(30, engine.measureCount)
        engine.layout(document.replaceBlock(3, p("distinto")))
        assertEquals(31, engine.measureCount)
        // Dos párrafos idénticos comparten la medida.
        engine.layout(document.replaceBlock(3, p("párrafo 4")))
        assertEquals(31, engine.measureCount)
    }

    @Test
    fun `cambiar un estilo vuelve a medir`() {
        val engine = LayoutEngine(MonoMeasurer)
        val document = documentOf(p("uno"))
        engine.layout(document)
        val bigger = plainStyles.copy(defaultCharFormat = StyleSheet.DEFAULT_CHAR.copy(fontSizeHalfPoints = 40))
        engine.layout(document.copy(styles = bigger))
        assertEquals(2, engine.measureCount)
    }

    @Test
    fun `la posicion de la tabla la desplaza dentro del ancho de la pagina`() {
        fun left(alignment: TableAlignment): Float {
            val table = Table(listOf(1000), listOf(TableRow(listOf(TableCell(listOf(p("A")))))), alignment)
            return layoutOf(documentOf(table)).pages[0].fragments.filterIsInstance<CellFragment>().first().bounds.left
        }
        val start = left(TableAlignment.START)
        val center = left(TableAlignment.CENTER)
        val end = left(TableAlignment.END)
        assertTrue(center > start)
        assertEquals(end - start, 2 * (center - start), 0.01f)
    }

    @Test
    fun `el contenido se alinea arriba, al centro o abajo de la celda`() {
        fun textTop(align: VerticalAlign): Float {
            val row = TableRow(listOf(TableCell(listOf(p("A")), verticalAlign = align)), minHeight = 3000)
            val layout = layoutOf(documentOf(Table(listOf(1000), listOf(row))))
            return layout.pages[0].fragments.filterIsInstance<TextFragment>().first { it.text == "A" }.bounds.top
        }
        val top = textTop(VerticalAlign.TOP)
        val center = textTop(VerticalAlign.CENTER)
        val bottom = textTop(VerticalAlign.BOTTOM)
        assertTrue(top < center && center < bottom)
    }

    @Test
    fun `las filas de encabezado se repiten en cada pagina nueva`() {
        val header = TableRow(listOf(TableCell(listOf(p("H"))), TableCell(listOf(p("H2")))), isHeader = true)
        val row = TableRow(listOf(TableCell(listOf(p("x"))), TableCell(listOf(p("y")))))
        val layout = layoutOf(documentOf(Table(listOf(2000, 2000), listOf(header, row, row, row, row, row))))
        assertTrue(layout.pages.size >= 2)
        layout.pages.drop(1).forEachIndexed { i, _ ->
            assertEquals(listOf("H", "H2"), layout.bodyText(i + 1).take(2))
        }
        // Sin marcar como encabezado no se repite.
        val plain = layoutOf(documentOf(Table(listOf(2000, 2000), listOf(header.copy(isHeader = false), row, row, row, row, row))))
        assertEquals("x", plain.bodyText(1).first())
    }

    @Test
    fun `no queda una linea sola al final de la pagina`() {
        // Cuatro líneas; en la primera página caben tres: la última página no puede quedar con una sola.
        val text = listOf("a", "b", "c", "d").joinToString(" ") { it.repeat(19) }
        val layout = layoutOf(documentOf(p("x"), p(text)))
        val fragments = layout.pages.flatMap { it.fragments }.filterIsInstance<TextFragment>()
        val parts = fragments.filter { it.measured.lines.size == 4 }
        assertTrue(parts.all { it.lastLine - it.firstLine + 1 >= 2 }, "cada parte tiene al menos dos líneas")
    }

    @Test
    fun `un parrafo de dos lineas no se parte`() {
        val text = "a".repeat(19) + " " + "b".repeat(19)
        val layout = layoutOf(documentOf(p("x"), p("y"), p(text)))
        val fragments = layout.pages.flatMap { it.fragments }.filterIsInstance<TextFragment>()
        val two = fragments.filter { it.measured.lines.size == 2 }
        assertEquals(1, two.size)
        assertEquals(0 to 1, two.single().firstLine to two.single().lastLine)
    }

    @Test
    fun `una imagen se alinea al centro o a la derecha de la pagina`() {
        fun left(align: Alignment): Float {
            val image = Image("m", width = 400, height = 200, align = align)
            val layout = layoutOf(documentOf(image))
            return (layout.pages[0].fragments.single() as ImageFragment).bounds.left
        }
        val start = left(Alignment.START)
        val center = left(Alignment.CENTER)
        val end = left(Alignment.END)
        assertTrue(start < center && center < end)
        assertEquals(40f, start)
    }

    @Test
    fun `un titulo no se queda solo al final de la pagina`() {
        val heading = Paragraph(listOf(Run("titulo")), styleId = "Heading1")
        val layout = layoutOf(documentOf(p("antes"), heading, p("despues")))
        val onFirst = layout.pages[0].fragments.filterIsInstance<TextFragment>().map { it.text }
        assertTrue("titulo" !in onFirst, "el título pasa a la página siguiente junto a su texto")
        assertTrue("titulo" in layout.pages[1].fragments.filterIsInstance<TextFragment>().map { it.text })
    }

    @Test
    fun `con columnas el texto llena una columna y pasa a la siguiente antes de cambiar de pagina`() {
        // Columnas de 180 unidades (9 caracteres) y 2 líneas de alto; la segunda empieza en x = 260.
        val setup = smallPage.copy(columns = 2, columnGap = 200)
        val layout = layoutOf(documentOf(p("uno"), p("dos"), p("tres"), p("cuatro"), p("cinco"), setup = setup))
        assertEquals(2, layout.pages.size)
        val first = layout.pages[0].fragments.filterIsInstance<TextFragment>()
        assertEquals(listOf(40f, 40f, 260f, 260f), first.map { it.x })
        assertEquals(listOf(40f, 80f, 40f, 80f), first.map { it.bounds.top })
        val second = layout.pages[1].fragments.filterIsInstance<TextFragment>().single()
        assertEquals(40f, second.x)
    }

    @Test
    fun `un salto de pagina con columnas pasa a la pagina siguiente y no a la otra columna`() {
        val setup = smallPage.copy(columns = 2, columnGap = 200)
        val layout = layoutOf(documentOf(p("uno"), PageBreak, p("dos"), setup = setup))
        assertEquals(2, layout.pages.size)
        assertEquals(40f, (layout.pages[1].fragments.filterIsInstance<TextFragment>().single()).x)
    }

    @Test
    fun `las columnas no caben si la hoja es demasiado estrecha`() {
        val error = runCatching { smallPage.copy(columns = 3, columnGap = 500) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}
