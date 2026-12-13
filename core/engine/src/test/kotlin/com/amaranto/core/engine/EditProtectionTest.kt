package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.Document
import com.amaranto.core.model.review.EditProtection
import com.amaranto.core.model.io.DocumentCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditProtectionTest {

    private fun editor() = Editor(Document())

    @Test
    fun `la huella no guarda la contrasena y la reconoce`() {
        val protection = EditProtection.create("secreto")
        assertTrue(protection.needsPassword)
        assertFalse(protection.hash!!.contains("secreto"))
        assertTrue(protection.accepts("secreto"))
        assertFalse(protection.accepts("otra"))
        assertTrue(EditProtection.create("").accepts("lo que sea"))
    }

    @Test
    fun `un documento protegido no deja escribir ni deshacer`() {
        val editor = editor()
        assertTrue(editor.execute("edicion.escribirTexto", CommandArgs.Text("hola")))
        assertTrue(editor.execute("revision.proteger", CommandArgs.Text("")))
        assertTrue(editor.locked)
        val before = editor.state.document
        assertFalse(editor.execute("edicion.escribirTexto", CommandArgs.Text("mas")))
        assertFalse(editor.execute("edicion.deshacer"))
        assertEquals(before, editor.state.document)
    }

    @Test
    fun `con contrasena solo la correcta quita la proteccion`() {
        val editor = editor()
        editor.execute("revision.proteger", CommandArgs.Text("abc"))
        assertFalse(editor.execute("revision.quitarProteccion", CommandArgs.Text("mal")))
        assertTrue(editor.locked)
        assertTrue(editor.execute("revision.quitarProteccion", CommandArgs.Text("abc")))
        assertFalse(editor.locked)
        assertTrue(editor.execute("edicion.escribirTexto", CommandArgs.Text("ya")))
    }

    @Test
    fun `la proteccion sobrevive a guardar y abrir`() {
        val editor = editor()
        editor.execute("revision.proteger", CommandArgs.Text("abc"))
        val back = DocumentCodec.decode(DocumentCodec.encode(editor.state.document))
        assertEquals(editor.state.document.protection, back.protection)
        assertTrue(back.protection!!.accepts("abc"))
    }
}
