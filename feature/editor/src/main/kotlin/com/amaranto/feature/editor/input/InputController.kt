package com.amaranto.feature.editor.input

import android.os.LocaleList
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.KeyOutcome
import com.amaranto.core.engine.input.LineNavigator
import com.amaranto.core.engine.input.PlainClipboard
import com.amaranto.core.engine.input.SessionChange
import java.util.Locale

/**
 * Administra el teclado de un documento abierto: lo muestra y lo oculta, le cuenta por dónde
 * va el cursor y reparte las pulsaciones. Se usa solo desde el hilo principal.
 */
class InputController(
    override val session: EditorSession,
    val clipboard: PlainClipboard,
    lines: LineNavigator,
) : InputConnectionHost {

    private val keys = HardwareKeys(session, clipboard, lines)

    private var view: View? = null
    private var keyboardRequested = false
    private var batchDepth = 0
    private var pendingNotice = false
    private var monitorToken: Int? = null

    /** Pide a la interfaz abrir la búsqueda (Ctrl+F). */
    var onFind: () -> Unit = {}

    /** Pide a la interfaz confirmar el guardado (Ctrl+S). */
    var onSave: () -> Unit = {}

    /** Ctrl+P: imprimir. */
    var onPrint: () -> Unit = {}

    /** Ctrl y + o -: acerca (1) o aleja (-1); Ctrl 0 (0) vuelve al tamaño real. */
    var onZoom: (Int) -> Unit = {}

    /** Pide a la interfaz el foco del documento. */
    var onFocusNeeded: () -> Unit = {}

    var autocorrect: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            restart()
        }

    var language: Locale = Locale.forLanguageTag("es-MX")

    private val listener: (SessionChange) -> Unit = { change ->
        if (!change.fromKeyboard && change.cancelledComposing) {
            restart()
        } else if (batchDepth > 0) {
            pendingNotice = true
        } else {
            notifyKeyboard()
        }
    }

    private fun manager(view: View): InputMethodManager? =
        view.context.getSystemService(InputMethodManager::class.java)

    /** El documento tiene el foco y [target] va a recibir el texto. */
    fun attach(target: View) {
        detach()
        view = target
        session.addListener(listener)
        // Se ejecuta después de que Compose registre la sesión de entrada.
        target.post {
            if (view !== target) return@post
            val manager = manager(target) ?: return@post
            manager.restartInput(target)
            if (keyboardRequested) manager.showSoftInput(target, 0)
        }
    }

    fun detach() {
        if (view == null) return
        session.removeListener(listener)
        session.finishComposing()
        view = null
        batchDepth = 0
        pendingNotice = false
        monitorToken = null
    }

    fun showKeyboard() {
        // En modo lectura no hay nada que escribir.
        if (session.editor.cannotEdit) return
        keyboardRequested = true
        val target = view
        if (target == null) {
            onFocusNeeded()
        } else {
            manager(target)?.showSoftInput(target, 0)
        }
    }

    /** Toma el foco para atender un teclado físico, sin sacar el de la pantalla. */
    fun focus() {
        if (view == null) onFocusNeeded()
    }

    fun hideKeyboard() {
        keyboardRequested = false
        val target = view ?: return
        manager(target)?.hideSoftInputFromWindow(target.windowToken, 0)
    }

    private fun restart() {
        val target = view ?: return
        batchDepth = 0
        pendingNotice = false
        manager(target)?.restartInput(target)
    }

    private fun notifyKeyboard() {
        val target = view ?: return
        val manager = manager(target) ?: return
        val composing = session.composing
        manager.updateSelection(
            target,
            session.selectionStart,
            session.selectionEnd,
            composing?.start ?: -1,
            composing?.end ?: -1,
        )
        monitorToken?.let { manager.updateExtractedText(target, it, session.extractedText()) }
    }

    fun createConnection(target: View, info: EditorInfo): InputConnection {
        batchDepth = 0
        pendingNotice = false
        monitorToken = null
        var type = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        if (autocorrect) type = type or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        info.inputType = type
        // Sin editor a pantalla completa en horizontal: la hoja debe seguir a la vista.
        info.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        info.initialSelStart = session.selectionStart
        info.initialSelEnd = session.selectionEnd
        info.initialCapsMode = 0
        info.hintLocales = LocaleList(language)
        return EditorInputConnection(target, this).also { connection ->
            info.initialCapsMode = connection.getCursorCapsMode(type)
        }
    }

    /** Pulsación de un teclado físico o enviada por el teclado en pantalla. */
    fun handleKey(event: KeyEvent): Boolean = when (keys.handle(event)) {
        KeyOutcome.IGNORED -> false
        KeyOutcome.FIND -> {
            onFind()
            true
        }
        KeyOutcome.SAVE -> {
            onSave()
            true
        }
        KeyOutcome.PRINT -> {
            onPrint()
            true
        }
        KeyOutcome.ZOOM_IN -> {
            onZoom(1)
            true
        }
        KeyOutcome.ZOOM_OUT -> {
            onZoom(-1)
            true
        }
        KeyOutcome.ZOOM_RESET -> {
            onZoom(0)
            true
        }
        KeyOutcome.HANDLED -> true
    }

    override fun onBatchBegin() {
        batchDepth++
    }

    override fun onBatchEnd() {
        if (batchDepth == 0) return
        batchDepth--
        if (batchDepth == 0 && pendingNotice) {
            pendingNotice = false
            notifyKeyboard()
        }
    }

    override fun onExtractedTextMonitor(token: Int?) {
        monitorToken = token
    }

    override fun onKey(event: KeyEvent) {
        handleKey(event)
    }

    override fun onContextAction(id: Int): Boolean {
        when (id) {
            android.R.id.selectAll -> session.execute("seleccion.todo")
            android.R.id.cut -> session.cut(clipboard)
            android.R.id.copy -> session.copy(clipboard)
            android.R.id.paste, android.R.id.pasteAsPlainText -> session.paste(clipboard)
            android.R.id.undo -> session.execute("edicion.deshacer")
            android.R.id.redo -> session.execute("edicion.rehacer")
            else -> return false
        }
        return true
    }
}
