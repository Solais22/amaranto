package com.amaranto.core.model

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.review.AccessibilityChecker
import com.amaranto.core.model.review.AccessibilityRule
import com.amaranto.core.model.review.RunAnnotations
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AccessibilityCheckerTest {

    private fun doc(vararg blocks: com.amaranto.core.model.block.Block) =
        Document(listOf(Section(blocks.toList())))

    private fun rules(document: Document) = AccessibilityChecker.check(document).map { it.rule }

    private fun para(text: String, format: CharFormat = CharFormat(), annotations: RunAnnotations = RunAnnotations.NONE) =
        Paragraph(listOf(Run(text, format, annotations = annotations)))

    @Test
    fun `un documento sencillo no tiene problemas`() {
        assertTrue(AccessibilityChecker.check(doc(para("Hola"))).isEmpty())
    }

    @Test
    fun `una imagen sin texto alternativo es un error`() {
        val found = AccessibilityChecker.check(doc(Image("m", 100, 100)))
        assertEquals(listOf(AccessibilityRule.IMAGE_WITHOUT_ALT), found.map { it.rule })
        assertTrue(AccessibilityChecker.check(doc(Image("m", 100, 100, altText = "Un gato"))).isEmpty())
    }

    @Test
    fun `una tabla de varias filas necesita encabezado`() {
        fun table(header: Boolean) = Table(
            listOf(1000),
            List(3) { r -> TableRow(listOf(TableCell(listOf(Paragraph()))), isHeader = header && r == 0) },
        )
        assertTrue(AccessibilityRule.TABLE_WITHOUT_HEADER in rules(doc(table(false))))
        assertTrue(AccessibilityRule.TABLE_WITHOUT_HEADER !in rules(doc(table(true))))
    }

    @Test
    fun `una imagen dentro de una celda tambien se revisa`() {
        val table = Table(listOf(1000), listOf(TableRow(listOf(TableCell(listOf(Image("m", 10, 10)))), isHeader = true)))
        assertTrue(AccessibilityRule.IMAGE_WITHOUT_ALT in rules(doc(table)))
    }

    @Test
    fun `tres parrafos vacios seguidos se avisan una vez`() {
        val found = rules(doc(para("a"), Paragraph(), Paragraph(), Paragraph(), Paragraph(), para("b")))
        assertEquals(1, found.count { it == AccessibilityRule.EMPTY_SPACING })
        assertTrue(AccessibilityRule.EMPTY_SPACING !in rules(doc(para("a"), Paragraph(), Paragraph(), para("b"))))
    }

    @Test
    fun `el contraste se calcula como en WCAG`() {
        assertEquals(21.0, AccessibilityChecker.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, AccessibilityChecker.contrast(0xFF777777.toInt(), 0xFF777777.toInt()), 0.001)
    }

    @Test
    fun `un texto gris claro sobre blanco avisa y uno negro no`() {
        assertTrue(AccessibilityRule.LOW_CONTRAST in rules(doc(para("claro", CharFormat(color = 0xFFCCCCCC.toInt())))))
        assertTrue(AccessibilityRule.LOW_CONTRAST !in rules(doc(para("oscuro", CharFormat(color = 0xFF222222.toInt())))))
    }

    @Test
    fun `un enlace de aqui o con la direccion como texto avisa`() {
        fun link(text: String) = para(text, annotations = RunAnnotations(link = "https://ejemplo.mx"))
        assertTrue(AccessibilityRule.VAGUE_LINK in rules(doc(link("Haz clic aquí"))))
        assertTrue(AccessibilityRule.VAGUE_LINK in rules(doc(link("https://ejemplo.mx/algo"))))
        assertTrue(AccessibilityRule.VAGUE_LINK !in rules(doc(link("Guía de instalación"))))
    }

    @Test
    fun `los titulos deben bajar de uno en uno`() {
        fun title(level: Int, text: String) = Paragraph(listOf(Run(text)), styleId = "Heading$level")
        assertTrue(AccessibilityRule.HEADING_ORDER in rules(doc(title(1, "Uno"), title(3, "Tres"))))
        assertTrue(AccessibilityRule.HEADING_ORDER !in rules(doc(title(1, "Uno"), title(2, "Dos"), title(3, "Tres"))))
        assertTrue(AccessibilityRule.HEADING_ORDER in rules(doc(title(2, "Empieza en dos"))))
    }

    @Test
    fun `un documento largo sin titulos avisa`() {
        val long = para(List(320) { "palabra" }.joinToString(" "))
        assertTrue(AccessibilityRule.NO_HEADINGS in rules(doc(long)))
    }

    @Test
    fun `la letra muy pequena es un consejo`() {
        assertTrue(AccessibilityRule.SMALL_TEXT in rules(doc(para("diminuto", CharFormat(fontSizeHalfPoints = 14)))))
    }
}
