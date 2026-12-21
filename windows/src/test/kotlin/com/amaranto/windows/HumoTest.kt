package com.amaranto.windows

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Density
import com.amaranto.core.docx.DocxReader
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HumoTest {
    private val demo = File(System.getProperty("demo"))

    @Test
    fun abreEditaGuardaYVuelveAAbrir() {
        val sesion = Sesion()
        sesion.abrir(demo)
        assertTrue(sesion.hojas.pages.isNotEmpty())
        sesion.seleccionar(Selection(DocPosition(0, 0)))
        sesion.escribir("Hola ")
        assertTrue(sesion.modificado)
        val copia = File.createTempFile("prueba", ".docx")
        sesion.guardar(copia)
        val texto = DocxReader.read(copia.readBytes()).document.paragraphAt(DocPosition(0, 0))!!.text
        assertTrue(texto.startsWith("Hola "))
    }

    @Test
    fun escribirEnUnDocumentoNuevo() {
        val sesion = Sesion()
        sesion.escribir("Amaranto 😀 en Windows")
        sesion.moverLado(-1, extender = true)
        assertEquals("s", sesion.textoSeleccionado())
        sesion.ejecutar("formato.negrita")
        assertTrue(sesion.hojas.caret(sesion.seleccion.focus) != null)
    }

    @Test
    fun dibujaLaVentana() {
        val sesion = Sesion()
        sesion.abrir(demo)
        val escena = ImageComposeScene(1200, 820, Density(1f)) {
            App(sesion, 1f, {}, FocusRequester(), Acciones())
        }
        try {
            escena.render()
            val png = escena.render(1_000_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(System.getProperty("captura")).writeBytes(png)
        } finally {
            escena.close()
        }
    }
}
