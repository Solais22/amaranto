package com.amaranto.data.documents

import com.amaranto.core.model.Document
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserTemplatesTest {
    private val templates = UserTemplates(Files.createTempDirectory("plantillas").toFile())

    @Test
    fun `guarda con sus imagenes y la vuelve a leer`() {
        val saved = templates.save(" Carta ", Document(), mapOf("foto.png" to byteArrayOf(1, 2)))
        assertEquals(listOf("Carta"), templates.list().map { it.name })
        val (content, media) = templates.load(saved.id)!!
        assertEquals(Document(), content)
        assertContentEquals(byteArrayOf(1, 2), media.getValue("foto.png"))
    }

    @Test
    fun `el mismo nombre la sustituye y borrar la quita`() {
        val first = templates.save("Carta", Document(), emptyMap())
        val second = templates.save("Carta", Document(), emptyMap())
        assertEquals(listOf(second), templates.list())
        assertNull(templates.load(first.id))
        templates.delete(second.id)
        assertEquals(emptyList(), templates.list())
    }
}
