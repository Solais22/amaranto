package com.amaranto.feature.editor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandState
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.PlainClipboard
import com.amaranto.core.model.log.AppLog
import com.amaranto.feature.editor.canvas.CanvasContext
import com.amaranto.feature.editor.canvas.ViewMode

/**
 * Lo que los controles del editor necesitan: ejecutar comandos y observar el estado.
 * [revision] cambia con cada edición o movimiento del cursor.
 */
@Stable
class EditorHost(
    val context: CanvasContext,
    val ui: EditorUiState,
    val revision: () -> Int,
    val clipboard: PlainClipboard,
) {
    val session: EditorSession get() = context.session

    /** Cambia entre editar, leer y escribir con enfoque. */
    /** Empieza a dibujar a mano sobre la hoja. */
    fun startDrawing() {
        enter(ViewMode.EDIT)
        context.input.hideKeyboard()
        ui.dialog = null
        ui.draw = DrawState()
    }

    fun enter(mode: ViewMode) {
        val canvas = context.ui
        canvas.menuVisible = false
        canvas.caretHandle = false
        canvas.mode = mode
        session.editor.readOnly = mode == ViewMode.READING || canvas.viewOnly
        // Una vista «sin cambios» u «original» termina al volver a editar.
        if (mode != ViewMode.READING) context.showPreview(null)
        if (mode == ViewMode.READING) context.input.hideKeyboard()
        ui.closeFind()
    }

    fun run(command: String, args: CommandArgs = CommandArgs.None): Boolean {
        val done = session.execute(command, args)
        // Un botón que no hace nada es justo lo que hay que poder contar: queda en el registro.
        if (!done) AppLog.w("Comando", "No se pudo ejecutar $command")
        return done
    }

    /**
     * Lee algo del documento y vuelve a componer solo cuando ese algo cambia. Si [read]
     * depende de un parámetro, hay que pasarlo como [key].
     */
    @Composable
    fun <T> observe(key: Any? = null, read: EditorSession.() -> T): T {
        val value by remember(this, key) {
            derivedStateOf {
                revision()
                session.read()
            }
        }
        return value
    }

    /** El estado de un comando: si se puede usar, si está puesto y qué valor tiene. */
    @Composable
    fun state(command: String): CommandState = observe(command) { editor.commandState(command) }
}
