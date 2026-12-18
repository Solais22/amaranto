package com.amaranto.feature.editor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.contentMaxWidth
import com.amaranto.data.documents.SaveStatus

private val SaveStatus.label: String
    get() = when (this) {
        SaveStatus.SAVED -> "Guardado"
        SaveStatus.SAVING -> "Guardando…"
        SaveStatus.UNSAVED -> "Sin guardar"
    }

/**
 * Barra superior: atrás, nombre del documento, buscar, ajustar al ancho, deshacer y más. Con
 * [compact] (teclado abierto) se encoge para dejarle alto a la hoja. [status] es null mientras
 * no hay documento abierto; tocar el nombre permite cambiarlo.
 */
@Composable
fun EditorTopBar(
    title: String,
    status: SaveStatus?,
    host: EditorHost,
    compact: Boolean,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onMore: () -> Unit,
    viewOnly: Boolean = false,
    onNavigation: (() -> Unit)? = null,
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .widthIn(max = contentMaxWidth())
            .fillMaxWidth()
            .padding(
                horizontal = GlassTokens.Space.Xs,
                vertical = if (compact) GlassTokens.Space.Xxs else GlassTokens.Space.S,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(AmarantoIcons.Back, "Atrás", onClick = onBack, size = GlassTokens.Size.RoundButtonSmall)
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    enabled = status != null,
                    onClickLabel = "Cambiar nombre",
                    role = Role.Button,
                    onClick = onRename,
                )
                .heightIn(min = GlassTokens.Size.Touch)
                .padding(horizontal = GlassTokens.Space.Xs),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (!compact && status != null) {
                Text(
                    text = if (viewOnly) "Solo lectura" else status.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (onNavigation != null) BarButton(AmarantoIcons.Toc, "Navegación", onClick = onNavigation)
        BarButton(AmarantoIcons.Search, "Buscar", onClick = { host.ui.openFind() })
        BarButton(AmarantoIcons.Info, "¿Qué quieres hacer?", onClick = { host.ui.dialog = EditorDialog.FEATURES })
        BarButton(AmarantoIcons.FitWidth, "Ajustar al ancho", onClick = host.context.viewport::fitWidth)
        CommandButton(
            host.session, host.revision, "edicion.deshacer", AmarantoIcons.Undo, "Deshacer", toggles = false,
        )
        BarButton(AmarantoIcons.More, "Más opciones", onClick = onMore)
    }
}
