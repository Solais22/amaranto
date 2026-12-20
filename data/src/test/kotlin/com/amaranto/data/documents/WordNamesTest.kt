package com.amaranto.data.documents

import com.amaranto.data.word.WordNames
import kotlin.test.Test
import kotlin.test.assertEquals

class WordNamesTest {

    @Test
    fun elNombreDeArchivoSeLimpia() {
        assertEquals("Informe 2026.docx", WordNames.fileName("Informe 2026"))
        assertEquals("a-b-c- d.docx", WordNames.fileName("a/b\\c: d"))
        assertEquals("oculto.docx", WordNames.fileName("..oculto"))
        assertEquals("Documento.docx", WordNames.fileName("   "))
        assertEquals(105, WordNames.fileName("x".repeat(500)).length)
    }

    @Test
    fun elNombreDelDocumentoSaleDelArchivo() {
        assertEquals("Carta", WordNames.title("Carta.DOCX"))
        assertEquals("notas", WordNames.title("notas.txt"))
        assertEquals("diario", WordNames.title("diario.MD"))
        assertEquals("notas.pdf", WordNames.title("notas.pdf"))
        assertEquals("carta", WordNames.title("carta.odt"))
        assertEquals("oficio", WordNames.title("oficio.DOC"))
        assertEquals("informe", WordNames.title("informe.rtf"))
        assertEquals("pagina", WordNames.title("pagina.html"))
        assertEquals("notas.md", WordNames.fileName("notas", ".md"))
        assertEquals(true, WordNames.isText("a.txt"))
        assertEquals(true, WordNames.isMarkdown("a.markdown"))
        assertEquals(false, WordNames.isText("a.docx"))
        assertEquals("Documento importado", WordNames.title(".docx"))
        assertEquals("Documento importado", WordNames.title(null))
    }
}
