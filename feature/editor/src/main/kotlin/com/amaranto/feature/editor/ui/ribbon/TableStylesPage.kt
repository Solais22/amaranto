package com.amaranto.feature.editor.ui.ribbon

import com.amaranto.core.designsystem.motion.shapedPressClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableLook
import com.amaranto.core.model.block.TablePattern
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.edit.withLook
import com.amaranto.feature.editor.ui.EditorHost

/** Colores de la galería: gris, azul, naranja, verde, morado, turquesa y dorado. */
private val Accents = listOf(
    "gris" to 0xFF595959.toInt(),
    "azul" to 0xFF4472C4.toInt(),
    "naranja" to 0xFFED7D31.toInt(),
    "verde" to 0xFF70AD47.toInt(),
    "morado" to 0xFF7030A0.toInt(),
    "turquesa" to 0xFF2E9CA6.toInt(),
    "dorado" to 0xFFC99700.toInt(),
)

private val Patterns = listOf(
    Triple(TablePattern.GRID, "Con cuadrícula", "cuadrícula"),
    Triple(TablePattern.LIST, "De lista", "lista"),
    Triple(TablePattern.PLAIN, "Sin líneas", "sin líneas"),
)

private const val PreviewRows = 5
private const val PreviewColumns = 4

/** Galería de estilos: cada muestra es una tabla pequeña dibujada con el mismo código que la tabla real. */
@Composable
internal fun TableStylesPage(host: EditorHost) {
    val current = host.tableLook()
    for ((pattern, title, noun) in Patterns) {
        RibbonSection(title) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
                verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.S),
            ) {
                for ((name, accent) in Accents) {
                    val chosen = current?.pattern == pattern && current.accent == accent
                    LookThumbnail("Estilo $noun, $name", pattern, accent, current, chosen) {
                        // Las opciones elegidas se conservan al cambiar de estilo.
                        val base = current ?: TableLook(pattern, accent)
                        host.run("tabla.opcionesEstilo", CommandArgs.LookChoice(base.copy(pattern = pattern, accent = accent)))
                    }
                }
            }
        }
    }
}

@Composable
private fun LookThumbnail(
    name: String,
    pattern: TablePattern,
    accent: Int,
    current: TableLook?,
    chosen: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val look = remember(pattern, accent, current?.header, current?.total, current?.firstColumn, current?.lastColumn, current?.bandedRows, current?.bandedColumns) {
        (current ?: TableLook(pattern, accent)).copy(pattern = pattern, accent = accent)
    }
    val sample = remember(look) { previewTable().withLook(look) }
    val hairline = GlassTokens.Stroke.Hairline
    Canvas(
        modifier = Modifier
            .shapedPressClickable(RoundedCornerShape(GlassTokens.Space.Xs), onClick = onClick)
            .semantics {
                contentDescription = name
                selected = chosen
            }
            .size(GlassTokens.Size.LookThumbWidth, GlassTokens.Size.LookThumbHeight)
            .border(
                if (chosen) GlassTokens.Stroke.SwatchRing else hairline,
                if (chosen) palette.accent else palette.divider,
                RoundedCornerShape(GlassTokens.Space.Xs),
            )
            .padding(GlassTokens.Space.Xs),
    ) {
        drawSample(sample, hairline.toPx())
    }
}

private fun previewTable() = Table(
    List(PreviewColumns) { 1 },
    List(PreviewRows) { TableRow(List(PreviewColumns) { TableCell() }) },
)

/** Dibuja rellenos y líneas de cada celda de [table] repartidas por igual en el lienzo. */
private fun DrawScope.drawSample(table: Table, stroke: Float) {
    val cellWidth = size.width / table.columnCount
    val cellHeight = size.height / table.rows.size
    table.rows.forEachIndexed { r, row ->
        row.cells.forEachIndexed { c, cell ->
            val left = row.gridStart(c) * cellWidth
            val top = r * cellHeight
            val right = left + cell.gridSpan * cellWidth
            val bottom = top + cellHeight
            cell.shading?.let {
                drawRect(Color(it), Offset(left, top), androidx.compose.ui.geometry.Size(right - left, bottom - top))
            }
            drawLine(cell.borders.top, Offset(left, top), Offset(right, top), stroke)
            drawLine(cell.borders.bottom, Offset(left, bottom), Offset(right, bottom), stroke)
            drawLine(cell.borders.start, Offset(left, top), Offset(left, bottom), stroke)
            drawLine(cell.borders.end, Offset(right, top), Offset(right, bottom), stroke)
        }
    }
}

private fun DrawScope.drawLine(border: Border, from: Offset, to: Offset, stroke: Float) {
    if (border.style == BorderStyle.NONE) return
    drawLine(Color(border.color ?: 0xFF000000.toInt()), from, to, stroke)
}
