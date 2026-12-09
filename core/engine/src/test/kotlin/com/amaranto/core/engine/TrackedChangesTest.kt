package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.review.RevisionType
import com.amaranto.core.model.review.revisions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrackedChangesTest {

    private fun tracked(text: String = "Hola mundo"): Editor {
        val editor = editor(text)
        editor.setReviewer("Ana")
        editor.execute("revision.controlCambios")
        return editor
    }

    private fun Editor.paragraph(): Paragraph = state.document.blocks[0] as Paragraph

    @Test
    fun `lo escrito queda como una insercion de un solo cambio`() {
        val editor = tracked()
        editor.select(0, 4)
        editor.typeText(" lindo")
        val entries = editor.state.document.revisions()
        assertEquals(1, entries.map { it.revision.id }.toSet().size, "toda la frase es un cambio")
        assertTrue(entries.all { it.type == RevisionType.INSERTION && it.revision.author == "Ana" })
        assertEquals("Hola lindo mundo", editor.paragraph().text)
    }

    @Test
    fun `borrar tacha el texto en lugar de quitarlo`() {
        val editor = tracked()
        editor.select(0, 5, 10)
        editor.execute("edicion.borrarAtras")
        assertEquals("Hola mundo", editor.paragraph().text, "el texto sigue ahí, tachado")
        val deleted = editor.state.document.revisions().single()
        assertEquals(RevisionType.DELETION, deleted.type)
        assertEquals("mundo", deleted.text)
        assertEquals(at(0, 5), editor.state.selection.start)
    }

    @Test
    fun `lo que el mismo autor acaba de escribir se borra de verdad`() {
        val editor = tracked()
        editor.select(0, 4)
        editor.typeText("ab")
        editor.execute("edicion.borrarAtras")
        assertEquals("Holaa mundo", editor.paragraph().text)
        editor.execute("edicion.borrarAtras")
        assertEquals("Hola mundo", editor.paragraph().text)
        assertTrue(editor.state.document.revisions().isEmpty())
    }

    @Test
    fun `retroceder atraviesa lo ya tachado y tacha lo anterior`() {
        val editor = tracked()
        editor.select(0, 10)
        editor.execute("edicion.borrarAtras")
        editor.execute("edicion.borrarAtras")
        val struck = editor.state.document.revisions().joinToString("") { it.text }
        assertEquals("do", struck)
        assertEquals(at(0, 8), editor.state.selection.start)
    }

    @Test
    fun `aceptar y rechazar siguen funcionando con lo controlado`() {
        val editor = tracked()
        editor.select(0, 4)
        editor.typeText("!")
        editor.select(0, 6, 11)
        editor.execute("edicion.borrarAdelante")
        editor.execute("revision.rechazarTodo")
        assertEquals("Hola mundo", editor.paragraph().text)
        assertTrue(editor.state.document.revisions().isEmpty())
    }

    @Test
    fun `sin el control de cambios se edita normal`() {
        val editor = editor("Hola mundo")
        editor.select(0, 4)
        editor.typeText("!")
        assertTrue(editor.state.document.revisions().isEmpty())
        assertFalse(editor.state.trackChanges)
    }

    @Test
    fun `el control de cambios se activa y se apaga`() {
        val editor = editor("a")
        editor.execute("revision.controlCambios")
        assertTrue(editor.state.trackChanges)
        assertEquals(com.amaranto.core.engine.command.ToggleState.ON, editor.commandState("revision.controlCambios").toggle)
        editor.execute("revision.controlCambios")
        assertFalse(editor.state.trackChanges)
    }

    @Test
    fun `los comentarios se agregan responden resuelven y eliminan`() {
        val editor = editor("Hola mundo")
        editor.setReviewer("Ana")
        assertFalse(editor.execute("revision.nuevoComentario", CommandArgs.Text("hola")), "sin selección no hay comentario")
        editor.select(0, 5, 10)
        assertTrue(editor.execute("revision.nuevoComentario", CommandArgs.Text("  Revisar  ")))
        val comment = editor.state.document.comments.values.single()
        assertEquals("Revisar", comment.text)
        assertEquals("Ana", comment.author)
        val marked = (editor.state.document.blocks[0] as Paragraph).runs.filter { comment.id in it.annotations.commentIds }
        assertEquals("mundo", marked.joinToString("") { it.text })

        editor.execute("revision.responderComentario", CommandArgs.CommentTarget(comment.id, "Listo"))
        assertEquals(listOf("Listo"), editor.state.document.comments.getValue(comment.id).replies.map { it.text })
        editor.execute("revision.resolverComentario", CommandArgs.CommentTarget(comment.id))
        assertTrue(editor.state.document.comments.getValue(comment.id).resolved)
        editor.execute("revision.resolverComentario", CommandArgs.CommentTarget(comment.id))
        assertFalse(editor.state.document.comments.getValue(comment.id).resolved)

        editor.execute("revision.borrarComentario", CommandArgs.CommentTarget(comment.id))
        assertTrue(editor.state.document.comments.isEmpty())
        assertTrue((editor.state.document.blocks[0] as Paragraph).runs.all { it.annotations.commentIds.isEmpty() })
        assertEquals(1, (editor.state.document.blocks[0] as Paragraph).runs.size, "los trozos se vuelven a unir")
    }

    @Test
    fun `deshacer revierte un comentario`() {
        val editor = editor("Hola")
        editor.select(0, 0, 4)
        editor.execute("revision.nuevoComentario", CommandArgs.Text("x"))
        editor.execute("edicion.deshacer")
        assertTrue(editor.state.document.comments.isEmpty())
        assertEquals(Document().comments, editor.state.document.comments)
    }
}
