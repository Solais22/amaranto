package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.CommandRegistry
import com.amaranto.core.engine.command.CommandResult
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.engine.command.command
import com.amaranto.core.engine.command.expect
import com.amaranto.core.engine.command.toggleOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandRegistryTest {
    private val registry = editor("").registry

    @Test
    fun `los ids son unicos, con espacio de nombres y titulo`() {
        val ids = registry.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { Regex("[a-z]+\\.[A-Za-z]+").matches(it) })
        assertTrue(registry.all.all { it.title.isNotBlank() })
        val shortcuts = registry.all.mapNotNull { it.shortcut }
        assertEquals(shortcuts.size, shortcuts.toSet().size)
    }

    @Test
    fun `busqueda por id y por nombre sin acentos`() {
        assertEquals("formato.negrita", registry["formato.negrita"]?.id)
        assertNull(registry["no.existe"])
        assertEquals("formato.negrita", registry.search("negrita").first().id)
        assertEquals("tabla.columnaDerecha", registry.search("COLUMNA insertar").first().id)
        assertEquals("parrafo.reiniciarNumeracion", registry.search("numeracion reiniciar").single().id)
        assertEquals("formato.subindice", registry.search("subindice").single().id)
        assertEquals(registry.search("formato.cursiva").single().title, "Cursiva")
        assertEquals(registry.all.size, registry.search("   ").size)
        assertTrue(registry.search("zzz").isEmpty())
    }

    @Test
    fun `atajos de teclado`() {
        assertEquals("formato.negrita", registry.byShortcut("ctrl+b")?.id)
        assertEquals("edicion.deshacer", registry.byShortcut("Ctrl+Z")?.id)
        assertNull(registry.byShortcut("Ctrl+Ñ"))
    }

    @Test
    fun `errores claros`() {
        val noop = command("a.b", "A") { state, _ -> CommandResult(state) }
        assertFailsWith<IllegalArgumentException> { CommandRegistry(listOf(noop, noop)) }
        assertFailsWith<IllegalArgumentException> { editor("").execute("no.existe") }
        assertFailsWith<IllegalArgumentException> { CommandArgs.None.expect<CommandArgs.Text>() }
    }

    @Test
    fun `el estado de todos los comandos se puede consultar`() {
        val editor = editor("abc", "")
        editor.select(0, 0, 2)
        editor.registry.all.forEach { assertNotNull(editor.commandState(it.id)) }
        editor.execute("seleccion.todo")
        editor.registry.all.forEach { assertNotNull(editor.commandState(it.id)) }
    }

    @Test
    fun `estado de un conjunto`() {
        assertEquals(ToggleState.OFF, emptyList<Int>().toggleOf { true })
        assertEquals(ToggleState.ON, listOf(1).toggleOf { true })
        assertEquals(ToggleState.MIXED, listOf(1, 2).toggleOf { it == 1 })
    }
}
