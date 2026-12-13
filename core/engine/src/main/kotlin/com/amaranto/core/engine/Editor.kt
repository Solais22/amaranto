package com.amaranto.core.engine

import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandRegistry
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.CommandState
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.history.History
import com.amaranto.core.engine.history.Snapshot
import com.amaranto.core.engine.review.TrackedEditing
import com.amaranto.core.model.Document
import com.amaranto.core.model.position.Selection

/**
 * Única puerta de entrada para modificar un documento abierto: la interfaz llama a [execute]
 * y observa [state]. No es segura entre hilos; úsese desde un solo hilo.
 */
class Editor(
    document: Document = Document(),
    commands: List<Command> = DefaultCommands.all(),
    private val history: History = History(),
) {
    var state: EditorState = EditorState(document)
        private set

    val registry = CommandRegistry(commands + historyCommands())

    /**
     * En modo lectura ningún comando puede cambiar el documento (ni deshacer ni rehacer); mover la
     * selección y copiar siguen funcionando.
     */
    var readOnly: Boolean = false

    /** Si el documento tiene protección contra cambios. */
    val locked: Boolean get() = state.document.protection != null

    /** Si ahora mismo no se puede escribir: modo lectura o documento protegido. */
    val cannotEdit: Boolean get() = readOnly || locked

    /** Nombre con el que se firman los cambios y comentarios nuevos. */
    fun setReviewer(name: String) {
        if (name.isNotBlank()) state = state.copy(reviewer = name.trim())
    }

    val canUndo: Boolean get() = history.canUndo
    val canRedo: Boolean get() = history.canRedo
    val undoDepth: Int get() = history.undoDepth

    /** Ejecuta el comando [id]. Devuelve false si está deshabilitado o no cambia nada. */
    fun execute(id: String, args: CommandArgs = CommandArgs.None): Boolean {
        val command = registry.require(id)
        val before = state
        if (!command.isEnabled(before)) return false
        val tracked = if (before.trackChanges && id in TrackedEditing.Ids) TrackedEditing.run(id, args, before) else null
        val result = tracked ?: command.execute(before, args) ?: return false
        // Proteger y quitar la protección son lo único que cambia un documento protegido.
        val changesText = result.state.document !== before.document || result.followUp != null
        if (readOnly && changesText) return false
        if (before.document.protection != null && changesText && id !in ProtectionIds) return false
        if (result.followUp == null && result.state == before) return false
        if (!result.recordsHistory) {
            state = result.state
            return true
        }
        commit(result.state, result)
        result.followUp?.let { followUp ->
            history.closeGroup()
            commit(followUp, CommandResult(followUp))
            history.closeGroup()
        }
        return true
    }

    fun commandState(id: String): CommandState = registry.require(id).state(state)

    /** Abre otro documento y vacía el historial. Conserva el portapapeles. */
    fun open(document: Document) {
        history.clear()
        state = EditorState(document, clipboard = state.clipboard, reviewer = state.reviewer)
    }

    private fun commit(next: EditorState, result: CommandResult) {
        val before = state
        // Si el contenido es igual se conserva la misma instancia y no se crea un paso.
        val changed = next.document != before.document
        val document = if (changed) next.document else before.document
        val selection = Selection(document.clamp(next.selection.anchor), document.clamp(next.selection.focus))
        val after = next.copy(document = document, selection = selection)
        if (changed) {
            history.record(
                Snapshot(before.document, before.selection),
                Snapshot(after.document, after.selection),
                result.grouping,
            )
        } else if (after.selection != before.selection) {
            history.closeGroup()
        }
        state = after
    }

    private fun historyCommands(): List<Command> {
        fun restore(current: EditorState, snapshot: Snapshot?) = snapshot?.let {
            CommandResult(
                current.copy(document = it.document, selection = it.selection, typingFormat = null),
                recordsHistory = false,
            )
        }
        return listOf(
            command("edicion.deshacer", "Deshacer", "Ctrl+Z", enabled = { history.canUndo }) { state, _ ->
                restore(state, history.undo())
            },
            command("edicion.rehacer", "Rehacer", "Ctrl+Y", enabled = { history.canRedo }) { state, _ ->
                restore(state, history.redo())
            },
        )
    }
}

/** Los únicos comandos que pueden cambiar un documento protegido. */
private val ProtectionIds = setOf("revision.proteger", "revision.quitarProteccion")
