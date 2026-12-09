package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.paragraph.tabStops
import com.amaranto.core.model.style.TabAlign
import com.amaranto.core.model.style.TabLeader
import com.amaranto.core.model.style.TabStop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TabStopsTest {

    private fun Editor.add(position: Int, align: TabAlign = TabAlign.LEFT, leader: TabLeader = TabLeader.NONE) =
        execute("parrafo.tabulacion", CommandArgs.TabChoice(TabStop(position, align, leader)))

    @Test
    fun `los tabuladores se ordenan y uno nuevo en la misma posicion reemplaza al anterior`() {
        val editor = editor("Concepto\tPrecio")
        editor.select(0, 0)
        editor.add(7200, TabAlign.RIGHT, TabLeader.DOTS)
        editor.add(2880)
        editor.add(7200, TabAlign.CENTER)
        assertEquals(
            listOf(TabStop(2880), TabStop(7200, TabAlign.CENTER)),
            editor.state.tabStops,
        )
    }

    @Test
    fun `se quitan uno a uno o todos`() {
        val editor = editor("a\tb")
        editor.select(0, 0)
        editor.add(1440)
        editor.add(2880)
        editor.execute("parrafo.quitarTabulacion", CommandArgs.Number(1440))
        assertEquals(listOf(TabStop(2880)), editor.state.tabStops)
        editor.execute("parrafo.borrarTabulaciones")
        assertTrue(editor.state.tabStops.isEmpty())
    }

    @Test
    fun `solo cambian los parrafos seleccionados`() {
        val editor = editor("uno", "dos")
        editor.select(1, 0)
        editor.add(1440)
        editor.select(0, 0)
        assertTrue(editor.state.tabStops.isEmpty())
    }

    @Test
    fun `no se pasa del maximo de tabuladores`() {
        val editor = editor("x")
        editor.select(0, 0)
        for (i in 1..TabStop.MaxStops + 5) editor.add(i * 100)
        assertEquals(TabStop.MaxStops, editor.state.tabStops.size)
    }

    @Test
    fun `un tabulador fuera de rango no es valido`() {
        val error = runCatching { TabStop(0) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}
