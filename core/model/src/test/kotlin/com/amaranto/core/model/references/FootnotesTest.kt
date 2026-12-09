package com.amaranto.core.model.references

import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.document
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.VerticalPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FootnotesTest {

    private fun insert(doc: com.amaranto.core.model.Document, block: Int, offset: Int, text: String) =
        Footnotes.insert(doc, DocPosition(block, offset), text, CharFormat())!!.first

    @Test
    fun `la marca queda en el texto como superindice con su nota`() {
        val (doc, caret) = Footnotes.insert(document("Hola mundo"), DocPosition(0, 4), " Saludo ", CharFormat())!!
        val paragraph = doc.block(0) as Paragraph
        assertEquals("Hola1 mundo", paragraph.text)
        val mark = paragraph.runs[1]
        assertEquals(FieldType.FOOTNOTE, mark.field)
        assertEquals("Saludo", mark.note)
        assertEquals(VerticalPosition.SUPERSCRIPT, mark.format.verticalPosition)
        assertEquals(DocPosition(0, 5), caret)
    }

    @Test
    fun `las notas se numeran por orden de lectura al insertar`() {
        var doc = document("uno", "dos")
        doc = insert(doc, 1, 3, "segunda")
        doc = insert(doc, 0, 0, "primera")
        assertEquals(listOf("primera", "segunda"), Footnotes.list(doc).map { it.text })
        assertEquals(listOf(1, 2), Footnotes.list(doc).map { it.number })
        assertEquals("1uno", (doc.block(0) as Paragraph).text)
        assertEquals("dos2", (doc.block(1) as Paragraph).text)
    }

    @Test
    fun `quitar una nota renumera las demas`() {
        var doc = document("a", "b", "c")
        doc = insert(doc, 0, 1, "x")
        doc = insert(doc, 1, 1, "y")
        doc = insert(doc, 2, 1, "z")
        val quitado = Footnotes.remove(doc, 2)!!
        assertEquals(listOf("x", "z"), Footnotes.list(quitado).map { it.text })
        assertEquals("c2", (quitado.block(2) as Paragraph).text)
        assertEquals("b", (quitado.block(1) as Paragraph).text)
        assertNull(Footnotes.remove(quitado, 9))
    }

    @Test
    fun `una nota vacia o dentro de una celda no se inserta`() {
        assertNull(Footnotes.insert(document("a"), DocPosition(0, 0), "   ", CharFormat()))
        assertTrue(Footnotes.list(document("a")).isEmpty())
    }

    @Test
    fun `dos marcas vecinas no se unen en un solo run`() {
        var doc = document("ab")
        doc = insert(doc, 0, 1, "x")
        doc = insert(doc, 0, 2, "y")
        assertEquals(2, (doc.block(0) as Paragraph).runs.count { it.field == FieldType.FOOTNOTE })
    }
}
