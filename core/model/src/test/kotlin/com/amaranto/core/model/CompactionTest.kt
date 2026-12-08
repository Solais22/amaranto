package com.amaranto.core.model

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.style.CharFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CompactionTest {

    private fun cellOf(text: String, size: Int = 11) =
        TableCell(listOf(Paragraph(listOf(Run(text, CharFormat(bold = size > 11))))))

    @Test
    fun `compartir no cambia el contenido del documento`() {
        val table = Table(listOf(1000, 1000), listOf(TableRow(listOf(cellOf("a"), cellOf("b")))))
        val paragraph = Paragraph(listOf(Run("uno", CharFormat(bold = true)), Run("dos")))
        val pool = ModelPool()
        assertEquals(table, pool.block(table))
        assertEquals(paragraph, pool.block(paragraph))
    }

    @Test
    fun `los formatos iguales pasan a ser el mismo objeto`() {
        val pool = ModelPool()
        val first = pool.paragraph(Paragraph(listOf(Run("a", CharFormat(bold = true)))))
        val second = pool.paragraph(Paragraph(listOf(Run("b", CharFormat(bold = true)))))
        assertSame(first.runs[0].format, second.runs[0].format)
        assertSame(first.properties, second.properties)
        assertSame(first.runs[0].annotations, second.runs[0].annotations)
    }

    @Test
    fun `las celdas de una tabla comparten bordes y formato`() {
        val pool = ModelPool()
        val table = pool.table(
            Table(listOf(500, 500), List(3) { TableRow(listOf(cellOf("x$it"), cellOf("y$it"))) }),
        )
        val cells = table.rows.flatMap { it.cells }
        assertTrue(cells.all { it.borders === cells[0].borders })
        val formats = cells.map { (it.blocks[0] as Paragraph).runs[0].format }
        assertTrue(formats.all { it === formats[0] })
    }

    @Test
    fun `un parrafo ya compartido se devuelve tal cual`() {
        val pool = ModelPool()
        val once = pool.paragraph(Paragraph(listOf(Run("a"), Run("b", CharFormat(italic = true)))))
        assertSame(once, pool.paragraph(once))
    }

    @Test
    fun `los formatos distintos siguen siendo distintos`() {
        val pool = ModelPool()
        val a = pool.paragraph(Paragraph(listOf(Run("a", CharFormat(bold = true)))))
        val b = pool.paragraph(Paragraph(listOf(Run("b", CharFormat(italic = true)))))
        assertEquals(true, a.runs[0].format.bold)
        assertEquals(null, a.runs[0].format.italic)
        assertEquals(true, b.runs[0].format.italic)
        assertEquals(null, b.runs[0].format.bold)
    }

    @Test
    fun `el texto y la longitud de un parrafo se calculan una vez y dan lo mismo`() {
        val paragraph = Paragraph(listOf(Run("ho"), Run("la 😀", CharFormat(bold = true))))
        assertEquals("hola 😀", paragraph.text)
        assertEquals(6, paragraph.length)
        assertSame(paragraph.text, paragraph.text)
        assertEquals(6, paragraph.length)
        assertEquals(0, Paragraph().length)
        assertEquals("", Paragraph().text)
    }
}
