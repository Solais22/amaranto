package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class ShapeMediaTest {
    private val spec = ShapeSpec("RECTANGLE", 0xFF000000.toInt(), null)

    private fun figure(width: Int, height: Int) = Image("forma", width, height, shape = spec)

    private fun documentOf(vararg blocks: com.amaranto.core.model.block.Block) =
        Document(listOf(Section(blocks.toList())))

    private val render: (ShapeSpec, Int, Int) -> ByteArray? = { _, w, h -> "$w x $h".toByteArray() }

    @Test
    fun `cada figura se dibuja a su tamano actual`() {
        val result = ShapeMedia.resolve(documentOf(figure(3000, 1000)), mapOf("forma" to byteArrayOf(1)), render)
        val image = result.document.sections.single().blocks.single() as Image
        assertNotEquals("forma", image.mediaId)
        assertEquals("3000 x 1000", String(result.media.getValue(image.mediaId)))
        // La imagen original sigue disponible por si otra cosa la usa.
        assertEquals(1, result.media.getValue("forma").size)
    }

    @Test
    fun `la misma figura con dos tamanos usa dos imagenes y con el mismo tamano comparte una`() {
        val result = ShapeMedia.resolve(
            documentOf(figure(3000, 1000), figure(3000, 1000), figure(1000, 1000)),
            mapOf("forma" to byteArrayOf(1)),
            render,
        )
        val ids = result.document.sections.single().blocks.map { (it as Image).mediaId }
        assertEquals(ids[0], ids[1])
        assertNotEquals(ids[0], ids[2])
    }

    @Test
    fun `tambien dentro de tablas`() {
        val table = Table(listOf(2000), listOf(TableRow(listOf(TableCell(listOf(figure(500, 400)))))))
        val result = ShapeMedia.resolve(documentOf(table), mapOf("forma" to byteArrayOf(1)), render)
        val inside = (result.document.sections.single().blocks.single() as Table).rows.single().cells.single().blocks.single() as Image
        assertEquals("500 x 400", String(result.media.getValue(inside.mediaId)))
    }

    @Test
    fun `las fotos y los documentos sin figuras no cambian`() {
        val document = documentOf(Paragraph(), Image("foto", 100, 100))
        val result = ShapeMedia.resolve(document, mapOf("foto" to byteArrayOf(2)), render)
        assertSame(document, result.document)
    }

    @Test
    fun `si no se puede dibujar la figura conserva su imagen`() {
        val document = documentOf(figure(100, 100))
        val result = ShapeMedia.resolve(document, mapOf("forma" to byteArrayOf(1))) { _, _, _ -> null }
        assertEquals("forma", (result.document.sections.single().blocks.single() as Image).mediaId)
    }
}
