package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.style.VerticalPosition
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Los archivos de prueba son `.doc` reales de Word 97 guardados con LibreOffice a partir de texto propio. */
class DocReaderTest {
    private fun bytes(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/doc/$name")) { "falta $name" }.use { it.readBytes() }

    private fun read(name: String): DocxImport = DocReader.read(bytes(name))

    private fun Document.paragraphs(): List<Paragraph> = sections.flatMap { it.blocks }.filterIsInstance<Paragraph>()

    @Test
    fun seReconoceUnDocAntiguoPorSuFirma() {
        assertTrue(DocReader.looksLikeDoc(bytes("basico.doc")))
        assertFalse(DocReader.looksLikeDoc("PK\u0003\u0004 no es un doc".toByteArray()))
        assertFalse(DocReader.looksLikeDoc(ByteArray(0)))
    }

    @Test
    fun seLeenElTextoLosAcentosYLosEmojis() {
        val paragraphs = read("basico.doc").document.paragraphs()
        assertEquals("Título de prueba", paragraphs[0].text)
        assertEquals("Texto normal con negrita, cursiva y subrayado. Ñandú y acción 😀 fin.", paragraphs[1].text)
        assertEquals("Último párrafo.", paragraphs.last().text)
    }

    @Test
    fun seConservanNegritaCursivaSubrayadoYTamaño() {
        val paragraphs = read("basico.doc").document.paragraphs()
        val runs = paragraphs[1].runs
        assertEquals(true, runs.first { it.text == "negrita" }.format.bold)
        assertEquals(true, runs.first { it.text == "cursiva" }.format.italic)
        assertEquals(true, runs.first { it.text == "subrayado" }.format.underline)
        assertTrue(runs.first { it.text.startsWith("Texto") }.format.bold != true)
        assertEquals(40, paragraphs.first { it.text == "Grande" }.runs.single().format.fontSizeHalfPoints)
    }

    @Test
    fun losTitulosYLaAlineacionSeConservan() {
        val paragraphs = read("basico.doc").document.paragraphs()
        assertEquals("Heading1", paragraphs[0].styleId)
        assertEquals(Alignment.CENTER, paragraphs.first { it.text == "Centrado" }.properties.alignment)
        assertEquals(Alignment.END, paragraphs.first { it.text == "Derecha" }.properties.alignment)
    }

    @Test
    fun lasTablasSeLeenConSusCeldas() {
        val table = read("basico.doc").document.sections.single().blocks.filterIsInstance<Table>().single()
        val cells = table.rows.map { row -> row.cells.map { cell -> (cell.blocks.single() as Paragraph).text } }
        assertEquals(listOf(listOf("A1", "B1"), listOf("A2", "B2")), cells)
        assertEquals(true, (table.rows[1].cells[1].blocks.single() as Paragraph).runs.single().format.bold)
        assertEquals(2, table.columnWidths.size)
    }

    @Test
    fun losEstilosDeTituloYElFormatoDeLetraDelInforme() {
        val document = read("informe.doc").document
        val paragraphs = document.paragraphs()
        assertEquals("Title", paragraphs.first { it.text == "Informe anual" }.styleId)
        assertEquals("Heading1", paragraphs.first { it.text == "Primera parte" }.styleId)
        assertEquals("Heading2", paragraphs.first { it.text == "Segunda" }.styleId)
        assertEquals("Heading4", paragraphs.first { it.text == "Cuarta" }.styleId)
        assertNotNull(document.styles.styles["Heading4"])
        val runs = paragraphs.first { it.text.startsWith("Fuente") }.runs
        val big = runs.first { it.text == "roja grande" }.format
        assertEquals(36, big.fontSizeHalfPoints)
        assertEquals("Courier New", big.fontFamily)
        assertEquals(0xFFFF0000.toInt(), big.color)
        assertEquals(true, runs.first { it.text == " tachado" }.format.strikethrough)
        assertEquals(VerticalPosition.SUPERSCRIPT, runs.last().format.verticalPosition)
        assertEquals("Con ñ y acentos áéíóú € “comillas”", paragraphs.first { it.text.startsWith("Con ") }.text)
    }

    @Test
    fun cadaSeccionTraeSuHojaYSuOrientacion() {
        val sections = read("informe.doc").document.sections
        assertEquals(2, sections.size)
        assertEquals(Orientation.PORTRAIT, sections[0].pageSetup.orientation)
        assertEquals(Orientation.LANDSCAPE, sections[1].pageSetup.orientation)
        assertEquals(12240, sections[1].pageSetup.size.width)
        assertEquals(1800, sections[0].pageSetup.margins.start)
        assertEquals("Hoja apaisada", (sections[1].blocks.single() as Paragraph).text)
        val table = sections[0].blocks.filterIsInstance<Table>().single()
        assertEquals(listOf(2880, 2880, 2880), table.columnWidths)
        assertEquals("c12", (table.rows[1].cells[2].blocks.single() as Paragraph).text)
    }

    @Test
    fun losEnlacesConservanSuDestino() {
        val runs = read("enlaces.doc").document.paragraphs().first().runs
        assertEquals("https://example.com/pagina", runs.first { it.text == "el sitio" }.annotations.link)
        assertEquals("mailto:a@b.mx", runs.first { it.text == "a@b.mx" }.annotations.link)
        assertEquals(null, runs.first { it.text.startsWith("Visita") }.annotations.link)
    }

    @Test
    fun loQueNoSeImportaSeAvisa() {
        val losses = read("enlaces.doc").losses
        assertTrue(losses.any { it.startsWith("Imágenes") })
        assertTrue(losses.any { it.startsWith("Listas") })
        assertTrue(read("basico.doc").losses.isEmpty())
    }

    @Test
    fun laSangriaYElInterlineadoSeLeen() {
        val indented = read("enlaces.doc").document.paragraphs().first { it.text == "Sangrado" }.properties
        assertTrue((indented.indentStart ?: 0) > 0)
        assertTrue((indented.spaceBefore ?: 0) > 0)
    }

    @Test
    fun loImportadoSeGuardaComoDocxYVuelve() {
        val original = read("informe.doc").document
        val back = DocxReader.read(DocxWriter.write(original, emptyMap(), "Prueba")).document
        assertEquals(original.plainText(), back.plainText())
        assertEquals(original.sections.map { it.pageSetup.orientation }, back.sections.map { it.pageSetup.orientation })
        assertEquals(1, back.sections[0].blocks.count { it is Table })
    }

    @Test
    fun unArchivoQueNoEsDeWordDaUnErrorClaro() {
        assertFailsWith<DocxException> { DocReader.read(ByteArray(0)) }
        assertFailsWith<DocxException> { DocReader.read("texto cualquiera".toByteArray()) }
        val header = bytes("basico.doc").copyOf(512)
        assertFailsWith<DocxException> { DocReader.read(header) }
    }

    @Test
    fun unArchivoCortadoOEstropeadoNuncaDaOtroTipoDeError() {
        val good = bytes("informe.doc")
        for (cut in listOf(600, 1500, 4000, 9000, 15000)) {
            runCatching { DocReader.read(good.copyOf(cut)) }.exceptionOrNull()?.let { assertTrue(it is DocxException, "$cut: $it") }
        }
        val random = Random(7)
        repeat(300) {
            val broken = good.copyOf()
            repeat(1 + random.nextInt(40)) { broken[random.nextInt(broken.size)] = random.nextInt(256).toByte() }
            runCatching { DocReader.read(broken) }.exceptionOrNull()?.let { assertTrue(it is DocxException, "$it") }
        }
    }
}
