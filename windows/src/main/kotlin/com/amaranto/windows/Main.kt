package com.amaranto.windows

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.JOptionPane

fun main(args: Array<String>) = application {
    val sesion = remember { Sesion() }
    var zoom by remember { mutableStateOf(1f) }
    val foco = remember { FocusRequester() }
    var ventana: Frame? = null

    fun error(mensaje: String, causa: Throwable) {
        JOptionPane.showMessageDialog(ventana, "$mensaje\n${causa.message.orEmpty()}", "Amaranto", JOptionPane.ERROR_MESSAGE)
    }

    fun elegir(modo: Int): File? {
        val dialogo = FileDialog(ventana, if (modo == FileDialog.LOAD) "Abrir" else "Guardar como", modo)
        dialogo.file = if (modo == FileDialog.LOAD) "*.docx" else sesion.archivo?.name ?: "Documento.docx"
        dialogo.isVisible = true
        val nombre = dialogo.file ?: return null
        val elegido = File(dialogo.directory, nombre)
        return if (modo == FileDialog.SAVE && !elegido.name.endsWith(".docx", ignoreCase = true)) {
            File(elegido.path + ".docx")
        } else {
            elegido
        }
    }

    fun guardarEn(destino: File?): Boolean {
        destino ?: return false
        return runCatching { sesion.guardar(destino) }
            .onFailure { error("No se pudo guardar el documento.", it) }
            .isSuccess
    }

    fun guardar(): Boolean {
        // Si el original traía cosas que se perderían, se pide otro nombre.
        val destino = sesion.archivo?.takeIf { sesion.perdidas.isEmpty() } ?: elegir(FileDialog.SAVE)
        return guardarEn(destino)
    }

    /** Pregunta por los cambios sin guardar. Devuelve false si hay que quedarse. */
    fun puedeDescartar(): Boolean {
        if (!sesion.modificado) return true
        return when (
            JOptionPane.showConfirmDialog(ventana, "¿Guardar los cambios?", "Amaranto", JOptionPane.YES_NO_CANCEL_OPTION)
        ) {
            JOptionPane.YES_OPTION -> guardar()
            JOptionPane.NO_OPTION -> true
            else -> false
        }
    }

    fun abrir(archivo: File) {
        runCatching { sesion.abrir(archivo) }.onFailure { error("No se pudo abrir el archivo.", it) }
    }

    val acciones = Acciones(
        nuevo = { if (puedeDescartar()) sesion.nuevo(); foco.requestFocus() },
        abrir = { if (puedeDescartar()) elegir(FileDialog.LOAD)?.let(::abrir); foco.requestFocus() },
        guardar = { guardar(); foco.requestFocus() },
        guardarComo = { guardarEn(elegir(FileDialog.SAVE)); foco.requestFocus() },
    )

    fun cambiarZoom(nuevo: Float) {
        zoom = nuevo.coerceIn(0.4f, 3f)
    }

    fun copiar(): Boolean {
        val texto = sesion.textoSeleccionado()
        if (texto.isEmpty()) return false
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(texto), null)
        return true
    }

    fun pegar() {
        val texto = runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as String
        }.getOrNull() ?: return
        sesion.escribir(texto)
    }

    fun tecla(evento: KeyEvent): Boolean {
        if (evento.type != KeyEventType.KeyDown) return false
        val mayus = evento.isShiftPressed
        // AltGr llega como Ctrl+Alt y sirve para escribir @, # y otros signos.
        if (evento.isCtrlPressed && !evento.isAltPressed) {
            when (evento.key) {
                Key.N -> acciones.nuevo()
                Key.O -> acciones.abrir()
                Key.S -> if (mayus) acciones.guardarComo() else acciones.guardar()
                Key.Z -> sesion.ejecutar("edicion.deshacer")
                Key.Y -> sesion.ejecutar("edicion.rehacer")
                Key.A -> sesion.ejecutar("seleccion.todo")
                Key.C -> copiar()
                Key.X -> if (copiar()) sesion.ejecutar("edicion.borrarAtras")
                Key.V -> pegar()
                Key.B -> sesion.ejecutar("formato.negrita")
                Key.I -> sesion.ejecutar("formato.cursiva")
                Key.U -> sesion.ejecutar("formato.subrayado")
                Key.L -> sesion.ejecutar("parrafo.alinearIzquierda")
                Key.E -> sesion.ejecutar("parrafo.centrar")
                Key.R -> sesion.ejecutar("parrafo.alinearDerecha")
                Key.J -> sesion.ejecutar("parrafo.justificar")
                Key.Plus, Key.Equals, Key.NumPadAdd -> cambiarZoom(zoom + 0.1f)
                Key.Minus, Key.NumPadSubtract -> cambiarZoom(zoom - 0.1f)
                Key.Zero -> cambiarZoom(1f)
                else -> return false
            }
            return true
        }
        val foco = sesion.seleccion.focus
        when (evento.key) {
            Key.Enter, Key.NumPadEnter -> sesion.ejecutar("edicion.nuevoParrafo")
            Key.Backspace -> sesion.ejecutar("edicion.borrarAtras")
            Key.Delete -> sesion.ejecutar("edicion.borrarAdelante")
            Key.Tab -> sesion.escribir("\t")
            Key.DirectionLeft -> sesion.moverLado(-1, mayus)
            Key.DirectionRight -> sesion.moverLado(1, mayus)
            Key.DirectionUp -> sesion.moverVertical(-1, mayus)
            Key.DirectionDown -> sesion.moverVertical(1, mayus)
            Key.MoveHome -> sesion.mover(sesion.hojas.lineStart(foco), mayus)
            Key.MoveEnd -> sesion.mover(sesion.hojas.lineEnd(foco), mayus)
            else -> {
                val codigo = evento.utf16CodePoint
                // 0xFFFF es «sin carácter» (Mayús, F5…).
                if (codigo < 32 || codigo == 127 || codigo == 0xFFFF || !Character.isValidCodePoint(codigo)) return false
                if (Character.isSurrogate(codigo.toChar()) && codigo <= 0xFFFF) return false
                sesion.escribir(String(Character.toChars(codigo)))
            }
        }
        return true
    }

    val titulo = (if (sesion.modificado) "• " else "") + (sesion.archivo?.name ?: "Documento nuevo") + " — Amaranto"
    Window(
        onCloseRequest = { if (puedeDescartar()) exitApplication() },
        title = titulo,
        state = rememberWindowState(size = DpSize(1200.dp, 820.dp)),
        onKeyEvent = ::tecla,
    ) {
        ventana = window
        LaunchedEffect(Unit) {
            // Permite «Abrir con» desde el Explorador.
            args.firstOrNull()?.let(::File)?.takeIf { it.isFile }?.let(::abrir)
            foco.requestFocus()
        }
        App(sesion, zoom, ::cambiarZoom, foco, acciones)
    }
}
