package com.amaranto.core.engine

import com.amaranto.core.engine.input.SmartReplacement
import com.amaranto.core.engine.input.SmartTyping
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SmartTypingTest {
    @Test
    fun `las comillas abren al principio y tras un espacio, y cierran despues de una palabra`() {
        assertEquals(SmartReplacement(0, "“"), SmartTyping.replacement("", "\""))
        assertEquals(SmartReplacement(0, "“"), SmartTyping.replacement("dijo ", "\""))
        assertEquals(SmartReplacement(0, "“"), SmartTyping.replacement("(", "\""))
        assertEquals(SmartReplacement(0, "”"), SmartTyping.replacement("hola", "\""))
        assertEquals(SmartReplacement(0, "‘"), SmartTyping.replacement("dijo ", "'"))
        assertEquals(SmartReplacement(0, "’"), SmartTyping.replacement("don", "'"))
    }

    @Test
    fun `dos guiones, tres puntos y flechas se sustituyen`() {
        assertEquals(SmartReplacement(1, "—"), SmartTyping.replacement("a-", "-"))
        assertEquals(SmartReplacement(2, "…"), SmartTyping.replacement("bien..", "."))
        assertEquals(SmartReplacement(1, "→"), SmartTyping.replacement("a-", ">"))
        assertEquals(SmartReplacement(2, "©"), SmartTyping.replacement("(c", ")"))
        assertEquals(SmartReplacement(2, "®"), SmartTyping.replacement("x(R", ")"))
    }

    @Test
    fun `lo demas se escribe tal cual`() {
        assertNull(SmartTyping.replacement("hola", "a"))
        assertNull(SmartTyping.replacement("hola.", "."))
        assertNull(SmartTyping.replacement("a--", "-"))
        assertNull(SmartTyping.replacement("(c", "x"))
        assertNull(SmartTyping.replacement("hola", "ab"))
    }

    @Test
    fun `la sesion aplica las sustituciones solo si esta activada`() {
        val on = session("")
        on.smartTyping = true
        for (c in "dijo \"hola\"... (c)") on.commitText(c.toString())
        assertEquals(listOf("dijo “hola”… ©"), on.texts)

        val off = session("")
        for (c in "\"a\"") off.commitText(c.toString())
        assertEquals(listOf("\"a\""), off.texts)
    }

    @Test
    fun `dos guiones dentro de una frase pasan a una raya`() {
        val session = session("")
        session.smartTyping = true
        for (c in "si--no") session.commitText(c.toString())
        assertEquals(listOf("si—no"), session.texts)
    }
}
