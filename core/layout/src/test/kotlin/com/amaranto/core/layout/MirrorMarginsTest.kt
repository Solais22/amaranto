package com.amaranto.core.layout

import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.PageSetup
import kotlin.test.Test
import kotlin.test.assertEquals

class MirrorMarginsTest {
    @Test
    fun intercambiarNoCambiaElAnchoUtil() {
        val setup = PageSetup(margins = Margins(start = 2000, end = 800), mirrorMargins = true)
        val even = setup.copy(margins = setup.margins.copy(start = setup.margins.end, end = setup.margins.start))
        assertEquals(setup.contentWidth, even.contentWidth)
        assertEquals(800, even.margins.start)
    }
}
