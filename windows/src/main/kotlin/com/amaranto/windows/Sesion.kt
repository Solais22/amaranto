package com.amaranto.windows

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.amaranto.core.docx.DocxReader
import com.amaranto.core.docx.DocxWriter
import com.amaranto.core.engine.Editor
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.LayoutEngine
import com.amaranto.core.model.Document
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.Selection
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.jetbrains.skia.Image as SkiaImage

/** El documento abierto. Todo se usa desde el hilo de la interfaz. */
class Sesion {
    private var motor = LayoutEngine(Medidor())
    private var editor = Editor(Document())
    private var medios: Map<String, ByteArray> = emptyMap()
    private val imagenes = HashMap<String, ImageBitmap?>()
    private var guardado = editor.state.document
    private var columna: Float? = null

    var archivo: File? by mutableStateOf(null)
        private set
    var hojas: DocumentLayout by mutableStateOf(motor.layout(editor.state.document))
        private set
    var seleccion: Selection by mutableStateOf(editor.state.selection)
        private set

    /** Lo que el archivo abierto traía y Amaranto no puede conservar. */
    var perdidas: List<String> by mutableStateOf(emptyList())
        private set

    val modificado: Boolean get() = hojas.document !== guardado

    private fun refrescar() {
        if (hojas.document !== editor.state.document) hojas = motor.layout(editor.state.document)
        seleccion = editor.state.selection
    }

    fun ejecutar(id: String, args: CommandArgs = CommandArgs.None) {
        columna = null
        editor.execute(id, args)
        refrescar()
    }

    fun escribir(texto: String) = ejecutar("edicion.escribirTexto", CommandArgs.Text(texto))

    fun seleccionar(nueva: Selection) = ejecutar("seleccion.fijar", CommandArgs.Select(nueva))

    fun mover(destino: DocPosition, extender: Boolean) =
        seleccionar(Selection(if (extender) seleccion.anchor else destino, destino))

    fun moverVertical(direccion: Int, extender: Boolean) {
        val paso = hojas.moveVertically(seleccion.focus, direccion, columna) ?: return
        mover(paso.position, extender)
        columna = paso.goalX
    }

    /** Un carácter a la izquierda (-1) o a la derecha (+1), pasando al párrafo de al lado. */
    fun moverLado(direccion: Int, extender: Boolean) {
        val actual = seleccion.focus
        val documento = hojas.document
        val largo = documento.paragraphAt(actual)?.length ?: 1
        val offset = actual.offset + direccion
        val destino = when {
            offset in 0..largo -> actual.copy(offset = offset)
            // Dentro de una tabla se usan las flechas verticales para cambiar de celda.
            actual.cell != null -> return
            direccion < 0 && actual.blockIndex > 0 ->
                DocPosition(actual.blockIndex - 1, documento.block(actual.blockIndex - 1).positionLength)
            direccion > 0 && actual.blockIndex < documento.blockCount - 1 -> DocPosition(actual.blockIndex + 1, 0)
            else -> return
        }
        mover(destino, extender)
    }

    /** El texto seleccionado, para el portapapeles de Windows. */
    fun textoSeleccionado(): String {
        if (seleccion.isCollapsed) return ""
        val documento = hojas.document
        val desde = seleccion.start
        val hasta = seleccion.end
        if (desde.cell != null || hasta.cell != null) {
            val parrafo = documento.paragraphAt(desde) ?: return ""
            if (!desde.inSameContainer(hasta) || desde.localIndex != hasta.localIndex) return ""
            return trozo(parrafo.text, desde.offset, hasta.offset)
        }
        return (desde.blockIndex..hasta.blockIndex).joinToString("\n") { i ->
            val texto = documento.paragraphAt(DocPosition(i, 0))?.text.orEmpty()
            val inicio = if (i == desde.blockIndex) desde.offset else 0
            val fin = if (i == hasta.blockIndex) hasta.offset else texto.codePointCount(0, texto.length)
            trozo(texto, inicio, fin)
        }
    }

    private fun trozo(texto: String, desde: Int, hasta: Int): String {
        val total = texto.codePointCount(0, texto.length)
        val a = texto.offsetByCodePoints(0, desde.coerceIn(0, total))
        val b = texto.offsetByCodePoints(0, hasta.coerceIn(0, total))
        return texto.substring(a, maxOf(a, b))
    }

    fun imagen(id: String): ImageBitmap? = imagenes.getOrPut(id) {
        medios[id]?.let { datos ->
            runCatching { SkiaImage.makeFromEncoded(datos).toComposeImageBitmap() }.getOrNull()
        }
    }

    fun nuevo() = cargar(Document(), emptyMap(), emptyList(), null)

    fun abrir(origen: File) {
        val leido = DocxReader.read(origen.readBytes())
        cargar(leido.document, leido.media, leido.losses, origen)
    }

    private fun cargar(documento: Document, nuevos: Map<String, ByteArray>, avisos: List<String>, origen: File?) {
        motor = LayoutEngine(Medidor())
        editor = Editor(documento)
        medios = nuevos
        imagenes.clear()
        guardado = editor.state.document
        archivo = origen
        perdidas = avisos
        columna = null
        hojas = motor.layout(editor.state.document)
        seleccion = editor.state.selection
    }

    /**
     * Guarda en [destino] pasando por un archivo temporal. Si ya existía, la versión anterior queda
     * como «.bak»: abrir y volver a guardar puede perder cosas que Amaranto no entiende.
     */
    fun guardar(destino: File) {
        val documento = editor.state.document
        val temporal = File.createTempFile("amaranto", ".docx", destino.absoluteFile.parentFile)
        try {
            temporal.writeBytes(DocxWriter.write(documento, medios, destino.nameWithoutExtension))
            if (destino.exists()) {
                destino.copyTo(File(destino.path + ".bak"), overwrite = true)
            }
            Files.move(temporal.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temporal.delete()
        }
        archivo = destino
        perdidas = emptyList()
        guardado = documento
        // Fuerza a la interfaz a actualizar el título.
        hojas = motor.layout(documento)
    }
}
