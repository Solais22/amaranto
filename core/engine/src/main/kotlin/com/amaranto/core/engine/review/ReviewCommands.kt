package com.amaranto.core.engine.review

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.review.Comment
import com.amaranto.core.model.review.CommentReply
import com.amaranto.core.model.review.DocumentComparison
import com.amaranto.core.model.review.EditProtection
import com.amaranto.core.model.review.addComment
import com.amaranto.core.model.review.hasRevisions
import com.amaranto.core.model.review.nextCommentId
import com.amaranto.core.model.review.removeComment
import com.amaranto.core.model.review.resolveRevisions
import com.amaranto.core.model.review.updateComment

private fun EditorState.resolve(accept: Boolean, ids: Set<Int>?): CommandResult =
    CommandResult(copy(document = document.resolveRevisions(accept, ids), typingFormat = null))

private fun reviewCommand(id: String, title: String, run: (EditorState, CommandArgs) -> CommandResult): Command =
    command(id, title, enabled = { it.document.hasRevisions() }, execute = run)

internal fun reviewCommands(): List<Command> = listOf(
    command("revision.comparar", "Comparar con otro documento") { state, args ->
        val result = DocumentComparison.compare(
            state.document,
            args.expect<CommandArgs.Compare>().other,
            state.reviewer,
            System.currentTimeMillis(),
        )
        // Sin diferencias no hay nada que cambiar: el comando no hace nada.
        if (result.hasChanges) CommandResult(state.copy(document = result.document, typingFormat = null)) else null
    },
    command(
        "revision.proteger",
        "Proteger contra cambios",
        enabled = { it.document.protection == null },
    ) { state, args ->
        val password = args.expect<CommandArgs.Text>().value
        CommandResult(
            state.copy(document = state.document.copy(protection = EditProtection.create(password))),
            recordsHistory = false,
        )
    },
    command(
        "revision.quitarProteccion",
        "Quitar la protección",
        enabled = { it.document.protection != null },
    ) { state, args ->
        val protection = state.document.protection
        // Una contraseña equivocada no quita nada.
        if (protection == null || !protection.accepts(args.expect<CommandArgs.Text>().value)) {
            null
        } else {
            CommandResult(state.copy(document = state.document.copy(protection = null)), recordsHistory = false)
        }
    },
    command(
        "revision.controlCambios",
        "Control de cambios",
        toggle = { if (it.trackChanges) ToggleState.ON else ToggleState.OFF },
    ) { state, _ -> CommandResult(state.copy(trackChanges = !state.trackChanges), recordsHistory = false) },
    command(
        "revision.nuevoComentario",
        "Nuevo comentario",
        enabled = { !it.selection.isCollapsed },
    ) { state, args ->
        val text = args.expect<CommandArgs.Text>().value.trim()
        if (text.isEmpty()) {
            null
        } else {
            val comment = Comment(state.document.nextCommentId(), state.reviewer, System.currentTimeMillis(), text)
            CommandResult(state.copy(document = state.document.addComment(state.selection.range, comment)))
        }
    },
    command("revision.responderComentario", "Responder al comentario") { state, args ->
        val target = args.expect<CommandArgs.CommentTarget>()
        val text = target.text.trim()
        if (text.isEmpty() || target.id !in state.document.comments) {
            null
        } else {
            val reply = CommentReply(state.reviewer, System.currentTimeMillis(), text)
            CommandResult(
                state.copy(document = state.document.updateComment(target.id) { it.copy(replies = it.replies + reply) }),
            )
        }
    },
    command("revision.resolverComentario", "Resolver comentario") { state, args ->
        val id = args.expect<CommandArgs.CommentTarget>().id
        if (id !in state.document.comments) {
            null
        } else {
            CommandResult(state.copy(document = state.document.updateComment(id) { it.copy(resolved = !it.resolved) }))
        }
    },
    command("revision.borrarComentario", "Eliminar comentario") { state, args ->
        val id = args.expect<CommandArgs.CommentTarget>().id
        if (id !in state.document.comments) null else CommandResult(state.copy(document = state.document.removeComment(id)))
    },
    reviewCommand("revision.aceptarTodo", "Aceptar todos los cambios") { state, _ -> state.resolve(true, null) },
    reviewCommand("revision.rechazarTodo", "Rechazar todos los cambios") { state, _ -> state.resolve(false, null) },
    reviewCommand("revision.aceptar", "Aceptar cambio") { state, args ->
        state.resolve(true, args.expect<CommandArgs.Revisions>().ids)
    },
    reviewCommand("revision.rechazar", "Rechazar cambio") { state, args ->
        state.resolve(false, args.expect<CommandArgs.Revisions>().ids)
    },
)
