package com.amaranto.data.documents

import com.amaranto.data.model.TemplateKind
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class FreshDocumentsTest {
    @Test
    fun `un documento nuevo se abre listo para escribir una sola vez`() {
        FreshDocuments.mark("a")
        assertTrue(FreshDocuments.consume("a"))
        assertFalse(FreshDocuments.consume("a"))
    }

    @Test
    fun `un documento que ya existia no es nuevo`() {
        assertFalse(FreshDocuments.consume("no-existe"))
    }

    @Test
    fun `crear desde una plantilla marca el documento como nuevo`() = runBlocking {
        val repository = InMemoryDocumentRepository()
        val id = repository.create(TemplateKind.Blank)
        assertTrue(FreshDocuments.consume(id))
    }
}
