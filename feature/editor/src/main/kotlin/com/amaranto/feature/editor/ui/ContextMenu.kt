package com.amaranto.feature.editor.ui

import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.MotionTokens
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.input.PlainClipboard
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextReserve
import com.amaranto.core.model.block.TextWrap
import com.amaranto.feature.editor.canvas.ObjectMenuMode
import com.amaranto.feature.editor.ui.ribbon.RibbonPage
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.feature.editor.canvas.CanvasContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Menú flotante de vidrio junto a la selección: encima de ella si cabe y, si no, debajo.
 * Sigue a la hoja cuando se desplaza.
 */
@Composable
fun ContextMenu(
    context: CanvasContext,
    bounds: EditorBounds,
    layout: State<DocumentLayout?>,
    revision: () -> Int,
    clipboard: PlainClipboard,
    onFormat: () -> Unit,
    onObjectFormat: (RibbonPage?) -> Unit,
) {
    val settings = LocalGlassSettings.current
    val picture by remember(context) {
        derivedStateOf {
            revision()
            context.selectedImage()?.second?.image
        }
    }
    val hasSelection by remember(context) {
        derivedStateOf {
            revision()
            !context.session.state.selection.isCollapsed
        }
    }

    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            AnimatedVisibility(
                visible = context.ui.menuVisible && context.ui.drag == null && context.ui.objectDrag == null,
                enter = fadeIn(settings.fadeSpec()) +
                    scaleIn(settings.motionSpring(), initialScale = MotionTokens.PressScale),
                exit = fadeOut(settings.fadeSpec()),
            ) {
                val image = picture
                if (image != null) {
                    ObjectMenuRow(context, image, onObjectFormat)
                } else {
                    MenuRow(context, hasSelection, clipboard, onFormat)
                }
            }
        },
    ) { measurables, constraints ->
        val margin = GlassTokens.Space.S.roundToPx()
        val gap = GlassTokens.Editor.MenuGap.roundToPx()
        // Hay una asa encima del final de la selección y otra debajo del principio.
        val handles = (GlassTokens.Editor.HandleRadius * 2).roundToPx()
        val child = Constraints(maxWidth = max(0, constraints.maxWidth - 2 * margin))
        val placeables = measurables.map { it.measure(child) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Estas lecturas, hechas al colocar, mueven el menú sin volver a medirlo.
            revision()
            if (layout.value == null) return@layout
            val area = bounds.canvasInRoot()
            val anchor = selectionAnchor(context, area) ?: return@layout
            for (placeable in placeables) {
                val x = (anchor.center.x - placeable.width / 2f).roundToInt()
                    .coerceIn(margin, max(margin, constraints.maxWidth - placeable.width - margin))
                var y = anchor.top.roundToInt() - handles - gap - placeable.height
                if (y < area.top) y = anchor.bottom.roundToInt() + handles + gap
                val lowest = max(area.top.roundToInt(), area.bottom.roundToInt() - placeable.height)
                placeable.place(x, y.coerceIn(area.top.roundToInt(), lowest))
            }
        }
    }
}

/** Zona de la selección dentro de la parte visible de la hoja, en coordenadas de la pantalla. */
private fun selectionAnchor(context: CanvasContext, area: Rect): Rect? {
    context.selectedImage()?.let { (page, fragment) ->
        val viewport = context.viewport
        if (!viewport.ready || page >= viewport.stack.count) return null
        val corner = viewport.toScreen(page, fragment.bounds.left, fragment.bounds.top)
        val far = viewport.toScreen(page, fragment.bounds.right, fragment.bounds.bottom)
        val x = area.left + (corner.x + far.x) / 2f
        return Rect(x, area.top + corner.y.coerceIn(0f, area.height), x, area.top + far.y.coerceIn(0f, area.height))
    }
    val selection = context.session.state.selection
    val start = context.caretOnScreen(selection.start) ?: return null
    val end = context.caretOnScreen(selection.end) ?: return null
    val sameLine = abs(start.first.y - end.first.y) < 1f
    val middle = if (sameLine) (start.first.x + end.first.x) / 2f else area.width / 2f
    val top = min(start.first.y, end.first.y).coerceIn(0f, area.height)
    val bottom = max(start.second.y, end.second.y).coerceIn(0f, area.height)
    val x = area.left + middle
    return Rect(x, area.top + top, x, area.top + bottom)
}

@Composable
private fun MenuRow(
    context: CanvasContext,
    hasSelection: Boolean,
    clipboard: PlainClipboard,
    onFormat: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val session = context.session
    val ui = context.ui
    fun close(action: () -> Unit): () -> Unit = {
        action()
        ui.menuVisible = false
    }
    // Seleccionar deja el menú abierto para actuar sobre lo seleccionado.
    fun keep(command: String): () -> Unit = {
        session.execute(command)
        ui.caretHandle = false
        ui.menuVisible = true
    }

    Row(
        modifier = Modifier
            .semantics { paneTitle = "Menú de selección" }
            // Casi opaco: debajo está la hoja blanca y el texto debe leerse bien.
            .glass(
                shape = CircleShape,
                elevation = GlassElevation.Floating,
                tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
            )
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = GlassTokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (session.editor.cannotEdit) {
            if (hasSelection) MenuItem("Copiar", close { session.copy(clipboard) })
            MenuItem("Todo", keep("seleccion.todo"), description = "Seleccionar todo")
        } else if (hasSelection) {
            MenuItem("Cortar", close { session.cut(clipboard) })
            MenuItem("Copiar", close { session.copy(clipboard) })
            MenuItem("Pegar", close { session.paste(clipboard) })
            MenuItem("Solo texto", close { session.pastePlain(clipboard) }, description = "Pegar solo el texto, sin formato")
            MenuItem("Formato…", onFormat)
            MenuItem("Todo", keep("seleccion.todo"), description = "Seleccionar todo")
        } else {
            MenuItem("Pegar", close { session.paste(clipboard) })
            MenuItem("Solo texto", close { session.pastePlain(clipboard) }, description = "Pegar solo el texto, sin formato")
            MenuItem("Seleccionar", keep("seleccion.palabra"), description = "Seleccionar palabra")
            MenuItem("Todo", keep("seleccion.todo"), description = "Seleccionar todo")
        }
    }
}

/**
 * El menú de una imagen o figura: lo principal, o la página que se haya abierto (ajuste del
 * texto, alineado) o el aviso que sale tras soltar el objeto.
 */
@Composable
private fun ObjectMenuRow(context: CanvasContext, image: Image, onObjectFormat: (RibbonPage?) -> Unit) {
    val palette = LocalGlassPalette.current
    val ui = context.ui
    val session = context.session
    fun close(action: () -> Unit): () -> Unit = {
        action()
        ui.menuVisible = false
    }
    fun go(mode: ObjectMenuMode): () -> Unit = { ui.objectMode = mode }
    fun align(horizontal: Int?, vertical: Int?): () -> Unit = {
        context.alignSelected(horizontal, vertical)
        ui.objectMode = ObjectMenuMode.PLACED
    }

    Row(
        modifier = Modifier
            .semantics { paneTitle = "Menú del objeto" }
            .glass(
                shape = CircleShape,
                elevation = GlassElevation.Floating,
                tint = palette.sheet.copy(alpha = GlassTokens.Alpha.SheetTint),
            )
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = GlassTokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (ui.objectMode) {
            ObjectMenuMode.MAIN -> {
                MenuItem(
                    "Mover libremente",
                    {
                        // La imagen pasa a flotar y el menú cambia a «Dejar aquí» mientras se arrastra.
                        session.execute("imagen.mover", CommandArgs.Nudge(0, 0))
                        ui.objectMode = ObjectMenuMode.PLACED
                    },
                    AmarantoIcons.MoveFree,
                    "Mover libremente: arrastra el objeto con el dedo y pulsa Dejar aquí",
                )
                MenuItem("Al frente", { session.execute("imagen.alFrente") }, AmarantoIcons.BringFront, "Traer al frente, delante del texto")
                MenuItem("Atrás", { session.execute("imagen.alFondo") }, AmarantoIcons.SendBack, "Enviar atrás, detrás del texto")
                MenuItem("Alinear", go(ObjectMenuMode.ALIGN), AmarantoIcons.ObjectAlign)
                MenuItem("Ajuste", go(ObjectMenuMode.WRAP), AmarantoIcons.WrapSquare, "Ajuste del texto alrededor")
                if (image.shape != null) {
                    MenuItem("Editar", close { onObjectFormat(RibbonPage.SHAPE_STROKE) }, AmarantoIcons.Edit, "Editar contorno, relleno y transparencia de la forma")
                    MenuItem("Medidas", close { ui.shapeProperties() }, AmarantoIcons.Ruler, "Ver lo que mide la forma y darle un tamaño exacto en centímetros")
                } else {
                    MenuItem("Formato", close { onObjectFormat(null) }, AmarantoIcons.Edit, "Brillo, contraste, giro y más")
                }
                MenuItem("Borrar", close { session.execute("edicion.borrarAtras") }, AmarantoIcons.Trash)
            }
            ObjectMenuMode.WRAP -> {
                MenuItem("Atrás", go(ObjectMenuMode.MAIN), AmarantoIcons.Back, "Volver al menú del objeto")
                MenuItem("En línea", { session.execute("imagen.ajusteTexto", CommandArgs.Wrapping(TextWrap.INLINE)) }, AmarantoIcons.WrapInline)
                MenuItem("Alrededor", { session.execute("imagen.ajusteTexto", CommandArgs.Wrapping(TextWrap.SQUARE)) }, AmarantoIcons.WrapSquare)
                MenuItem("Arriba y abajo", { session.execute("imagen.ajusteTexto", CommandArgs.Wrapping(TextWrap.TOP_AND_BOTTOM)) }, AmarantoIcons.WrapTopBottom)
                MenuItem("Detrás", { session.execute("imagen.ajusteTexto", CommandArgs.Wrapping(TextWrap.BEHIND)) }, AmarantoIcons.WrapBehind)
                MenuItem("Delante", { session.execute("imagen.ajusteTexto", CommandArgs.Wrapping(TextWrap.IN_FRONT)) }, AmarantoIcons.WrapFront)
                if ((image.wrap == TextWrap.BEHIND || image.wrap == TextWrap.IN_FRONT) && !image.fromPageTop) {
                    val reserving = image.reserve != TextReserve.NONE
                    MenuItem(
                        if (reserving) "No apartar" else "Apartar texto",
                        { session.execute("imagen.apartarTexto") },
                        AmarantoIcons.WrapTopBottom,
                        "El objeto sigue suelto y el texto pasa por arriba y por abajo de él",
                    )
                }
            }
            ObjectMenuMode.ALIGN -> {
                MenuItem("Atrás", go(ObjectMenuMode.MAIN), AmarantoIcons.Back, "Volver al menú del objeto")
                MenuItem("Izquierda", align(-1, null), AmarantoIcons.AlignStart)
                MenuItem("Centro", align(0, null), AmarantoIcons.AlignCenter)
                MenuItem("Derecha", align(1, null), AmarantoIcons.AlignEnd)
                MenuItem("Arriba", align(null, -1), AmarantoIcons.AlignTop)
                MenuItem("Medio", align(null, 0), AmarantoIcons.AlignMiddle)
                MenuItem("Abajo", align(null, 1), AmarantoIcons.AlignBottom)
            }
            ObjectMenuMode.PLACED -> {
                MenuItem("Dejar aquí", close { }, AmarantoIcons.Check, "Dejar el objeto donde está")
                MenuItem("Alinear", go(ObjectMenuMode.ALIGN), AmarantoIcons.ObjectAlign)
                MenuItem("Más", go(ObjectMenuMode.MAIN), AmarantoIcons.More, "Más opciones del objeto")
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit, icon: ImageVector? = null, description: String? = null) {
    Box(
        modifier = Modifier
            .shapedPressClickable(CircleShape, onClick = onClick)
            .semantics { if (description != null) contentDescription = description }
            .heightIn(min = GlassTokens.Size.Touch)
            .padding(horizontal = GlassTokens.Space.M),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = LocalGlassPalette.current.content)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = LocalGlassPalette.current.content,
                maxLines = 1,
            )
        }
    }
}
