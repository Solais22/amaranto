package com.amaranto.core.model.references

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.document
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BookmarksTest {

    private fun range(block: Int, from: Int, to: Int) = DocRange(DocPosition(block, from), DocPosition(block, to))

    @Test
    fun `un marcador cubre el texto y se encuentra por nombre`() {
        val doc = Bookmarks.set(document("uno dos tres", "cuatro"), range(0, 4, 7), "  Mi   marcador ")!!
        assertEquals(listOf(Bookmarks.Entry("Mi marcador", DocPosition(0, 4))), Bookmarks.list(doc))
        assertEquals(DocPosition(0, 4), Bookmarks.find(doc, "Mi marcador"))
        assertEquals("uno dos tres", (doc.block(0) as Paragraph).text)
    }

    @Test
    fun `poner el mismo nombre en otro sitio lo mueve`() {
        var doc = Bookmarks.set(document("uno dos", "tres cuatro"), range(0, 0, 3), "A")!!
        doc = Bookmarks.set(doc, range(1, 5, 11), "A")!!
        assertEquals(listOf(Bookmarks.Entry("A", DocPosition(1, 5))), Bookmarks.list(doc))
    }

    @Test
    fun `quitar deja el texto y renombra no hace falta`() {
        val doc = Bookmarks.set(document("uno dos"), range(0, 0, 3), "A")!!
        val sin = Bookmarks.remove(doc, "A")
        assertEquals(emptyList(), Bookmarks.list(sin))
        assertEquals("uno dos", (sin.block(0) as Paragraph).text)
        assertEquals(sin, Bookmarks.remove(sin, "B"))
    }

    @Test
    fun `rangos vacios, de varios parrafos o nombres invalidos se rechazan`() {
        val doc = document("uno", "dos")
        assertNull(Bookmarks.set(doc, range(0, 1, 1), "A"))
        assertNull(Bookmarks.set(doc, DocRange(DocPosition(0, 0), DocPosition(1, 2)), "A"))
        assertNull(Bookmarks.set(doc, range(0, 0, 2), "   "))
        assertNull(Bookmarks.set(doc, range(0, 0, 2), "x".repeat(Bookmarks.MaxNameLength + 1)))
    }

    @Test
    fun `el marcador sigue al texto cuando se escribe antes`() {
        var doc = Bookmarks.set(document("uno dos"), range(0, 4, 7), "A")!!
        val paragraph = doc.block(0) as Paragraph
        doc = doc.replaceBlock(0, paragraph.replaceRange(0, 0, listOf(com.amaranto.core.model.block.Run("xx "))))
        assertEquals(DocPosition(0, 7), Bookmarks.find(doc, "A"))
    }
}
