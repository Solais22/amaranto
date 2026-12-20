package com.amaranto.core.docx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** `datos.xlsx` lo guardó openpyxl con texto propio: dos hojas, fechas, un lógico, una fórmula y una fila vacía. */
class XlsxReaderTest {
    private val file = checkNotNull(javaClass.getResourceAsStream("/datos.xlsx")) { "falta datos.xlsx" }.use { it.readBytes() }

    @Test
    fun `lee la primera hoja con sus encabezados`() {
        val table = XlsxReader.read(file)
        assertEquals(listOf("Nombre", "Ciudad", "Edad", "Ingreso", "Saldo", "Activo"), table.headers)
        assertEquals(3, table.size)
    }

    @Test
    fun `textos números fechas y lógicos salen legibles`() {
        val rows = XlsxReader.read(file).rows
        assertEquals(listOf("Ana López", "Morelia", "31", "15/03/2020", "0.3", "Sí"), rows[0])
        assertEquals(listOf("Luis", "Mérida, Yuc.", "", "31/12/2021 18:30", "1234.5", "No"), rows[1])
    }

    @Test
    fun `salta filas vacías y completa celdas sin valor`() {
        val third = XlsxReader.read(file).rows[2]
        assertEquals("Eva", third[0])
        assertEquals("Puebla", third[1])
        assertEquals(6, third.size)
    }

    @Test
    fun `rechaza archivos que no son libros de Excel`() {
        assertFailsWith<DocxException> { XlsxReader.read("hola".toByteArray()) }
        assertFailsWith<DocxException> { XlsxReader.read(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0, 0)) }
    }
}
