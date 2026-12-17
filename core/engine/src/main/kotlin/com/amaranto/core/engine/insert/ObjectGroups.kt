package com.amaranto.core.engine.insert

import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.Command
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextWrap

/** Si [image] está suelta (delante o detrás del texto), que es lo que se puede agrupar. */
fun Image.isLoose(): Boolean = wrap == TextWrap.BEHIND || wrap == TextWrap.IN_FRONT

private fun CommandArgs.indices(): List<Int> =
    expect<CommandArgs.Text>().value.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct()

private fun Document.looseImage(index: Int): Image? =
    if (index in 0 until blockCount) (block(index) as? Image)?.takeIf { it.isLoose() } else null

private fun EditorState.grouped(indices: List<Int>): EditorState? {
    val chosen = indices.filter { document.looseImage(it) != null }
    if (chosen.size < 2) return null
    val previous = chosen.map { document.looseImage(it)!!.group }.filter { it != 0 }.toSet()
    val next = (document.blocks.maxOfOrNull { (it as? Image)?.group ?: 0 } ?: 0) + 1
    var updated = document
    for (index in 0 until document.blockCount) {
        val image = document.block(index) as? Image ?: continue
        // Si alguno ya tenía grupo, su grupo entero se une al nuevo.
        if (index in chosen || image.group in previous) updated = updated.replaceBlock(index, image.copy(group = next))
    }
    return copy(document = updated)
}

private fun EditorState.ungrouped(indices: List<Int>): EditorState? {
    val groups = indices.mapNotNull { (document.looseImage(it))?.group }.filter { it != 0 }.toSet()
    if (groups.isEmpty()) return null
    var updated = document
    for (index in 0 until document.blockCount) {
        val image = document.block(index) as? Image ?: continue
        if (image.group in groups) updated = updated.replaceBlock(index, image.copy(group = 0))
    }
    return copy(document = updated)
}

/** [document] con los compañeros de grupo de [moved] desplazados lo mismo, salvo el de [except]. */
internal fun Document.withGroupMoved(moved: Image, except: Int, dx: Int, dy: Int, limit: Int): Document {
    if (moved.group == 0) return this
    var updated = this
    for (index in 0 until blockCount) {
        if (index == except) continue
        val other = looseImage(index)?.takeIf { it.group == moved.group } ?: continue
        updated = updated.replaceBlock(
            index,
            other.copy(
                offsetX = (other.offsetX + dx).coerceIn(-limit, limit),
                offsetY = (other.offsetY + dy).coerceIn(-limit, limit),
            ),
        )
    }
    return updated
}

/** Agrupar y desagrupar; el argumento son los índices de los bloques, separados por comas. */
internal fun groupCommands(): List<Command> = listOf(
    command("objeto.agrupar", "Agrupar objetos") { state, args ->
        state.grouped(args.indices())?.let { CommandResult(it) }
    },
    command("objeto.desagrupar", "Desagrupar objetos") { state, args ->
        state.ungrouped(args.indices())?.let { CommandResult(it) }
    },
)
