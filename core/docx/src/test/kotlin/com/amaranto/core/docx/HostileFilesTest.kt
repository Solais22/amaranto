package com.amaranto.core.docx

import com.amaranto.core.model.block.Table
import com.amaranto.core.model.io.DocumentCodec
import org.junit.Test
import java.util.zip.ZipInputStream
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Un archivo descargado puede venir roto o ser malintencionado. */
class HostileFilesTest {

    private fun rejected(bytes: ByteArray): String =
        assertFailsWith<DocxException> { DocxReader.read(bytes) }.message.orEmpty()

    @Test
    fun loQueNoEsWordSeRechazaConUnMensajeClaro() {
        assertTrue("No es un archivo de Word" in rejected(ByteArray(0)))
        assertTrue("No es un archivo de Word" in rejected("hola".toByteArray()))
        val old = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0, 0)
        assertTrue("contraseña" in rejected(old))
        rejected(Samples.zip("hoja.xml" to "<a/>"))
        rejected(Samples.zip("word/document.xml" to "<otro/>"))
        rejected(Samples.zip("word/document.xml" to "<sin cerrar"))
        val whole = Samples.docx("<w:p><w:r><w:t>${"texto ".repeat(500)}</w:t></w:r></w:p>")
        rejected(whole.copyOf(whole.size / 3))
    }

    @Test
    fun lasDeclaracionesDeEntidadesSeRechazan() {
        val attack = """<?xml version="1.0"?><!DOCTYPE x [<!ENTITY a SYSTEM "file:///etc/passwd">]><x>&a;</x>"""
        assertTrue("no permitido" in rejected(Samples.zip("word/document.xml" to attack)))
    }

    @Test
    fun unXmlDemasiadoProfundoSeRechaza() {
        val deep = "<w:sdt><w:sdtContent>".repeat(5_000) + "</w:sdtContent></w:sdt>".repeat(5_000)
        assertTrue("complejo" in rejected(Samples.docx(deep)))
    }

    @Test
    fun unaParteQueCreceDemasiadoSeRechaza() {
        // 401 MB de espacios: el zip pesa muy poco, pero al abrirlo pasa del límite de una parte.
        val file = LargeSamples.zipOfRepeated("word/document.xml", " ", 401L * 1024 * 1024)
        assertTrue(file.size < 2_000_000)
        assertTrue("demasiado grande" in rejected(file))
    }

    @Test
    fun unaTablaDesmesuradaNoAgotaLaMemoria() {
        val cell = """<w:tc><w:tcPr><w:gridSpan w:val="2000000000"/></w:tcPr><w:p/></w:tc>"""
        rejected(Samples.docx("<w:tbl><w:tr>$cell$cell</w:tr></w:tbl>"))
        val one = DocxReader.read(Samples.docx("<w:tbl><w:tr>$cell</w:tr></w:tbl>"))
        assertEquals(500, (one.document.blocks.first() as Table).columnCount)
    }

    @Test
    fun lasRutasDeLasImagenesNoSalenDeSuCarpeta() {
        val body = """<w:p><w:r><w:drawing><wp:inline><a:blip r:embed="rId1"/></wp:inline></w:drawing></w:r></w:p>"""
        val rels = """<Relationships><Relationship Id="rId1" Type="x/image" Target="../../../..\..\.oculto name"/></Relationships>"""
        val file = Samples.zip(
            "word/document.xml" to Samples.part("w:document", "<w:body>$body</w:body>"),
            "word/_rels/document.xml.rels" to rels,
            "..\\..\\.oculto name" to "x",
        )
        val result = DocxReader.read(file)
        assertTrue(result.media.keys.all { id -> id.matches(Regex("[A-Za-z0-9_-][A-Za-z0-9._-]*")) })
        assertEquals(1, result.media.size)
    }

    /** Cambia al azar un archivo válido: o se lee, o se rechaza con [DocxException]. */
    @Test
    fun ningunCambioAlAzarProvocaOtroError() {
        val source = sample()
        val entries = LinkedHashMap<String, String>()
        ZipInputStream(source.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        val random = Random(7)
        val number = Regex("\"[0-9A-Fa-f]+\"")
        val values = listOf("\"-1\"", "\"0\"", "\"999999999999\"", "\"2147483647\"", "\"x\"", "\"\"", "\"1\"", "\"63\"")
        val tags = Regex("<[^<>]+/>")
        repeat(1_500) {
            val changed = LinkedHashMap(entries)
            val name = changed.keys.filter { it.endsWith(".xml") || it.endsWith(".rels") }.random(random)
            var xml = changed.getValue(name)
            repeat(random.nextInt(1, 6)) {
                when (random.nextInt(4)) {
                    0 -> number.findAll(xml).toList().randomOrNull(random)
                        ?.let { found -> xml = xml.replaceRange(found.range, values.random(random)) }
                    1 -> tags.findAll(xml).toList().randomOrNull(random)
                        ?.let { found -> xml = xml.removeRange(found.range) }
                    2 -> tags.findAll(xml).toList().randomOrNull(random)?.let { found ->
                        val at = tags.findAll(xml).toList().random(random).range.first
                        xml = xml.substring(0, at) + found.value + xml.substring(at)
                    }
                    else -> if (xml.length > 10) {
                        val at = random.nextInt(xml.length - 5)
                        if (random.nextBoolean()) xml = xml.removeRange(at, at + random.nextInt(1, 5))
                    }
                }
            }
            changed[name] = xml
            val file = Samples.zip(*changed.map { it.key to it.value }.toTypedArray())
            try {
                val read = DocxReader.read(file)
                // Lo leído siempre se puede guardar, en la app y como Word.
                DocumentCodec.decode(DocumentCodec.encode(read.document))
                DocxWriter.write(read.document, read.media)
            } catch (expected: DocxException) {
                // Rechazado con un mensaje para la persona.
            }
        }
    }

    private fun sample(): ByteArray = DocxWriter.write(SampleDocument.rich(), mapOf("foto.png" to byteArrayOf(1, 2, 3)))
}
