package com.amaranto.data.documents

import com.amaranto.data.nwish.NwishLink
import com.amaranto.data.nwish.NwishStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NwishLinkTest {

    @Test
    fun sinInstalarSeAvisa() {
        assertEquals(NwishStatus.NotInstalled, NwishLink.decide(false, 1, true))
        assertEquals(NwishStatus.NotInstalled, NwishLink.decide(false, null, false))
    }

    @Test
    fun unaVersionVieja0SinContratoPideActualizar() {
        assertEquals(NwishStatus.Outdated(null), NwishLink.decide(true, null, true))
        assertEquals(NwishStatus.Outdated(0), NwishLink.decide(true, 0, true))
    }

    @Test
    fun otraFirmaImpideLlamarla() {
        assertEquals(NwishStatus.OtherSignature, NwishLink.decide(true, 1, false))
    }

    @Test
    fun conTodoEnOrdenEstaLista() {
        assertEquals(NwishStatus.Ready, NwishLink.decide(true, 1, true))
        assertEquals(NwishStatus.Ready, NwishLink.decide(true, 7, true))
    }

    @Test
    fun cancelarNoCuentaNada() {
        assertNull(NwishLink.failureLines(NwishLink.CodeCancelled, "Conversión cancelada"))
    }

    @Test
    fun siNwishRechazaElEncargoDiceComoActivarlo() {
        val lines = NwishLink.failureLines(NwishLink.CodeRefused, "x")!!
        assertTrue(lines.any { it.contains("Encargos de Amaranto") })
    }

    @Test
    fun otroFalloMuestraElMensajeYElCodigo() {
        assertEquals(listOf("PDF dañado", "Código E002."), NwishLink.failureLines("E002", "PDF dañado"))
        assertEquals(listOf("No se pudo convertir el PDF."), NwishLink.failureLines(null, " "))
    }

    @Test
    fun soloElTipoPdfEsPdf() {
        assertTrue(NwishLink.isPdf("application/pdf"))
        assertTrue(NwishLink.isPdf("Application/PDF"))
        assertFalse(NwishLink.isPdf(null))
        assertFalse(NwishLink.isPdf("application/octet-stream"))
    }
}
