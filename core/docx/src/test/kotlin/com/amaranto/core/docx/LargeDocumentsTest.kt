package com.amaranto.core.docx

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Los documentos grandes se leen por partes: ni el tamaño del XML ni su número de nodos los frena. */
class LargeDocumentsTest {

    private val tableCount = 40
    private val rowCount = 60

    @Test
    fun unCuerpoQuePasaDeLosOchoMegabytesSeLeeComoFlujo() {
        // Cada celda lleva relleno para que document.xml supere el umbral de las partes grandes.
        val file = LargeSamples.tables(tableCount, rowCount, cells = 5, pad = "x".repeat(600))
        val read = DocxReader.read(file)
        val blocks = read.document.blocks
        assertEquals(tableCount * 2, blocks.count { it is Table || it is Paragraph && it.runs.isNotEmpty() })
        val tables = blocks.filterIsInstance<Table>()
        assertEquals(tableCount, tables.size)
        assertTrue(tables.all { it.rows.size == rowCount })
    }

    @Test
    fun masNodosQueElLimiteDeUnArbolSeLeenSiNingunBloqueLoPasa() {
        // Más de 1,5 millones de nodos en total, repartidos en bloques pequeños.
        val file = LargeSamples.tables(tables = 420, rows = 60, cells = 5)
        val read = DocxReader.read(file)
        assertEquals(420, read.document.blocks.count { it is Table })
    }

    @Test
    fun unBloqueDesmesuradoSigueRechazandose() {
        val deep = "<w:p>" + "<w:r>".repeat(130) + "</w:r>".repeat(130) + "</w:p>"
        val message = assertFailsWith<DocxException> { DocxReader.read(Samples.docx(deep)) }.message.orEmpty()
        assertTrue("complejo" in message)
    }

    @Test
    fun elColorDeFondoLlegaAntesDelCuerpo() {
        val file = Samples.zip(
            "word/document.xml" to Samples.part(
                "w:document",
                """<w:background w:color="FFEECC"/><w:body><w:p><w:r><w:t>Hola</w:t></w:r></w:p></w:body>""",
            ),
        )
        val read = DocxReader.read(file)
        assertEquals(0xFFEECC, read.document.sections.first().pageSetup.color?.and(0xFFFFFF))
    }

    @Test
    fun unCuerpoVacioOSinCuerpoSeTrataComoAntes() {
        val noBody = Samples.zip("word/document.xml" to Samples.part("w:document", "<w:p/>"))
        assertFailsWith<DocxException> { DocxReader.read(noBody) }
        val empty = Samples.zip("word/document.xml" to Samples.part("w:document", "<w:body/>"))
        assertEquals(1, DocxReader.read(empty).document.sections.size)
    }
}
