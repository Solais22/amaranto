package com.amaranto.feature.editor.ui

import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.model.Outline
import com.amaranto.feature.editor.canvas.ViewMode

/**
 * Barra del modo lectura: saltar al título anterior o siguiente, abrir el panel de navegación
 * y salir. Sustituye a la cinta mientras se lee.
 */
@Composable
fun ReadingBar(host: EditorHost, visible: Boolean) {
    val settings = LocalGlassSettings.current
    val palette = LocalGlassPalette.current

    fun jump(forward: Boolean) {
        val headings = Outline.of(host.session.state.document)
        val block = host.session.state.selection.focus.blockIndex
        val target = if (forward) Outline.next(headings, block) else Outline.previous(headings, block)
        when {
            headings.isEmpty() -> host.ui.notify("Este documento no tiene títulos")
            target == null -> host.ui.notify(if (forward) "No hay más títulos" else "No hay títulos antes de aquí")
            else -> host.goTo(target)
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(settings.fadeSpec()) + slideInVertically(settings.motionSpring()) { it },
            exit = fadeOut(settings.fadeSpec()) + slideOutVertically(settings.motionSpring()) { it },
        ) {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = GlassTokens.Space.S)
                    .semantics { paneTitle = "Barra de lectura" }
                    .glass(
                        shape = CircleShape,
                        elevation = GlassElevation.Floating,
                        tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
                    )
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = GlassTokens.Space.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeItem("Anterior", AmarantoIcons.ChevronUp, "Ir al título anterior") { jump(forward = false) }
                ModeItem("Siguiente", AmarantoIcons.ChevronDown, "Ir al título siguiente") { jump(forward = true) }
                ModeItem("Navegación", AmarantoIcons.Logs, "Abrir el panel de navegación") {
                    host.ui.dialog = EditorDialog.OUTLINE
                }
                ModeItem("Salir", AmarantoIcons.Close, "Salir del modo lectura") { host.enter(ViewMode.EDIT) }
            }
        }
    }
}

/** El botón que saca del modo enfoque; es lo único que se ve fuera de la hoja. */
@Composable
fun FocusExit(onClick: () -> Unit, visible: Boolean) {
    val settings = LocalGlassSettings.current
    val palette = LocalGlassPalette.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(settings.fadeSpec()),
            exit = fadeOut(settings.fadeSpec()),
        ) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(GlassTokens.Space.S)
                    .glass(
                        shape = CircleShape,
                        elevation = GlassElevation.Floating,
                        tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
                    ),
            ) {
                ModeItem("Salir del enfoque", AmarantoIcons.Close, "Salir del modo enfoque", onClick)
            }
        }
    }
}

@Composable
private fun ModeItem(label: String, icon: ImageVector, description: String, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .shapedPressClickable(CircleShape, onClick = onClick)
            .semantics { contentDescription = description }
            .heightIn(min = GlassTokens.Size.Touch)
            .padding(horizontal = GlassTokens.Space.M),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
        ) {
            Icon(icon, contentDescription = null, tint = palette.content)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.content,
                maxLines = 1,
            )
        }
    }
}

/** La barra de un documento abierto para leer: pasar a Editar o al modo lectura. */
@Composable
fun ViewOnlyBar(visible: Boolean, onEdit: () -> Unit, onRead: () -> Unit) {
    val settings = LocalGlassSettings.current
    val palette = LocalGlassPalette.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(settings.fadeSpec()) + slideInVertically(settings.motionSpring()) { it },
            exit = fadeOut(settings.fadeSpec()) + slideOutVertically(settings.motionSpring()) { it },
        ) {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = GlassTokens.Space.S)
                    .semantics { paneTitle = "Documento en solo lectura" }
                    .glass(
                        shape = CircleShape,
                        elevation = GlassElevation.Floating,
                        tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
                    )
                    .padding(horizontal = GlassTokens.Space.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeItem("Editar", AmarantoIcons.Edit, "Editar el documento", onEdit)
                ModeItem("Leer", AmarantoIcons.Reading, "Abrir en modo lectura", onRead)
            }
        }
    }
}
