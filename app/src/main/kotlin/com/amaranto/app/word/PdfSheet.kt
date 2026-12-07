package com.amaranto.app.word

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.components.GlassSheet
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.data.nwish.NwishStatus

/** El texto de la hoja según cómo esté Nwish. */
internal data class PdfPrompt(val title: String, val lines: List<String>, val canConvert: Boolean)

internal fun pdfPromptFor(status: NwishStatus): PdfPrompt = when (status) {
    NwishStatus.Ready -> PdfPrompt(
        "Este archivo es un PDF",
        listOf(
            "Amaranto edita documentos de Word. Nwish convierte el PDF a Word en tu teléfono y el resultado se abre aquí.",
        ),
        canConvert = true,
    )
    NwishStatus.NotInstalled -> PdfPrompt(
        "Nwish no está instalado",
        listOf(
            "Nwish es la app que convierte PDF a Word. Descárgala desde su repositorio, instálala y vuelve a abrir el PDF.",
        ),
        canConvert = false,
    )
    is NwishStatus.Outdated -> PdfPrompt(
        "Actualiza Nwish",
        listOf("La versión de Nwish que tienes es muy vieja para trabajar con Amaranto. Descarga la última desde su repositorio."),
        canConvert = false,
    )
    NwishStatus.OtherSignature -> PdfPrompt(
        "Nwish está firmado con otra clave",
        listOf(
            "Android solo deja que Amaranto llame a la versión de Nwish publicada en su repositorio. Desinstala esta e instala esa.",
        ),
        canConvert = false,
    )
}

/** Memoria simple (no observable) de lo último que se mostró. */
private class LastPrompt {
    var value: PdfPrompt? = null
}

/**
 * Hoja que aparece al abrir un PDF: ofrece convertirlo con Nwish o, si no se puede, explica cómo
 * conseguir Nwish. [status] solo se mira mientras [visible].
 */
@Composable
internal fun PdfSheet(
    visible: Boolean,
    status: NwishStatus,
    onConvert: () -> Unit,
    onOpenRepository: () -> Unit,
    onClose: () -> Unit,
) {
    val memory = remember { LastPrompt() }
    if (visible) memory.value = pdfPromptFor(status)
    val shown = memory.value

    GlassSheet(
        visible = visible,
        title = shown?.title.orEmpty(),
        onDismiss = onClose,
    ) {
        shown?.lines?.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (shown?.canConvert == true) {
            SheetAction(AmarantoIcons.Document, "Convertir con Nwish", onClick = onConvert)
        } else {
            SheetAction(AmarantoIcons.Download, "Abrir repositorio de Nwish", onClick = onOpenRepository)
        }
        SheetAction(AmarantoIcons.Close, "Ahora no", onClick = onClose)
    }
}
