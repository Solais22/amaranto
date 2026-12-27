package com.amaranto.feature.editor.ui.ribbon

import com.amaranto.core.designsystem.motion.shapedRipple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.components.ButtonHint
import com.amaranto.core.designsystem.components.hintWhenDisabled
import com.amaranto.core.designsystem.components.rememberHintState
import com.amaranto.core.designsystem.glass.GlassElevation
import com.amaranto.core.designsystem.glass.glass
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.feature.editor.ui.BarButton

/**
 * Difumina el lado por el que una fila desplazable sigue: así el último control no parece
 * cortado y se entiende que hay más. Va antes de `horizontalScroll`.
 */
internal fun Modifier.fadeSides(scroll: ScrollState): Modifier = drawWithContent {
    val fade = GlassTokens.Space.L.toPx().coerceAtMost(size.width / 2f)
    // La capa sobresale por arriba y por abajo para no recortar el brillo de lo elegido.
    val overflow = GlassTokens.Shadow.Spread.toPx()
    val area = Size(fade, size.height + overflow * 2)
    drawIntoCanvas { canvas ->
        // La máscara solo afecta a lo dibujado en esta capa, no al fondo.
        canvas.saveLayer(Rect(0f, -overflow, size.width, size.height + overflow), Paint())
        drawContent()
        if (scroll.value > 0) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.Black), startX = 0f, endX = fade,
                ),
                topLeft = Offset(0f, -overflow),
                size = area,
                blendMode = BlendMode.DstIn,
            )
        }
        if (scroll.value < scroll.maxValue) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width,
                ),
                topLeft = Offset(size.width - fade, -overflow),
                size = area,
                blendMode = BlendMode.DstIn,
            )
        }
        canvas.restore()
    }
}

/** Una fila de controles que se desplaza de lado, con rebote en los extremos. */
@Composable
internal fun RibbonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .fadeSides(scroll)
            .horizontalScroll(scroll)
            // El margen va dentro del desplazamiento: así la sombra de las píldoras no se recorta.
            .padding(horizontal = GlassTokens.Space.S, vertical = GlassTokens.Space.Xs),
        horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Si las píldoras ocupan todo el ancho, una debajo de otra. */
private val LocalWidePills = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Opciones con nombre de un apartado: en vertical y a todo el ancho, en todas las pestañas.
 */
@Composable
internal fun RibbonList(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GlassTokens.Space.S, vertical = GlassTokens.Space.Xs),
        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalWidePills provides true, content = content)
    }
}

/** Un grupo de controles con su rótulo. */
@Composable
internal fun RibbonSection(title: String, id: String = title, content: @Composable () -> Unit) {
    val menu = LocalRibbonMenu.current
    // Sin menú (pestañas Revisar, Vista, Figura, Tabla) la sección se ve como siempre.
    if (menu == null || !menu.active) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = LocalGlassPalette.current.contentSecondary,
                modifier = Modifier
                    .padding(start = GlassTokens.Space.S)
                    .semantics { heading() },
            )
            content()
        }
        return
    }
    when (menu.openId) {
        // Primer nivel: una fila por sección, con la flecha de «hay más».
        null -> MenuRow(title) { menu.open(id, title) }
        // Segundo nivel: solo la sección abierta; su nombre va en la cabecera del panel.
        id -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xxs),
        ) { content() }
        else -> Unit
    }
}

/** El dibujo que acompaña a cada sección en el menú, para reconocerla de un vistazo. */
private fun sectionIcon(title: String): ImageVector = when (title) {
    // Inicio
    "Copiar y pegar formato" -> AmarantoIcons.FormatCopy
    "Buscar y reemplazar" -> AmarantoIcons.Search
    "Subrayado doble y orden" -> AmarantoIcons.Underline
    "Saltos de página" -> AmarantoIcons.PageBreak
    "Letra capital" -> AmarantoIcons.Capitalize
    "Marco y fondo del párrafo" -> AmarantoIcons.BorderPreset
    "Cambiar mayúsculas" -> AmarantoIcons.Uppercase
    "Versalitas y espaciado" -> AmarantoIcons.Text
    "Limpiar texto" -> AmarantoIcons.Eraser
    "Seleccionar texto" -> AmarantoIcons.SelectionCount
    "Mover y niveles" -> AmarantoIcons.MoveUp
    "Interlineado" -> AmarantoIcons.LineSpacing
    "Espacio antes y después del párrafo" -> AmarantoIcons.ParagraphSpacing
    "Sangría especial" -> AmarantoIcons.IndentSpecial
    "Tabuladores" -> AmarantoIcons.TabStops
    "Estilos de párrafo" -> AmarantoIcons.Styles
    "Estilos de carácter" -> AmarantoIcons.TextColor
    // Insertar
    "Tabla" -> AmarantoIcons.Table
    "Texto a tabla · selecciona párrafos" -> AmarantoIcons.Table
    "Imagen" -> AmarantoIcons.Image
    "Enlace" -> AmarantoIcons.Link
    "Referencias" -> AmarantoIcons.Toc
    "Objetos" -> AmarantoIcons.TextBox
    "Páginas" -> AmarantoIcons.BlankPage
    "Encabezado y pie" -> AmarantoIcons.Header
    "Texto" -> AmarantoIcons.Symbol
    "Formas", "Formato de la forma" -> AmarantoIcons.Shapes
    "Formato del cuadro de texto" -> AmarantoIcons.BoxFrame
    "Filas y columnas" -> AmarantoIcons.TableRowBelow
    "Tamaño · arrastra los puntos de la tabla" -> AmarantoIcons.FitContent
    "Seleccionar" -> AmarantoIcons.SelectAll
    "Celdas" -> AmarantoIcons.MergeCells
    "Posición y orden" -> AmarantoIcons.MoveFree
    "Posición y ajuste" -> AmarantoIcons.WrapSquare
    "Tamaño de celda" -> AmarantoIcons.EqualRows
    "Estilos de tabla" -> AmarantoIcons.TableLook
    "Bordes de la selección" -> AmarantoIcons.BorderPreset
    // Diseño
    "Juego de estilos" -> AmarantoIcons.StyleSet
    "Espaciado entre párrafos" -> AmarantoIcons.ParagraphSpacing
    "Color de página" -> AmarantoIcons.Palette
    // Disposición
    "Orientación" -> AmarantoIcons.Landscape
    "Saltos" -> AmarantoIcons.SectionBreak
    "Márgenes" -> AmarantoIcons.Margins
    "Tamaño" -> AmarantoIcons.PageSize
    "Sangría izquierda y derecha" -> AmarantoIcons.IndentIncrease
    "Marca y borde" -> AmarantoIcons.BoxFrame
    "Columnas" -> AmarantoIcons.TextColumns
    "Ecuación" -> AmarantoIcons.Equation
    "Dibujar" -> AmarantoIcons.Pen
    "Tema de color" -> AmarantoIcons.ColorTheme
    "Márgenes simétricos" -> AmarantoIcons.MarginsMirror
    "Insertar nueva hoja" -> AmarantoIcons.SheetAdd
    "Reorganizar hojas" -> AmarantoIcons.SheetReorder
    "En la selección" -> AmarantoIcons.SelectionCount
    "En el documento" -> AmarantoIcons.DocumentCount
    "Leer en voz alta" -> AmarantoIcons.ReadAloud
    "Ir a un cambio o comentario" -> AmarantoIcons.ChangeNav
    "Mostrar para revisión" -> AmarantoIcons.MarkupView
    "Control de cambios" -> AmarantoIcons.TrackChanges
    "Comentarios" -> AmarantoIcons.Comments
    "Ortografía" -> AmarantoIcons.Spelling
    "Gramática" -> AmarantoIcons.GrammarCheck
    "Comparar documentos" -> AmarantoIcons.Compare
    "Restringir edición" -> AmarantoIcons.Lock
    "Accesibilidad" -> AmarantoIcons.Accessibility2
    "Forma" -> AmarantoIcons.ShapeForm
    "Giro" -> AmarantoIcons.Rotation
    "Orden" -> AmarantoIcons.LayerOrder
    "Márgenes internos" -> AmarantoIcons.CellPadding
    "Esquinas" -> AmarantoIcons.RoundCorner
    "Fórmula · resultado en la celda" -> AmarantoIcons.Formula
    "Tabla a texto" -> AmarantoIcons.TableToText
    "Color · elige qué pintar" -> AmarantoIcons.PaintBucket
    "Estilo de la tabla" -> AmarantoIcons.TableLook
    "Cuadrícula" -> AmarantoIcons.Grid
    "Modos" -> AmarantoIcons.ViewModes
    "Navegación" -> AmarantoIcons.NavPane
    "Zoom" -> AmarantoIcons.Zoom
    else -> when {
        title.startsWith("Cambios (") -> AmarantoIcons.ChangeList
        title.startsWith("Configurar hoja") -> AmarantoIcons.SheetSetup
        else -> AmarantoIcons.Document
    }
}

/** Fila del primer nivel del menú: icono, nombre de la sección y una flecha hacia su contenido. */
@Composable
private fun MenuRow(title: String, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GlassTokens.Size.Touch)
            .pressClickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = GlassTokens.Space.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = sectionIcon(title),
            contentDescription = null,
            tint = palette.content,
            modifier = Modifier.size(GlassTokens.Size.Icon),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.content,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = GlassTokens.Space.S),
        )
        Icon(
            imageVector = AmarantoIcons.ChevronRight,
            contentDescription = null,
            tint = palette.contentSecondary,
            modifier = Modifier.size(GlassTokens.Size.Icon),
        )
    }
}

/** Separación entre dos grupos de botones de una misma fila. */
@Composable
internal fun RibbonDivider() {
    Box(
        Modifier
            .padding(horizontal = GlassTokens.Space.Xxs)
            .size(GlassTokens.Stroke.Hairline, GlassTokens.Size.Icon)
            .background(LocalGlassPalette.current.divider),
    )
}

/**
 * Píldora que ejecuta una acción. Con [selected] distinto de null es una elección y se
 * rellena con el acento cuando es la puesta. [shrinks] recorta el rótulo cuando falta sitio;
 * solo sirve donde el ancho disponible tiene límite (en una fila desplazable dejaría el
 * rótulo con ancho cero).
 */
@Composable
internal fun RibbonPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean? = null,
    enabled: Boolean = true,
    trailing: ImageVector? = null,
    description: String? = null,
    shrinks: Boolean = false,
    /** Color propio del icono (por ejemplo, una muestra de color); null usa el del texto. */
    iconTint: androidx.compose.ui.graphics.Color? = null,
    /** Círculo de color que va delante del rótulo en lugar del icono (temas, juegos de estilos). */
    swatch: androidx.compose.ui.graphics.Color? = null,
) {
    val palette = LocalGlassPalette.current
    val on = selected == true
    val color = if (on) palette.onAccent else palette.content
    val hint = rememberHintState()
    // Solo las píldoras cuyo rótulo no lo dice todo tienen nombre que enseñar.
    val longPress: (() -> Unit)? = if (description != null) hint::show else null
    val source = remember { MutableInteractionSource() }
    val wide = LocalWidePills.current
    val width = if (wide) Modifier.fillMaxWidth() else Modifier
    Box(
        modifier = modifier
            .then(width)
            .pressClickable(
                onClick = onClick,
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = description?.let { "Ver el nombre" },
                onLongClick = longPress,
                interactionSource = source,
                showRipple = false,
            )
            .hintWhenDisabled(enabled || description == null, hint)
            .semantics {
                if (selected != null) this.selected = selected
                if (description != null) contentDescription = description
            }
            .sizeIn(minWidth = GlassTokens.Size.Touch, minHeight = GlassTokens.Size.Touch),
        contentAlignment = Alignment.Center,
    ) {
        if (description != null) ButtonHint(description, hint)
        Row(
            modifier = width
                .alpha(if (enabled) 1f else GlassTokens.Alpha.Disabled)
                .glass(
                    shape = CircleShape,
                    elevation = GlassElevation.Flat,
                    tint = if (on) {
                        palette.accent
                    } else {
                        GlassTokens.Colors.GlassWhite.copy(alpha = GlassTokens.Alpha.FaintChip)
                    },
                )
                // Contorno: la elegida lo lleva claro sobre el relleno y las demás uno tenue, para que
                // la elección no dependa solo del color.
                .then(
                    if (selected == null) {
                        Modifier
                    } else {
                        Modifier.border(
                            GlassTokens.Stroke.Hairline,
                            if (on) palette.onAccent.copy(alpha = GlassTokens.Alpha.Highlight) else palette.divider,
                            CircleShape,
                        )
                    },
                )
                .shapedRipple(source, CircleShape)
                .heightIn(min = GlassTokens.Size.ChipHeight)
                .padding(horizontal = GlassTokens.Space.M),
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (swatch != null) {
                // El aro claro separa la muestra del relleno de la píldora elegida.
                Box(
                    Modifier
                        .size(GlassTokens.Size.IconSmall)
                        .background(swatch, CircleShape)
                        .border(
                            GlassTokens.Stroke.Hairline,
                            if (on) palette.onAccent else palette.divider,
                            CircleShape,
                        ),
                )
            } else if (icon != null) {
                Icon(icon, contentDescription = null, Modifier.size(GlassTokens.Size.IconSmall), tint = iconTint ?: color)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // Si no cabe, se recorta el rótulo y no el icono que lo sigue.
                modifier = if (shrinks) Modifier.weight(1f, fill = false) else Modifier,
            )
            if (trailing != null) {
                Icon(trailing, contentDescription = null, Modifier.size(GlassTokens.Size.IconSmall), tint = color)
            }
        }
    }
}

/** Un valor con sus botones para bajarlo y subirlo. [name] dice de qué valor se trata. */
@Composable
internal fun Stepper(
    name: String,
    value: String,
    onLess: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BarButton(AmarantoIcons.Minus, "Disminuir $name", onClick = onLess, enabled = enabled)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = LocalGlassPalette.current.content,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .widthIn(min = GlassTokens.Size.IconLarge)
                .semantics { contentDescription = "$name: $value" },
        )
        BarButton(AmarantoIcons.Plus, "Aumentar $name", onClick = onMore, enabled = enabled)
    }
}

/** Abre una paleta: el icono y, debajo, una raya con el color que hay puesto. */
@Composable
internal fun ColorButton(
    icon: ImageVector,
    description: String,
    current: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        BarButton(icon, description, onClick = onClick)
        Box(
            Modifier
                .offset(y = -GlassTokens.Space.Xs)
                .size(GlassTokens.Size.Icon, GlassTokens.Space.Xs)
                .background(
                    current?.let { Color(it) } ?: LocalGlassPalette.current.contentTertiary,
                    CircleShape,
                ),
        )
    }
}

/** Una muestra de color; null es "sin color". */
@Composable
internal fun Swatch(
    color: Int?,
    name: String,
    selected: Boolean,
    icon: ImageVector = AmarantoIcons.Close,
    onClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val hint = rememberHintState()
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressClickable(
                onClick = onClick,
                onLongClickLabel = "Ver el nombre",
                onLongClick = hint::show,
                interactionSource = source,
                showRipple = false,
            )
            .semantics {
                contentDescription = name
                this.selected = selected
            }
            .size(GlassTokens.Size.Touch),
        contentAlignment = Alignment.Center,
    ) {
        ButtonHint(name, hint)
        Box(
            modifier = Modifier
                .size(GlassTokens.Size.Swatch)
                .border(
                    width = if (selected) GlassTokens.Stroke.SwatchRing else GlassTokens.Stroke.Hairline,
                    color = if (selected) palette.accent else palette.divider,
                    shape = CircleShape,
                )
                .padding(GlassTokens.Space.Xs)
                .background(color?.let { Color(it) } ?: Color.Transparent, CircleShape)
                .shapedRipple(source, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (color == null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(GlassTokens.Size.IconSmall),
                    tint = palette.contentSecondary,
                )
            }
        }
    }
}

/** Difumina el borde de abajo mientras queden opciones por ver. */
internal fun Modifier.fadeBottom(scroll: ScrollState): Modifier = drawWithContent {
    val fade = GlassTokens.Size.Touch.toPx().coerceAtMost(size.height / 2f)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
        drawContent()
        if (scroll.canScrollForward) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height,
                ),
                topLeft = Offset(0f, size.height - fade),
                size = Size(size.width, fade),
                blendMode = BlendMode.DstIn,
            )
        }
        canvas.restore()
    }
}
