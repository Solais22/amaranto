package com.amaranto.core.layout

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.style.Alignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ajuste del texto alrededor de imágenes: el texto fluye a su lado, detrás o delante. */
class TextWrapTest {
    private val letters = "a".repeat(30)

    private fun picture(wrap: TextWrap, align: Alignment = Alignment.START, width: Int = 500, height: Int = 150) =
        Image("m", width = width, height = height, wrap = wrap, align = align)

    private fun DocumentLayout.text() = pages.flatMap { it.fragments }.filterIsInstance<TextFragment>().first { it.role == TextRole.BODY }
    private fun DocumentLayout.image() = pages.flatMap { it.fragments }.filterIsInstance<ImageFragment>().first()

    @Test
    fun `con texto alrededor la primera linea es mas corta y queda junto a la imagen`() {
        val layout = layoutOf(documentOf(picture(TextWrap.SQUARE), p(letters)))
        val text = layout.text()
        // 400 - 100 de imagen - 8 de hueco = 292 unidades = 14 caracteres de 20.
        assertEquals(14, text.measured.lines[0].end)
        assertEquals(layout.image().bounds.top, text.bounds.top, 0.01f)
    }

    @Test
    fun `pasada la imagen el texto vuelve a usar todo el ancho`() {
        val layout = layoutOf(documentOf(picture(TextWrap.SQUARE), p(letters)))
        val lines = layout.text().measured.lines
        assertEquals(2, lines.size)
        assertEquals(16, lines[1].end - lines[1].start)
    }

    @Test
    fun `una imagen en linea no deja pasar el texto a su lado`() {
        val layout = layoutOf(documentOf(picture(TextWrap.INLINE), p(letters)))
        assertEquals(20, layout.text().measured.lines[0].end)
    }

    @Test
    fun `una imagen a la derecha deja el hueco al final de la linea`() {
        val layout = layoutOf(documentOf(picture(TextWrap.SQUARE, Alignment.END), p(letters)))
        assertEquals(14, layout.text().measured.lines[0].end)
        assertEquals(400f + 40f, layout.image().bounds.right, 0.01f)
    }

    @Test
    fun `una imagen detras del texto no ocupa sitio`() {
        val layout = layoutOf(documentOf(picture(TextWrap.BEHIND), p(letters)))
        assertEquals(20, layout.text().measured.lines[0].end)
        assertEquals(layout.image().bounds.top, layout.text().bounds.top, 0.01f)
        val order = layout.pages[0].fragments.map { it::class }
        assertTrue(order.indexOf(ImageFragment::class) < order.indexOf(TextFragment::class))
    }

    @Test
    fun `las imagenes sueltas se ordenan por capa`() {
        val high = Image("alta", 500, 150, wrap = TextWrap.BEHIND, layer = 5)
        val low = Image("baja", 500, 150, wrap = TextWrap.BEHIND, layer = 0)
        val layout = layoutOf(documentOf(high, low, p(letters)))
        val order = layout.pages[0].fragments.filterIsInstance<ImageFragment>().map { it.image.mediaId }
        assertEquals(listOf("baja", "alta"), order)
    }

    @Test
    fun `delante del texto tambien manda la capa`() {
        val high = Image("alta", 500, 150, wrap = TextWrap.IN_FRONT, layer = 3)
        val low = Image("baja", 500, 150, wrap = TextWrap.IN_FRONT, layer = -2)
        val layout = layoutOf(documentOf(high, low, p(letters)))
        val order = layout.pages[0].fragments.filterIsInstance<ImageFragment>().map { it.image.mediaId }
        assertEquals(listOf("baja", "alta"), order)
    }

    @Test
    fun `una imagen delante del texto se dibuja la ultima`() {
        val layout = layoutOf(documentOf(picture(TextWrap.IN_FRONT), p(letters)))
        assertTrue(layout.pages[0].fragments.last() is ImageFragment)
        assertEquals(20, layout.text().measured.lines[0].end)
    }

    @Test
    fun `una imagen casi tan ancha como la columna no flota`() {
        val layout = layoutOf(documentOf(picture(TextWrap.SQUARE, width = 1900), p(letters)))
        assertEquals(20, layout.text().measured.lines[0].end)
    }

    private fun cellWith(image: Image?) =
        documentOf(Table(listOf(2000, 2000), listOf(TableRow(listOf(TableCell(listOfNotNull(p("a"), image)), TableCell(listOf(p("b"))))))))

    private fun DocumentLayout.rowHeight() =
        pages.flatMap { it.fragments }.filterIsInstance<CellFragment>().maxOf { it.bounds.bottom - it.bounds.top }

    @Test
    fun `una imagen suelta en una celda no agranda la fila`() {
        val plain = layoutOf(cellWith(null)).rowHeight()
        for (wrap in listOf(TextWrap.BEHIND, TextWrap.IN_FRONT)) {
            assertEquals(plain, layoutOf(cellWith(picture(wrap, width = 400, height = 1000))).rowHeight(), 0.01f)
        }
    }

    @Test
    fun `una imagen en linea en una celda si agranda la fila`() {
        val plain = layoutOf(cellWith(null)).rowHeight()
        assertTrue(layoutOf(cellWith(picture(TextWrap.INLINE, width = 400, height = 1000))).rowHeight() > plain)
    }

    @Test
    fun `una imagen suelta en una celda se corre lo que se la movio`() {
        val still = layoutOf(cellWith(picture(TextWrap.IN_FRONT))).image().bounds
        val moved = layoutOf(cellWith(picture(TextWrap.IN_FRONT).copy(offsetX = 500, offsetY = 250))).image().bounds
        assertEquals(still.left + 100f, moved.left, 0.01f)
        assertEquals(still.top + 50f, moved.top, 0.01f)
        assertEquals(still.right - still.left, moved.right - moved.left, 0.01f)
    }

    @Test
    fun `una imagen detras del texto se dibuja antes que el texto aunque vaya despues`() {
        val fragments = layoutOf(documentOf(p("antes"), picture(TextWrap.BEHIND), p("despues"))).pages.flatMap { it.fragments }
        val image = fragments.indexOfFirst { it is ImageFragment }
        val texts = fragments.indices.filter { fragments[it] is TextFragment }
        assertTrue(texts.isNotEmpty() && texts.all { it > image })
    }

    @Test
    fun `una imagen delante del texto se dibuja despues que el texto`() {
        val fragments = layoutOf(documentOf(picture(TextWrap.IN_FRONT), p("despues"))).pages.flatMap { it.fragments }
        val image = fragments.indexOfFirst { it is ImageFragment }
        assertTrue(fragments.indices.filter { fragments[it] is TextFragment }.all { it < image })
    }

    @Test
    fun `una imagen suelta que abre la celda tambien aparece`() {
        val table = Table(listOf(2000, 2000), listOf(TableRow(listOf(TableCell(listOf(picture(TextWrap.BEHIND), p("a"))), TableCell(listOf(p("b")))))))
        val fragments = layoutOf(documentOf(table)).pages.flatMap { it.fragments }
        val image = fragments.indexOfFirst { it is ImageFragment }
        assertTrue(image >= 0)
        assertTrue(fragments.indices.filter { fragments[it] is TextFragment }.all { it > image })
    }

    private fun shaped(kind: String?, wrap: TextWrap, align: Alignment = Alignment.START) =
        Image("m", width = 500, height = 400, wrap = wrap, align = align, shape = kind?.let { ShapeSpec(it, 0, null) })

    @Test
    fun `el triangulo con texto estrecho deja pasar el texto mas cerca arriba`() {
        val lines = layoutOf(documentOf(shaped("TRIANGLE", TextWrap.TIGHT), p(letters))).text().measured.lines
        // Arriba la punta ocupa 83 unidades (15 caracteres); abajo la base, 108 (14).
        assertEquals(15, lines[0].end)
        assertEquals(14, lines[1].end - lines[1].start)
    }

    @Test
    fun `el triangulo a la derecha sigue el mismo contorno`() {
        val lines = layoutOf(documentOf(shaped("TRIANGLE", TextWrap.TIGHT, Alignment.END), p(letters))).text().measured.lines
        assertEquals(15, lines[0].end)
    }

    @Test
    fun `con texto cuadrado la misma figura deja el hueco entero`() {
        val lines = layoutOf(documentOf(shaped("TRIANGLE", TextWrap.SQUARE), p(letters))).text().measured.lines
        assertEquals(14, lines[0].end)
    }

    @Test
    fun `una figura rectangular con texto estrecho se comporta como cuadrada`() {
        val lines = layoutOf(documentOf(shaped("RECTANGLE", TextWrap.TIGHT), p(letters))).text().measured.lines
        assertEquals(14, lines[0].end)
    }

    @Test
    fun `el contorno toma el ancho mayor de las muestras que toca cada linea`() {
        val contour = WrapContour(atStart = true, widths = listOf(10f, 20f, 30f, 40f), step = 10f, offset = 0f)
        assertEquals(20f, contour.insetFor(0f, 20f), 0.001f)
        assertEquals(40f, contour.insetFor(15f, 40f), 0.001f)
        assertEquals(0f, contour.insetFor(50f, 60f), 0.001f)
        assertEquals(0f, contour.endFor(0f, 20f), 0.001f)
    }

    @Test
    fun `el desplazamiento del parrafo mueve el contorno hacia abajo`() {
        val contour = WrapContour(atStart = false, widths = listOf(10f, 20f, 30f, 40f), step = 10f, offset = 20f)
        assertEquals(30f, contour.insetFor(0f, 10f), 0.001f)
        assertEquals(30f, contour.endFor(0f, 10f), 0.001f)
    }
}

/** Posición libre de las imágenes detrás o delante del texto. */
class FreePositionTest {
    @Test
    fun `una imagen suelta se corre lo que se le pidio`() {
        val base = layoutOf(documentOf(Image("m", 500, 150, wrap = TextWrap.BEHIND), p("hola")))
        val moved = layoutOf(
            documentOf(Image("m", 500, 150, wrap = TextWrap.BEHIND, offsetX = 500, offsetY = 100), p("hola")),
        )
        val a = base.pages[0].fragments.filterIsInstance<ImageFragment>().single().bounds
        val b = moved.pages[0].fragments.filterIsInstance<ImageFragment>().single().bounds
        // 500 twips son 100 unidades de diseño.
        assertEquals(a.left + 100f, b.left, 0.01f)
        assertEquals(a.top + 20f, b.top, 0.01f)
    }

    @Test
    fun `una imagen suelta no baja mas alla de la hoja`() {
        for (wrap in listOf(TextWrap.BEHIND, TextWrap.IN_FRONT)) {
            val layout = layoutOf(documentOf(Image("m", 500, 150, wrap = wrap, offsetY = 1_000_000), p("hola")))
            val page = layout.pages[0]
            val bounds = page.fragments.filterIsInstance<ImageFragment>().single().bounds
            assertEquals(LayoutUnits.fromTwips(page.setup.height), bounds.bottom, 0.01f)
        }
    }

    @Test
    fun `una imagen suelta no sube mas arriba de la hoja`() {
        val layout = layoutOf(documentOf(Image("m", 500, 150, wrap = TextWrap.BEHIND, offsetY = -1_000_000), p("hola")))
        val bounds = layout.pages[0].fragments.filterIsInstance<ImageFragment>().single().bounds
        assertEquals(0f, bounds.top, 0.01f)
    }

    @Test
    fun `una imagen en linea ignora el desplazamiento`() {
        val layout = layoutOf(documentOf(Image("m", 500, 150, offsetX = 500, offsetY = 500)))
        val a = layoutOf(documentOf(Image("m", 500, 150))).pages[0].fragments.filterIsInstance<ImageFragment>().single().bounds
        val b = layout.pages[0].fragments.filterIsInstance<ImageFragment>().single().bounds
        assertEquals(a.left, b.left, 0.01f)
        assertEquals(a.top, b.top, 0.01f)
    }
}

/** Los lados de una figura la estiran en una sola dirección; los de una foto la recortan. */
class ShapeStretchTest {
    private val bounds = LayoutRect(0f, 0f, 100f, 50f)
    private val shape = com.amaranto.core.model.block.ShapeSpec("RECT", -65536, null, 14)
    private val figure = Image("f", 1000, 500, shape = shape)
    private val photo = Image("p", 1000, 500)

    @Test
    fun `el lado derecho de una figura solo cambia el ancho`() {
        val result = ImageGeometry.reshape(figure, bounds, ImageGrip.RIGHT, 50f, 30f, 1000f)
        assertEquals(1500, result.width)
        assertEquals(500, result.height)
        assertEquals(figure.crop, result.crop)
    }

    @Test
    fun `el lado de abajo de una figura solo cambia el alto`() {
        val result = ImageGeometry.reshape(figure, bounds, ImageGrip.BOTTOM, 30f, 25f, 1000f)
        assertEquals(1000, result.width)
        assertEquals(750, result.height)
    }

    @Test
    fun `el lado izquierdo achica sin pasar del minimo`() {
        val result = ImageGeometry.reshape(figure, bounds, ImageGrip.LEFT, 500f, 0f, 1000f)
        assertTrue(result.width >= 1)
        assertEquals(120, result.width)
    }

    @Test
    fun `el lado de una foto sigue recortando`() {
        val result = ImageGeometry.reshape(photo, bounds, ImageGrip.RIGHT, -50f, 0f, 1000f, cropMode = true)
        assertTrue(result.crop.right > 0f)
    }

    @Test
    fun `una figura no se estira mas del ancho de la columna`() {
        val result = ImageGeometry.reshape(figure, bounds, ImageGrip.RIGHT, 5000f, 0f, 200f)
        assertEquals(2000, result.width)
    }

    @Test
    fun `el fondo y el marco del parrafo llegan al fragmento`() {
        val border = com.amaranto.core.model.block.Border()
        val properties = com.amaranto.core.model.style.ParagraphProperties(shading = 0xFFAABBCC.toInt(), border = border)
        val layout = layoutOf(documentOf(p("hola", properties), p("sin marco")))
        val texts = layout.pages[0].fragments.filterIsInstance<TextFragment>().filter { it.role == TextRole.BODY }
        assertEquals(0xFFAABBCC.toInt(), texts[0].shading)
        assertEquals(border, texts[0].border)
        assertEquals(null, texts[1].shading)
        assertEquals(null, texts[1].border)
    }

    @Test
    fun `todo en mayusculas dibuja letras grandes sin cambiar las posiciones`() {
        val paragraph = com.amaranto.core.model.block.Paragraph(
            listOf(com.amaranto.core.model.block.Run("straße ok", com.amaranto.core.model.style.CharFormat(allCaps = true))),
        )
        val layout = layoutOf(documentOf(paragraph))
        val fragment = layout.pages[0].fragments.filterIsInstance<TextFragment>().first { it.role == TextRole.BODY }
        // El texto del documento no cambia y la medida cubre las mismas posiciones.
        assertEquals("straße ok", fragment.text)
        assertEquals(fragment.text.length, fragment.measured.lines.last().end)
    }

    private fun floatingTable(alignment: TableAlignment, wrap: Boolean = true) =
        Table(listOf(500), listOf(TableRow(listOf(TableCell()))), alignment = alignment, wrapAround = wrap)

    private fun DocumentLayout.lastText() =
        pages.flatMap { it.fragments }.filterIsInstance<TextFragment>().last { it.role == TextRole.BODY }

    @Test
    fun `una tabla con texto alrededor deja el texto a su lado`() {
        val layout = layoutOf(documentOf(floatingTable(TableAlignment.START), p("a".repeat(30))))
        // Igual que una imagen de 100 unidades: caben 14 caracteres junto a la tabla.
        assertEquals(14, layout.lastText().measured.lines[0].end)
    }

    @Test
    fun `una tabla a la derecha deja el hueco al final de la linea`() {
        val layout = layoutOf(documentOf(floatingTable(TableAlignment.END), p("a".repeat(30))))
        assertEquals(14, layout.lastText().measured.lines[0].end)
    }

    @Test
    fun `sin texto alrededor la tabla ocupa su sitio y el texto usa todo el ancho`() {
        val layout = layoutOf(documentOf(floatingTable(TableAlignment.START, wrap = false), p("a".repeat(30))))
        assertEquals(20, layout.lastText().measured.lines[0].end)
    }

    @Test
    fun `una tabla centrada no flota aunque pida texto alrededor`() {
        val layout = layoutOf(documentOf(floatingTable(TableAlignment.CENTER), p("a".repeat(30))))
        assertEquals(20, layout.lastText().measured.lines[0].end)
    }

    @Test
    fun `una imagen detras del texto puede cubrir la hoja de borde a borde`() {
        val fondo = Image("fondo", smallPage.width, smallPage.height, wrap = TextWrap.BEHIND, offsetX = -200, offsetY = 0, fromPageTop = true)
        val bounds = layoutOf(documentOf(fondo, p("a"))).pages[0].fragments.filterIsInstance<ImageFragment>().first().bounds
        assertEquals(0f, bounds.left, 0.01f)
        assertEquals(LayoutUnits.fromTwips(smallPage.width), bounds.right, 0.01f)
    }
}
