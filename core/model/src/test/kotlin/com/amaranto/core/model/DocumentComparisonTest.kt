package com.amaranto.core.model

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.review.DocumentComparison
import com.amaranto.core.model.review.RevisionType
import com.amaranto.core.model.review.resolveRevisions
import com.amaranto.core.model.review.revisions
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DocumentComparisonTest {

    private fun doc(vararg lines: String) =
        Document(listOf(Section(lines.map { Paragraph(listOf(Run(it))) })))

    private fun texts(document: Document) = document.blocks.filterIsInstance<Paragraph>().map { it.text }

    private fun compare(a: Document, b: Document) = DocumentComparison.compare(a, b, "Ana", 1L)

    @Test
    fun `dos documentos iguales no tienen diferencias`() {
        val result = compare(doc("uno", "dos"), doc("uno", "dos"))
        assertFalse(result.hasChanges)
        assertTrue(result.document.revisions().isEmpty())
    }

    @Test
    fun `aceptar todo deja el texto del segundo y rechazar el del primero`() {
        val a = doc("Hola mundo", "Segundo párrafo", "Tercero", "Final")
        val b = doc("Hola amigos", "Tercero", "Nuevo párrafo", "Final")
        val result = compare(a, b)
        assertTrue(result.hasChanges)
        assertEquals(texts(b), texts(result.document.resolveRevisions(accept = true)))
        assertEquals(texts(a), texts(result.document.resolveRevisions(accept = false)))
    }

    @Test
    fun `un cambio de palabra marca solo esa palabra`() {
        val result = compare(doc("El gato negro duerme"), doc("El gato blanco duerme"))
        val changes = result.document.revisions()
        assertEquals(listOf(RevisionType.DELETION, RevisionType.INSERTION), changes.map { it.type })
        assertEquals(listOf("negro", "blanco"), changes.map { it.text })
        assertEquals(1, result.insertions)
        assertEquals(1, result.deletions)
    }

    @Test
    fun `los cambios llevan el autor y numeros distintos`() {
        val result = compare(doc("a b"), doc("a c d"))
        val ids = result.document.revisions().map { it.revision.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(result.document.revisions().all { it.revision.author == "Ana" })
    }

    @Test
    fun `un parrafo nuevo y uno quitado se resuelven bien`() {
        val a = doc("uno", "dos")
        val b = doc("uno", "dos", "tres")
        val result = compare(a, b)
        assertEquals(1, result.insertions)
        assertEquals(listOf("uno", "dos", "tres"), texts(result.document.resolveRevisions(true)))
        assertEquals(listOf("uno", "dos"), texts(result.document.resolveRevisions(false)))
        val inverse = compare(b, a)
        assertEquals(1, inverse.deletions)
        assertEquals(listOf("uno", "dos"), texts(inverse.document.resolveRevisions(true)))
        assertEquals(listOf("uno", "dos", "tres"), texts(inverse.document.resolveRevisions(false)))
    }

    @Test
    fun `el formato del texto que no cambia se conserva`() {
        val bold = com.amaranto.core.model.style.CharFormat(bold = true)
        val a = Document(listOf(Section(listOf(Paragraph(listOf(Run("Hola ", bold), Run("mundo")))))))
        val result = compare(a, doc("Hola planeta"))
        val kept = result.document.blocks.filterIsInstance<Paragraph>().first().runs.first()
        assertEquals("Hola ", kept.text)
        assertEquals(true, kept.format.bold)
    }
}
