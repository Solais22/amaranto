package com.amaranto.feature.editor.ui.ribbon

import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.StyleCatalog
import com.amaranto.core.model.style.StyleSheet
import com.amaranto.core.model.style.StyleType
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost

/**
 * Galería de estilos: cada estilo se ve con su propio aspecto sobre un trozo de hoja. Arriba van
 * los de párrafo, debajo los de carácter y al final los botones para ver todos y quitar el de carácter.
 */
@Composable
internal fun StyleGallery(host: EditorHost) {
    val sheet = host.observe { state.document.styles }
    val paragraphId = host.state("estilo.aplicar").value
    val characterId = host.observe { state.caretFormat()?.styleId }
    val paragraphs = StyleCatalog.available(sheet, StyleType.PARAGRAPH)
    val characters = StyleCatalog.available(sheet, StyleType.CHARACTER)

    RibbonSection("Estilos de párrafo") {
        RibbonRow {
            paragraphs.forEach { style ->
                StyleChip(
                    style = style,
                    format = previewFormat(sheet, style),
                    selected = style.id == paragraphId,
                    onClick = { host.run("estilo.aplicar", CommandArgs.Text(style.id)) },
                )
            }
        }
    }
    RibbonSection("Estilos de carácter") {
        RibbonRow {
            characters.forEach { style ->
                StyleChip(
                    style = style,
                    format = previewFormat(sheet, style),
                    selected = style.id == characterId,
                    onClick = { host.run("estilo.aplicar", CommandArgs.Text(style.id)) },
                )
            }
        }
        RibbonList {
            RibbonPill(
                label = "Quitar estilo de carácter",
                onClick = { host.run("estilo.quitarCaracter") },
                enabled = host.state("estilo.quitarCaracter").enabled,
                icon = AmarantoIcons.FormatClear,
            )
            RibbonPill(
                label = "Panel de estilos",
                onClick = { host.ui.dialog = EditorDialog.STYLES },
                description = "Ver todos los estilos, crear uno nuevo o actualizar uno con el formato actual",
                icon = AmarantoIcons.Styles,
            )
        }
    }
}

/** El formato con que se dibuja el nombre del estilo: su cascada completa, sin el del documento. */
internal fun previewFormat(sheet: StyleSheet, style: Style): CharFormat {
    val character = style.id.takeIf { style.type == StyleType.CHARACTER }
    val paragraph = style.id.takeIf { style.type == StyleType.PARAGRAPH }
    // El catálogo puede traer estilos que el documento aún no tiene: se usa su propia definición.
    val known = sheet[style.id] != null
    return if (known) {
        sheet.resolveCharFormat(CharFormat(), character, paragraph)
    } else {
        sheet.put(style).resolveCharFormat(CharFormat(), character, paragraph)
    }
}

private val MonospaceFamilies = setOf("courier new", "consolas", "cousine", "liberation mono", "monospace")
private val SerifFamilies = setOf("georgia", "cambria", "times new roman", "caladea", "liberation serif", "garamond")

@Composable
private fun StyleChip(style: Style, format: CharFormat, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    val base = MaterialTheme.typography.labelLarge
    val scale = ((format.fontSizeHalfPoints ?: BaseHalfPoints) / BaseHalfPoints.toFloat())
        .coerceIn(GlassTokens.Editor.StylePreviewMinScale, GlassTokens.Editor.StylePreviewMaxScale)
    val family = format.fontFamily?.lowercase()
    val decoration = listOfNotNull(
        TextDecoration.Underline.takeIf { format.underline == true },
        TextDecoration.LineThrough.takeIf { format.strikethrough == true },
    ).let { if (it.isEmpty()) TextDecoration.None else TextDecoration.combine(it) }
    val text = TextStyle(
        fontSize = base.fontSize * scale,
        fontWeight = if (format.bold == true) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (format.italic == true) FontStyle.Italic else FontStyle.Normal,
        fontFamily = when (family) {
            in MonospaceFamilies -> FontFamily.Monospace
            in SerifFamilies -> FontFamily.Serif
            else -> null
        },
        textDecoration = decoration,
        color = format.color?.let { Color(it) } ?: GlassTokens.Colors.PaperInk,
        background = format.highlight?.let { Color(it) } ?: Color.Unspecified,
    )
    val shape = CircleShape
    Box(
        modifier = Modifier
            .sizeIn(minWidth = GlassTokens.Size.Touch, minHeight = GlassTokens.Size.Touch)
            .shapedPressClickable(CircleShape, onClick = onClick)
            .semantics {
                role = Role.Button
                this.selected = selected
                contentDescription = "Estilo ${style.name}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = GlassTokens.Size.ChipHeight)
                .clip(shape)
                .background(GlassTokens.Colors.Paper)
                .then(if (selected) Modifier.border(GlassTokens.Editor.CaretWidth, palette.accent, shape) else Modifier)
                .padding(horizontal = GlassTokens.Space.M),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = style.name, style = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Tamaño de letra que el documento usa por defecto, en medios puntos. */
private const val BaseHalfPoints = 22
