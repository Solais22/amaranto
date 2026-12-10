package com.amaranto.core.model

import com.amaranto.core.model.list.ListKind
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.list.NumberFormat
import com.amaranto.core.model.list.Numbering
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.NumberingRef
import com.amaranto.core.model.style.ParagraphProperties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ListLabelsTest {
    private fun item(numId: Int, level: Int = 0) =
        paragraph("x").copy(properties = ParagraphProperties(numbering = NumberingRef(numId, level)))

    private fun labels(numbering: Numbering, vararg items: com.amaranto.core.model.block.Paragraph) =
        ListLabels.compute(Document(listOf(Section(items.toList())), numbering = numbering)).values.toList()

    @Test
    fun `numeracion con niveles que se reinician`() {
        val (numbering, id) = Numbering().addList(ListKind.DECIMAL)
        val result = labels(numbering, item(id), item(id, 1), item(id, 1), item(id), item(id, 1), item(id, 2))
        assertEquals(listOf("1.", "a.", "b.", "2.", "a.", "i."), result)
    }

    @Test
    fun `reinicio y valor inicial`() {
        val (first, id) = Numbering().addList(ListKind.DECIMAL)
        val (numbering, restarted) = first.restart(id, 0, 5)
        val result = labels(numbering, item(id), item(restarted), item(restarted), paragraph("fuera"), item(restarted))
        assertEquals(listOf("1.", "5.", "6.", "7."), result)
        assertFailsWith<IllegalArgumentException> { numbering.restart(99, 0, 1) }
    }

    @Test
    fun `vinetas, letras y listas independientes`() {
        val (a, bullets) = Numbering().addList(ListKind.BULLET)
        val (numbering, letters) = a.addList(ListKind.LOWER_LETTER)
        val result = labels(numbering, item(bullets), item(letters), item(bullets, 1), item(letters), item(0), item(77))
        assertEquals(listOf("•", "a)", "◦", "b)"), result)
        assertEquals(ListKind.BULLET, numbering.kindOf(bullets))
        assertEquals(ListKind.LOWER_LETTER, numbering.kindOf(letters))
        assertNull(numbering.kindOf(42))
        assertNull(numbering.level(NumberingRef(42)))
        assertEquals(1440, numbering.level(NumberingRef(bullets, 1))!!.indentStart)
    }

    @Test
    fun `formatos numericos`() {
        assertEquals("aa", ListLabels.format(27, NumberFormat.LOWER_LETTER))
        assertEquals("B", ListLabels.format(2, NumberFormat.UPPER_LETTER))
        assertEquals("MCMXCIV", ListLabels.format(1994, NumberFormat.UPPER_ROMAN))
        assertEquals("xiv", ListLabels.format(14, NumberFormat.LOWER_ROMAN))
        assertEquals("0", ListLabels.format(0, NumberFormat.LOWER_LETTER))
        assertEquals("5000", ListLabels.format(5000, NumberFormat.UPPER_ROMAN))
        assertEquals("3", ListLabels.format(3, NumberFormat.DECIMAL))
    }

    @Test
    fun `lista de esquema numera 1, 1-1, 1-1-1`() {
        val (numbering, id) = Numbering().addList(ListKind.OUTLINE)
        val result = labels(numbering, item(id), item(id, 1), item(id, 2), item(id, 1), item(id), item(id, 1))
        assertEquals(listOf("1.", "1.1.", "1.1.1.", "1.2.", "2.", "2.1."), result)
        assertEquals(ListKind.OUTLINE, numbering.kindOf(id))
    }

    @Test
    fun `cambiar el formato de un nivel no toca los demas`() {
        val (base, id) = Numbering().addList(ListKind.DECIMAL)
        val numbering = base.withLevelFormat(id, 1, NumberFormat.LOWER_LETTER, "%2)")!!
        val result = labels(numbering, item(id), item(id, 1), item(id, 1), item(id))
        assertEquals(listOf("1.", "a)", "b)", "2."), result)
        assertNull(base.withLevelFormat(99, 0, NumberFormat.DECIMAL, "%1."))
    }
}
