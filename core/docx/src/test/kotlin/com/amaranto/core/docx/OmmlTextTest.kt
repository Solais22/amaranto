package com.amaranto.core.docx

import kotlin.test.Test
import kotlin.test.assertEquals

class OmmlTextTest {

    private fun node(name: String, vararg children: XmlNode, attributes: Map<String, String> = emptyMap()) =
        XmlNode(name, attributes).also { it.children.addAll(children) }

    private fun t(text: String): XmlNode {
        val run = XmlNode("m:r", emptyMap())
        val content = XmlNode("m:t", emptyMap())
        content.append(text.toCharArray(), 0, text.length)
        run.children.add(content)
        return run
    }

    private fun e(vararg children: XmlNode) = node("m:e", *children)

    @Test
    fun `una fraccion se escribe con barra y agrupa lo compuesto`() {
        val fraccion = node("m:f", node("m:num", t("a+b")), node("m:den", t("c")))
        assertEquals("(a+b)/c", OmmlText.of(node("m:oMath", fraccion)))
    }

    @Test
    fun `los exponentes usan letras pequenas cuando se puede`() {
        val cuadrado = node("m:sSup", e(t("x")), node("m:sup", t("2")))
        val raro = node("m:sSup", e(t("x")), node("m:sup", t("a+b")))
        assertEquals("x²", OmmlText.of(cuadrado))
        assertEquals("x^(a+b)", OmmlText.of(raro))
    }

    @Test
    fun `los indices usan letras pequenas y si no un guion bajo`() {
        assertEquals("x₁", OmmlText.of(node("m:sSub", e(t("x")), node("m:sub", t("1")))))
        assertEquals("x_i", OmmlText.of(node("m:sSub", e(t("x")), node("m:sub", t("i")))))
    }

    @Test
    fun `raiz cuadrada y cubica`() {
        assertEquals("√(x+1)", OmmlText.of(node("m:rad", node("m:deg"), e(t("x+1")))))
        assertEquals("∛(8)", OmmlText.of(node("m:rad", node("m:deg", t("3")), e(t("8")))))
    }

    @Test
    fun `una sumatoria lleva sus limites`() {
        val simbolo = node("m:naryPr", node("m:chr", attributes = mapOf("m:val" to "∑")))
        val suma = node("m:nary", simbolo, node("m:sub", t("i=1")), node("m:sup", t("n")), e(t("i")))
        assertEquals("∑_(i=1)^n i", OmmlText.of(suma))
    }

    @Test
    fun `delimitadores y matrices`() {
        val llaves = node(
            "m:d",
            node("m:dPr", node("m:begChr", attributes = mapOf("m:val" to "[")), node("m:endChr", attributes = mapOf("m:val" to "]"))),
            e(t("a")),
            e(t("b")),
        )
        assertEquals("[a|b]", OmmlText.of(llaves))
        val matriz = node("m:m", node("m:mr", e(t("1")), e(t("2"))), node("m:mr", e(t("3")), e(t("4"))))
        assertEquals("[1 2; 3 4]", OmmlText.of(matriz))
    }
}

class NestedTableTest {
    @Test
    fun `una tabla dentro de una celda queda como una linea por fila`() {
        val dentro = """<w:tbl><w:tblGrid><w:gridCol w:w="1000"/><w:gridCol w:w="1000"/></w:tblGrid>
            <w:tr><w:tc><w:p><w:r><w:t>A1</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>B1</w:t></w:r></w:p></w:tc></w:tr>
            <w:tr><w:tc><w:p><w:r><w:t>A2</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>B2</w:t></w:r></w:p></w:tc></w:tr></w:tbl>"""
        val fuera = """<w:tbl><w:tblGrid><w:gridCol w:w="4000"/></w:tblGrid><w:tr><w:tc><w:p><w:r><w:t>Antes</w:t></w:r></w:p>$dentro<w:p/></w:tc></w:tr></w:tbl><w:p/>"""
        val import = DocxReader.read(Samples.docx(fuera))
        val tabla = import.document.block(0) as com.amaranto.core.model.block.Table
        val textos = tabla.rows[0].cells[0].blocks.filterIsInstance<com.amaranto.core.model.block.Paragraph>().map { it.text }
        assertEquals(listOf("Antes", "A1 | B1", "A2 | B2"), textos)
    }
}
