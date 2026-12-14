package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.references.SubjectIndex
import com.amaranto.core.model.review.RunAnnotations
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubjectIndexDocxTest {

    private fun documento() = Document(
        listOf(
            Section(
                listOf(
                    Paragraph(
                        listOf(
                            Run("La "),
                            Run("energía", annotations = RunAnnotations(indexTerm = "energía")),
                            Run(" solar crece"),
                        ),
                    ),
                    Paragraph(listOf(Run("Sol", annotations = RunAnnotations(indexTerm = "Energía solar")))),
                ),
            ),
        ),
    )

    @Test
    fun `las entradas se guardan como campos XE y se leen de vuelta`() {
        val bytes = DocxWriter.write(documento(), title = "Prueba")
        val xml = java.util.zip.ZipInputStream(bytes.inputStream()).let { zip ->
            generateSequence { zip.nextEntry }.first { it.name == "word/document.xml" }
            zip.readBytes().decodeToString().replace("&quot;", "\"")
        }
        assertTrue(xml.contains(" XE \"energía\" "), "El campo XE no está en el documento")
        val leido = DocxReader.read(bytes).document
        assertEquals(
            listOf("energía", "Energía solar"),
            SubjectIndex.marks(leido).map { it.term },
        )
        val parrafo = leido.block(0) as Paragraph
        assertEquals("La energía solar crece", parrafo.text)
    }
}
