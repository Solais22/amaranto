package com.amaranto.data.documents

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.io.UnreadableDocumentException
import com.amaranto.core.model.page.Section
import com.amaranto.data.model.TemplateKind
import java.io.File
import java.nio.file.Files
import java.time.Duration
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private class FakeIndex : DocumentIndex {
    private val data = MutableStateFlow<Map<String, DocumentRecord>>(emptyMap())
    override val records: Flow<List<DocumentRecord>> = data.map { it.values.toList() }
    override suspend fun all() = data.value.values.toList()
    override suspend fun find(id: String) = data.value[id]
    override suspend fun put(record: DocumentRecord) {
        data.value = data.value + (record.id to record)
    }
    override suspend fun remove(id: String) {
        data.value = data.value - id
    }
}

private fun document(text: String) = Document(listOf(Section(listOf(Paragraph(listOf(Run(text)))))))

class StoredDocumentRepositoryTest {

    private val directory: File = Files.createTempDirectory("amaranto").toFile()
    private val index = FakeIndex()
    private var time: Instant = Instant.parse("2026-11-30T12:00:00Z")
    private var next = 1

    private fun open() = StoredDocumentRepository(
        index, ContentStore(directory), { time }, { "doc-${next++}" }, Dispatchers.Unconfined,
    )

    private val repository = open()

    @AfterTest
    fun borra() {
        directory.deleteRecursively()
    }

    private suspend fun all() = repository.documents.first()
    private suspend fun trash() = repository.trash.first()

    @Test
    fun loGuardadoSigueAhiAlVolverAAbrirLaApp() = runBlocking {
        val id = repository.create(TemplateKind.Blank)
        repository.saveContent(id, document("Hola"), 3)

        val reopened = open()
        assertEquals(document("Hola"), reopened.content(id))
        assertEquals(3, reopened.documents.first().single().pageCount)
    }

    @Test
    fun losNombresNuevosNoSeRepiten() = runBlocking {
        repository.create(TemplateKind.Blank)
        repository.create(TemplateKind.Blank)
        assertEquals(
            setOf("Documento sin título", "Documento sin título 2"),
            all().map { it.title }.toSet(),
        )
    }

    @Test
    fun laFechaSoloCambiaSiCambiaElContenido() = runBlocking {
        val id = repository.create(TemplateKind.Blank)
        val created = time
        time = created.plusSeconds(60)
        repository.saveContent(id, Document(), 1)
        assertEquals(created, all().single().updatedAt)
        repository.saveContent(id, document("a"), 1)
        assertEquals(time, all().single().updatedAt)
    }

    @Test
    fun duplicarCopiaElContenidoYNoElFavorito() = runBlocking {
        val id = repository.create(TemplateKind.Letter)
        repository.saveContent(id, document("Estimada"), 1)
        repository.setFavorite(id, true)
        repository.duplicate(id)
        val copy = all().single { it.id != id }
        assertEquals("Carta formal (copia)", copy.title)
        assertEquals(false, copy.favorite)
        assertEquals(document("Estimada"), repository.content(copy.id))
    }

    @Test
    fun laPapeleraGuardaRestauraYBorra() = runBlocking {
        val id = repository.create(TemplateKind.Blank)
        repository.deleteForever(id)
        assertEquals(1, all().size, "fuera de la papelera no se borra")

        repository.moveToTrash(id)
        assertTrue(all().isEmpty())
        assertEquals(time, trash().single().trashedAt)

        repository.restore(id)
        assertEquals(id, all().single().id)

        repository.moveToTrash(id)
        repository.deleteForever(id)
        assertTrue(trash().isEmpty())
        assertNull(repository.content(id))
        assertTrue(directory.list().orEmpty().isEmpty())
    }

    @Test
    fun laPapeleraSeVaciaALos30Dias() = runBlocking {
        val old = repository.create(TemplateKind.Blank)
        repository.moveToTrash(old)
        time = time.plus(Duration.ofDays(29))
        val recent = repository.create(TemplateKind.Blank)
        repository.moveToTrash(recent)
        repository.purgeExpired()
        assertEquals(2, trash().size)
        time = time.plus(Duration.ofDays(1))
        repository.purgeExpired()
        assertEquals(listOf(recent), trash().map { it.id })
    }

    @Test
    fun guardarUnDocumentoBorradoNoLoResucita() = runBlocking {
        val id = repository.create(TemplateKind.Blank)
        repository.moveToTrash(id)
        repository.deleteForever(id)
        repository.saveContent(id, document("tarde"), 1)
        assertTrue(all().isEmpty())
        assertTrue(directory.list().orEmpty().isEmpty())
    }

    @Test
    fun unArchivoDanadoOPerdidoSeAvisaYNoSePisa() = runBlocking {
        val id = repository.create(TemplateKind.Blank)
        val file = File(directory, "$id.amd")
        file.writeText("basura")
        assertFailsWith<UnreadableDocumentException> { repository.content(id) }
        assertEquals("basura", file.readText())
        file.delete()
        assertFailsWith<UnreadableDocumentException> { repository.content(id) }
        Unit
    }

    @Test
    fun variosCambiosALaVezNoSePisan() = runBlocking {
        val repository = StoredDocumentRepository(index, ContentStore(directory), { time }, { "doc-${next++}" })
        val id = repository.create(TemplateKind.Blank)
        listOf(
            async { repository.rename(id, "Nuevo nombre") },
            async { repository.setFavorite(id, true) },
            async { repository.saveContent(id, document("x"), 2) },
        ).awaitAll()
        val summary = repository.documents.first().single()
        assertEquals("Nuevo nombre", summary.title)
        assertEquals(true, summary.favorite)
        assertEquals(2, summary.pageCount)
    }

    @Test
    fun leeUnaSolaImagenSinCargarLasDemas() = runBlocking {
        val id = repository.add("Carta", document("Hola"), mapOf("a.png" to byteArrayOf(1), "b.png" to byteArrayOf(2, 3)))

        assertEquals(listOf(2, 3), repository.mediaItem(id, "b.png")!!.map { it.toInt() })
        assertNull(repository.mediaItem(id, "no-existe.png"))
        assertNull(repository.mediaItem(id, "../b.png"))
    }

    @Test
    fun loImportadoGuardaSusImagenesYLasCopiaAlDuplicar() = runBlocking {
        val media = mapOf("foto.png" to byteArrayOf(1, 2, 3))
        val id = repository.add("Carta", document("Hola"), media)
        val second = repository.add("Carta", document("Hola"), emptyMap())

        assertEquals(document("Hola"), open().content(id))
        assertEquals(listOf(1, 2, 3), open().media(id).getValue("foto.png").map { it.toInt() })
        assertEquals(setOf("Carta", "Carta 2"), all().map { it.title }.toSet())
        assertTrue(repository.media(second).isEmpty())

        repository.duplicate(id)
        val copy = all().single { it.title == "Carta (copia)" }.id
        repository.moveToTrash(id)
        repository.deleteForever(id)
        assertTrue(repository.media(id).isEmpty())
        assertEquals(setOf("foto.png"), repository.media(copy).keys)
    }

    @Test
    fun unNombreDeImagenPeligrosoNoDejaRestos() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            repository.add("Mala", document("x"), mapOf("../fuera" to byteArrayOf(1)))
        }
        assertTrue(all().isEmpty())
        assertTrue(directory.walk().none { it.isFile })
    }

}
