package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.motion.pressClickable
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.selectedPicture
import com.amaranto.core.engine.layout.pageSetup
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.amaranto.core.engine.insert.linkUnderCaret
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.ImageTone
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.edit.BorderPreset
import com.amaranto.core.model.edit.TableStyle
import com.amaranto.feature.editor.ui.CommandButton
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost

private val TableRows = 1..20

/** Más columnas no caben con comodidad en una hoja vista en el teléfono. */
private val TableColumns = 1..8

/** Lo que se puede elegir de un toque; lo que pase de aquí, con los botones de más y menos. */
private const val GridRows = 4
private const val GridColumns = 7

@Composable
internal fun InsertTab(host: EditorHost) {
    // Las herramientas de una tabla ya puesta están en la pestaña «Tabla».
    TableSection(host)
    RibbonSection("Imagen") {
        RibbonRow {
            RibbonPill(
                "Desde la galería",
                onClick = host.ui.pickImage,
                icon = AmarantoIcons.Image,
                description = "Insertar una imagen de la galería",
            )
            RibbonPill(
                "Pegar imagen",
                onClick = host.ui.pasteImage,
                icon = AmarantoIcons.ClipboardImage,
                description = "Insertar la imagen copiada en el portapapeles",
            )
        }
    }
    LinkSection(host)
    RibbonSection("Referencias") {
        RibbonRow {
            val toc = host.state("references.insertToc")
            RibbonPill(
                "Índice",
                icon = AmarantoIcons.Toc,
                onClick = { host.run("references.insertToc") },
                enabled = toc.enabled,
                description = "Insertar un índice con los títulos del documento, o regenerar el que ya existe",
            )
            val update = host.state("references.updateToc")
            RibbonPill(
                "Actualizar índice",
                icon = AmarantoIcons.TocUpdate,
                onClick = { host.run("references.updateToc") },
                enabled = update.enabled,
            )
        }
        RibbonRow {
            val caption = host.state("references.caption")
            RibbonPill(
                "Leyenda de figura",
                icon = AmarantoIcons.CaptionFigure,
                onClick = { host.run("references.caption", CommandArgs.Text("Figura")) },
                enabled = caption.enabled,
                description = "Añadir «Figura N» bajo la imagen o el párrafo actual",
            )
            RibbonPill(
                "Leyenda de tabla",
                icon = AmarantoIcons.CaptionTable,
                onClick = { host.run("references.caption", CommandArgs.Text("Tabla")) },
                enabled = caption.enabled,
                description = "Añadir «Tabla N» sobre la tabla actual",
            )
        }
    }
    ShapesSection(host)
    TextBoxFormatSection(host)
    RibbonSection("Objetos") {
        RibbonRow {
            val box = host.state("insert.textBox")
            RibbonPill(
                "Cuadro de texto",
                icon = AmarantoIcons.TextBox,
                onClick = { host.run("insert.textBox") },
                enabled = box.enabled,
                description = "Un recuadro con borde y fondo donde escribir aparte del texto",
            )
            RibbonPill(
                "Nota al final",
                icon = AmarantoIcons.EndNote,
                onClick = { host.ui.dialog = EditorDialog.NOTE },
                enabled = host.state("references.endnote").enabled,
                description = "Poner un número en el texto y la nota numerada al final del documento",
            )
        }
    }
    RibbonSection("Páginas") {
        RibbonRow {
            val pageBreak = host.state("insert.pageBreak")
            RibbonPill(
                "Salto de página",
                onClick = { host.run("insert.pageBreak") },
                icon = AmarantoIcons.PageBreak,
                enabled = pageBreak.enabled,
            )
            val blank = host.state("insert.blankPage")
            RibbonPill(
                "Página en blanco",
                onClick = { host.run("insert.blankPage") },
                icon = AmarantoIcons.BlankPage,
                enabled = blank.enabled,
            )
            val section = host.state("layout.sectionBreak")
            RibbonPill(
                "Salto de sección",
                onClick = { host.run("layout.sectionBreak") },
                icon = AmarantoIcons.PageBreak,
                enabled = section.enabled,
                description = "Empieza una sección en página nueva, con su propia orientación y márgenes",
            )
            val remove = host.state("layout.removeSectionBreak")
            RibbonPill(
                "Quitar salto de sección",
                onClick = { host.run("layout.removeSectionBreak") },
                enabled = remove.enabled,
                icon = AmarantoIcons.SectionBreak,
            )
        }
    }
    RibbonSection("Encabezado y pie") {
        RibbonRow {
            RibbonPill(
                "Editar",
                onClick = { host.ui.dialog = EditorDialog.HEADER_FOOTER },
                icon = AmarantoIcons.Header,
                description = "Editar encabezado y pie de página",
            )
            RibbonPill(
                "Número de página",
                onClick = { host.run("layout.pageNumbers") },
                icon = AmarantoIcons.PageNumber,
                selected = host.state("layout.pageNumbers").toggle == ToggleState.ON,
            )
        }
    }
    RibbonSection("Texto") {
        RibbonRow {
            RibbonPill(
                "Símbolo",
                onClick = { host.ui.ribbon.show(RibbonPage.SYMBOLS) },
                icon = AmarantoIcons.Symbol,
            )
            RibbonPill(
                "Fecha y hora",
                onClick = { host.ui.ribbon.show(RibbonPage.DATE) },
                icon = AmarantoIcons.Calendar,
            )
        }
    }
}

@Composable
private fun TableSection(host: EditorHost) {
    val ribbon = host.ui.ribbon
    val state = host.state("insert.table")
    RibbonSection("Tabla · ${ribbon.tableColumns} × ${ribbon.tableRows}") {
        TableGrid(ribbon)
        // El botón va junto a la cuadrícula para que se vea sin desplazar el panel.
        RibbonRow {
            RibbonPill(
                "Insertar tabla",
                onClick = {
                    host.run("insert.table", CommandArgs.TableSize(ribbon.tableRows, ribbon.tableColumns))
                },
                icon = AmarantoIcons.Table,
                enabled = state.enabled,
            )
        }
        RibbonRow {
            Stepper(
                name = "filas",
                value = "${ribbon.tableRows} filas",
                onLess = { ribbon.tableRows = (ribbon.tableRows - 1).coerceIn(TableRows) },
                onMore = { ribbon.tableRows = (ribbon.tableRows + 1).coerceIn(TableRows) },
            )
            RibbonDivider()
            Stepper(
                name = "columnas",
                value = "${ribbon.tableColumns} col.",
                onLess = { ribbon.tableColumns = (ribbon.tableColumns - 1).coerceIn(TableColumns) },
                onMore = { ribbon.tableColumns = (ribbon.tableColumns + 1).coerceIn(TableColumns) },
            )
        }
    }
}

/**
 * Cuadrícula para elegir el tamaño: tocar una casilla marca desde la esquina hasta ella. Los
 * lectores de pantalla la pasan por alto y usan los botones de filas y columnas.
 */
@Composable
private fun TableGrid(ribbon: RibbonState) {
    val palette = LocalGlassPalette.current
    val shape = RoundedCornerShape(GlassTokens.Editor.TableCellCorner)
    Column(
        modifier = Modifier
            .padding(horizontal = GlassTokens.Space.S)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
    ) {
        repeat(GridRows) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                repeat(GridColumns) { column ->
                    val chosen = row < ribbon.tableRows && column < ribbon.tableColumns
                    Box(
                        Modifier
                            .pressClickable(
                                onClick = {
                                    ribbon.tableRows = row + 1
                                    ribbon.tableColumns = column + 1
                                },
                            )
                            .size(GlassTokens.Editor.TableCell)
                            .background(
                                if (chosen) {
                                    palette.accent
                                } else {
                                    GlassTokens.Colors.GlassWhite.copy(alpha = GlassTokens.Alpha.FaintChip)
                                },
                                shape,
                            )
                            .border(GlassTokens.Stroke.Hairline, palette.divider, shape),
                    )
                }
            }
        }
    }
}

/** Lo que se hace con la tabla donde está el cursor. */
@Composable
internal fun TableToolsSection(host: EditorHost) {
    RibbonSection("Filas y columnas") {
        RibbonRow {
            TableButton(host, "table.insertRowAbove", AmarantoIcons.TableRowAbove, "Insertar fila encima")
            TableButton(host, "table.insertRowBelow", AmarantoIcons.TableRowBelow, "Insertar fila debajo")
            TableButton(
                host,
                "table.insertColumnLeft",
                AmarantoIcons.TableColumnLeft,
                "Insertar columna a la izquierda",
            )
            TableButton(
                host,
                "table.insertColumnRight",
                AmarantoIcons.TableColumnRight,
                "Insertar columna a la derecha",
            )
        }
        RibbonRow {
            TableButton(host, "table.deleteRow", AmarantoIcons.TableDeleteRow, "Eliminar fila")
            TableButton(host, "table.deleteColumn", AmarantoIcons.TableDeleteColumn, "Eliminar columna")
            TableButton(host, "table.delete", AmarantoIcons.Trash, "Eliminar tabla")
            RibbonDivider()
            TableButton(host, "table.mergeCells", AmarantoIcons.MergeCells, "Combinar celdas")
            TableButton(host, "table.splitCell", AmarantoIcons.SplitCell, "Dividir celda")
        }
    }
    RibbonSection("Tamaño · arrastra los puntos de la tabla") {
        RibbonRow {
            RibbonPill(
                "Ajustar al contenido",
                onClick = {
                    val shape = host.context.autofitShape()
                    if (shape == null || !host.run("table.resize", shape)) {
                        host.ui.notify("La tabla ya está ajustada a su contenido")
                    }
                },
                icon = AmarantoIcons.FitContent,
            )
            ActionPill(host, "table.fitPage", "Ajustar a la página", AmarantoIcons.FitWidth)
        }
        RibbonRow {
            ActionPill(host, "table.distributeColumns", "Igualar columnas", AmarantoIcons.EqualRows)
            RibbonPill(
                "Igualar filas",
                onClick = {
                    val shape = host.context.evenRowsShape()
                    if (shape == null || !host.run("table.resize", shape)) {
                        host.ui.notify("Las filas ya miden lo mismo")
                    }
                },
                icon = AmarantoIcons.EqualRows,
            )
        }
    }
    RibbonSection("Seleccionar") {
        RibbonRow {
            SelectPill(host, "table.selectCell", "Celda", "Seleccionar celda")
            SelectPill(host, "table.selectRow", "Fila", "Seleccionar fila")
            SelectPill(host, "table.selectColumn", "Columna", "Seleccionar columna")
            SelectPill(host, "table.selectTable", "Tabla", "Seleccionar tabla")
        }
    }
    RibbonSection("Celdas") {
        RibbonRow {
            RibbonPill(
                "Fila de encabezado",
                onClick = { host.run("table.headerRow") },
                selected = host.state("table.headerRow").toggle == ToggleState.ON,
                enabled = host.state("table.headerRow").enabled,
                icon = AmarantoIcons.HeaderRow,
            )
            RibbonPill(
                "Color de celda",
                onClick = { host.ui.ribbon.show(RibbonPage.CELL_SHADING) },
                icon = AmarantoIcons.Palette,
                enabled = host.state("table.shading").enabled,
            )
        }
        RibbonRow {
            AlignPill(host, "Arriba", VerticalAlign.TOP)
            AlignPill(host, "Al centro", VerticalAlign.CENTER)
            AlignPill(host, "Abajo", VerticalAlign.BOTTOM)
        }
        RibbonRow {
            TextAlignPill(host, "Texto a la izquierda", Alignment.START, AmarantoIcons.AlignStart)
            TextAlignPill(host, "Texto centrado", Alignment.CENTER, AmarantoIcons.AlignCenter)
            TextAlignPill(host, "Texto a la derecha", Alignment.END, AmarantoIcons.AlignEnd)
        }
        RibbonRow {
            ActionPill(host, "table.clearCells", "Borrar contenido", AmarantoIcons.Trash)
        }
    }
    CellSizeSection(host)
    TableLookSection(host)
    TableBordersSection(host)
    RibbonSection("Posición y orden") {
        RibbonRow {
            TablePositionPill(host, "Izquierda", TableAlignment.START)
            TablePositionPill(host, "Centrada", TableAlignment.CENTER)
            TablePositionPill(host, "Derecha", TableAlignment.END)
        }
        RibbonRow {
            RibbonPill(
                "Texto alrededor",
                onClick = { host.run("table.wrapAround") },
                selected = host.wrapsAround(),
                enabled = host.state("table.wrapAround").enabled,
                description = "El texto rodea la tabla: ella a un lado y el texto a su lado",
            )
        }
        RibbonRow {
            SelectPill(host, "table.moveUp", "Subir", "Subir la tabla un bloque")
            SelectPill(host, "table.moveDown", "Bajar", "Bajar la tabla un bloque")
            SelectPill(host, "table.split", "Dividir tabla", "Dividir la tabla en la fila del cursor")
        }
        RibbonRow {
            SelectPill(host, "table.sortAscending", "Ordenar A-Z", "Ordenar por la columna del cursor")
            SelectPill(host, "table.sortDescending", "Ordenar Z-A", "Ordenar por la columna del cursor, al revés")
        }
    }
}

@Composable
internal fun ImageToolsSection(host: EditorHost) {
    RibbonSection("Posición y ajuste") {
        RibbonRow {
            for (percent in ImageScales) {
                RibbonPill(
                    "$percent %",
                    onClick = { host.run("image.scale", CommandArgs.Number(percent)) },
                    description = "Cambiar el tamaño al $percent % del actual",
                    icon = AmarantoIcons.Zoom,
                )
            }
            RibbonPill(
                "Ancho de la hoja",
                onClick = { host.run("image.fitWidth") },
                description = "Ajustar la imagen al ancho disponible",
                icon = AmarantoIcons.FitWidth,
            )
        }
        RibbonRow {
            wrapChoices.forEach { (wrap, label, icon, text) ->
                RibbonPill(
                    label,
                    onClick = { host.run("image.wrap", CommandArgs.Wrapping(wrap)) },
                    icon = icon,
                    description = text,
                )
            }
        }
        RibbonRow {
            RibbonPill(
                "Izquierda",
                onClick = { host.run("image.align", CommandArgs.ImageAlign(Alignment.START)) },
                icon = AmarantoIcons.AlignStart,
                description = "Alinear la imagen a la izquierda",
            )
            RibbonPill(
                "Al centro",
                onClick = { host.run("image.align", CommandArgs.ImageAlign(Alignment.CENTER)) },
                icon = AmarantoIcons.AlignCenter,
                description = "Centrar la imagen",
            )
            RibbonPill(
                "Derecha",
                onClick = { host.run("image.align", CommandArgs.ImageAlign(Alignment.END)) },
                icon = AmarantoIcons.AlignEnd,
                description = "Alinear la imagen a la derecha",
            )
        }
        RibbonRow {
            AdjustPill(host, "Más brillo", AmarantoIcons.BrightnessUp, 10, 0)
            AdjustPill(host, "Menos brillo", AmarantoIcons.BrightnessDown, -10, 0)
            AdjustPill(host, "Más contraste", AmarantoIcons.ContrastUp, 0, 10)
            AdjustPill(host, "Menos contraste", AmarantoIcons.ContrastDown, 0, -10)
        }
        RibbonRow {
            for ((tone, label, icon) in ToneChoices) {
                RibbonPill(
                    label,
                    onClick = { host.run("image.tone", CommandArgs.ImageToneChoice(tone)) },
                    icon = icon,
                    description = "Estilo de color de la imagen: $label",
                )
            }
        }
        if (host.state("image.move").enabled) {
            RibbonRow {
                MovePill(host, "Subir", AmarantoIcons.MoveUp, 0, -MoveStep)
                MovePill(host, "Bajar", AmarantoIcons.MoveDown, 0, MoveStep)
                MovePill(host, "A la izquierda", AmarantoIcons.MoveLeft, -MoveStep, 0)
                MovePill(host, "A la derecha", AmarantoIcons.MoveRight, MoveStep, 0)
            }
        }
        RibbonRow {
            RibbonPill(
                "Girar a la izquierda",
                onClick = { host.run("image.rotate", CommandArgs.Number(270)) },
                description = "Girar la imagen un cuarto de vuelta a la izquierda",
                icon = AmarantoIcons.RotateLeft,
            )
            RibbonPill(
                "Girar a la derecha",
                onClick = { host.run("image.rotate", CommandArgs.Number(90)) },
                description = "Girar la imagen un cuarto de vuelta a la derecha",
                icon = AmarantoIcons.RotateRight,
            )
            RibbonPill(
                "Eliminar",
                onClick = { host.run("edit.deleteBackward") },
                icon = AmarantoIcons.Trash,
                description = "Eliminar la imagen",
            )
        }
    }
}

/** Estilos de color de una imagen: valor, rótulo e icono. */
private val ToneChoices = listOf(
    Triple(ImageTone.NORMAL, "Original", AmarantoIcons.ToneNormal),
    Triple(ImageTone.GRAYSCALE, "Grises", AmarantoIcons.ToneGray),
    Triple(ImageTone.SEPIA, "Sepia", AmarantoIcons.ToneSepia),
    Triple(ImageTone.INVERT, "Invertir", AmarantoIcons.ToneInvert),
)

/** Cuánto se mueve una imagen suelta con cada toque: unos 0,5 cm. */
private const val MoveStep = 280

@Composable
private fun AdjustPill(host: EditorHost, label: String, icon: ImageVector, brightness: Int, contrast: Int) {
    RibbonPill(
        label,
        onClick = {
            val image = host.session.state.selectedPicture ?: return@RibbonPill
            host.run("image.adjust", CommandArgs.ImageAdjust(image.brightness + brightness, image.contrast + contrast))
        },
        icon = icon,
        description = "$label de la imagen (de 10 en 10, hasta 100)",
    )
}

@Composable
private fun MovePill(host: EditorHost, label: String, icon: ImageVector, dx: Int, dy: Int) {
    RibbonPill(
        label,
        onClick = { host.run("image.move", CommandArgs.Nudge(dx, dy)) },
        icon = icon,
        description = "Mover la imagen: $label",
    )
}

/** Porcentajes del tamaño actual que se ofrecen. */
private val ImageScales = listOf(25, 50, 75, 125)

/** Si la tabla donde está el cursor tiene el texto alrededor. */
@Composable
private fun EditorHost.wrapsAround(): Boolean = observe {
    val focus = state.selection.focus
    focus.cell != null && (state.document.block(focus.blockIndex) as? Table)?.wrapAround == true
}

@Composable
private fun TextAlignPill(host: EditorHost, label: String, alignment: Alignment, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    RibbonPill(
        label,
        onClick = { host.run("table.cellAlign", CommandArgs.CellTextAlign(alignment)) },
        enabled = host.state("table.cellAlign").enabled,
        description = "Alinear horizontalmente el texto de las celdas: $label",
        icon = icon,
    )
}

/** Alto de la fila y ancho de la columna del cursor, en twips; el alto es 0 cuando es automático. */
@Composable
private fun EditorHost.cellSize(): Pair<Int, Int>? = observe {
    val cell = state.selection.focus.cell ?: return@observe null
    val table = state.document.block(state.selection.focus.blockIndex) as? Table ?: return@observe null
    val row = table.rows.getOrNull(cell.row) ?: return@observe null
    row.minHeight to table.columnWidths[row.gridStart(cell.cell).coerceIn(0, table.columnCount - 1)]
}

/** Paso de los botones de tamaño: dos milímetros. */
private const val SizeStep = 113

private fun centimeters(twips: Int): String = "%.1f cm".format(java.util.Locale.ROOT, twips / 567f)

@Composable
private fun CellSizeSection(host: EditorHost) {
    val size = host.cellSize()
    RibbonSection("Tamaño de celda") {
        RibbonRow {
            Stepper(
                name = "alto de fila",
                value = if (size == null || size.first == 0) "Auto" else centimeters(size.first),
                onLess = { host.run("table.rowHeightBy", CommandArgs.Number(-SizeStep)) },
                onMore = { host.run("table.rowHeightBy", CommandArgs.Number(SizeStep)) },
                enabled = host.state("table.rowHeightBy").enabled,
            )
        }
        RibbonRow {
            Stepper(
                name = "ancho de columna",
                value = if (size == null) "-" else centimeters(size.second),
                onLess = { host.run("table.columnWidthBy", CommandArgs.Number(-SizeStep)) },
                onMore = { host.run("table.columnWidthBy", CommandArgs.Number(SizeStep)) },
                enabled = host.state("table.columnWidthBy").enabled,
            )
        }
    }
}

@Composable
private fun AlignPill(host: EditorHost, label: String, align: VerticalAlign) {
    RibbonPill(
        label,
        onClick = { host.run("table.verticalAlign", CommandArgs.CellAlign(align)) },
        enabled = host.state("table.verticalAlign").enabled,
        description = "Alinear el contenido de la celda: $label",
        icon = AmarantoIcons.VerticalAlign,
    )
}

@Composable
private fun TablePositionPill(host: EditorHost, label: String, alignment: TableAlignment) {
    RibbonPill(
        label,
        onClick = { host.run("table.alignment", CommandArgs.TableAlign(alignment)) },
        enabled = host.state("table.alignment").enabled,
        description = "Colocar la tabla: $label",
        icon = when (alignment) {
            TableAlignment.START -> AmarantoIcons.AlignStart
            TableAlignment.CENTER -> AmarantoIcons.AlignCenter
            TableAlignment.END -> AmarantoIcons.AlignEnd
        },
    )
}

@Composable
private fun TableLookSection(host: EditorHost) {
    RibbonSection("Estilos de tabla") {
        RibbonRow {
            StylePill(host, "Cuadrícula", TableStyle.GRID)
            StylePill(host, "Encabezado", TableStyle.HEADER_COLOR)
            StylePill(host, "Filas alternas", TableStyle.BANDED)
        }
        RibbonRow {
            StylePill(host, "Solo líneas", TableStyle.HORIZONTAL_LINES)
            StylePill(host, "Sin bordes", TableStyle.NO_BORDERS)
        }
    }
}

@Composable
private fun StylePill(host: EditorHost, label: String, style: TableStyle) {
    RibbonPill(
        label,
        onClick = { host.run("table.style", CommandArgs.StyleChoice(style)) },
        enabled = host.state("table.style").enabled,
        description = "Estilo de tabla: $label",
        icon = AmarantoIcons.TableLook,
    )
}

@Composable
private fun TableBordersSection(host: EditorHost) {
    val ribbon = host.ui.ribbon
    RibbonSection("Bordes de la selección") {
        RibbonRow {
            BorderPill(host, "Todos", BorderPreset.ALL)
            BorderPill(host, "Ninguno", BorderPreset.NONE)
            BorderPill(host, "Exteriores", BorderPreset.OUTER)
            BorderPill(host, "Interiores", BorderPreset.INNER)
        }
        RibbonRow {
            BorderPill(host, "Arriba", BorderPreset.TOP)
            BorderPill(host, "Abajo", BorderPreset.BOTTOM)
            BorderPill(host, "Izquierdo", BorderPreset.START)
            BorderPill(host, "Derecho", BorderPreset.END)
        }
        RibbonRow {
            RibbonPill("Simple", { ribbon.borderStyle = BorderStyle.SINGLE }, selected = ribbon.borderStyle == BorderStyle.SINGLE, icon = AmarantoIcons.LineSingle)
            RibbonPill("Doble", { ribbon.borderStyle = BorderStyle.DOUBLE }, selected = ribbon.borderStyle == BorderStyle.DOUBLE, icon = AmarantoIcons.LineDouble)
            RibbonPill("Guiones", { ribbon.borderStyle = BorderStyle.DASHED }, selected = ribbon.borderStyle == BorderStyle.DASHED, icon = AmarantoIcons.LineDashed)
        }
        RibbonRow {
            for ((label, eighths) in BorderWidths) {
                RibbonPill(label, { ribbon.borderEighths = eighths }, selected = ribbon.borderEighths == eighths)
            }
            RibbonPill(
                "Color",
                onClick = { ribbon.show(RibbonPage.BORDER_COLOR) },
                icon = AmarantoIcons.Palette,
            )
        }
    }
}

/** Grosores que se ofrecen, en octavos de punto: ½, 1, 2 y 3 pt. */
private val BorderWidths = listOf("½ pt" to 4, "1 pt" to 8, "2 pt" to 16, "3 pt" to 24)

@Composable
private fun BorderPill(host: EditorHost, label: String, preset: BorderPreset) {
    val ribbon = host.ui.ribbon
    RibbonPill(
        label,
        onClick = {
            val border = Border(ribbon.borderStyle, ribbon.borderEighths, ribbon.borderColor)
            host.run("table.borderPreset", CommandArgs.BorderChoice(preset, border))
        },
        enabled = host.state("table.borderPreset").enabled,
        description = "Bordes: $label",
        icon = AmarantoIcons.BorderPreset,
    )
}

@Composable
private fun TableButton(host: EditorHost, command: String, icon: ImageVector, description: String) {
    CommandButton(host.session, host.revision, command, icon, description, toggles = false)
}

@Composable
private fun SelectPill(host: EditorHost, command: String, label: String, description: String) {
    RibbonPill(
        label,
        onClick = { host.run(command) },
        enabled = host.state(command).enabled,
        description = description,
    )
}

@Composable
private fun LinkSection(host: EditorHost) {
    val context = LocalContext.current
    val destination = host.observe("enlace") { state.linkUnderCaret }
    val remove = host.state("insert.removeLink")
    RibbonSection("Enlace") {
        RibbonRow {
            RibbonPill(
                "Insertar enlace",
                onClick = { host.ui.dialog = EditorDialog.LINK },
                description = "Convierte el texto seleccionado en un enlace a una página web, correo o teléfono",
                icon = AmarantoIcons.Link,
            )
            RibbonPill(
                "Abrir enlace",
                onClick = {
                    destination?.let { url ->
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            // No hay ninguna app que abra esta dirección.
                        }
                    }
                },
                enabled = destination != null,
                description = destination ?: "Pon el cursor sobre un enlace",
                icon = AmarantoIcons.LinkOpen,
            )
            RibbonPill("Quitar enlace", onClick = { host.run("insert.removeLink") }, enabled = remove.enabled, icon = AmarantoIcons.LinkRemove)
        }
    }
}

/** Formato del cuadro de texto: solo aparece con el cursor dentro de uno. */
@Composable
private fun TextBoxFormatSection(host: EditorHost) {
    if (!host.state("box.preset").enabled) return
    val width = host.observe { state.pageSetup.contentWidth }
    val current = host.observe<Int?> {
        (state.document.block(state.selection.anchor.blockIndex) as? com.amaranto.core.model.block.Table)?.columnWidths?.firstOrNull()
    } ?: width
    RibbonSection("Formato del cuadro de texto") {
        RibbonRow {
            listOf(
                Triple("frame", "Marco", AmarantoIcons.BoxFrame),
                Triple("plain", "Sin borde", AmarantoIcons.BoxPlain),
                Triple("note", "Nota", AmarantoIcons.BoxNote),
                Triple("quote", "Cita", AmarantoIcons.BoxQuote),
                Triple("highlight", "Destacado", AmarantoIcons.BoxHighlight),
            ).forEach { (id, label, icon) ->
                RibbonPill(label, icon = icon, onClick = { host.run("box.preset", CommandArgs.Text(id)) }, description = "Estilo del cuadro: $label")
            }
        }
        RibbonRow {
            listOf(
                Triple("NONE", "Sin línea", AmarantoIcons.LineNone),
                Triple("SINGLE", "Línea simple", AmarantoIcons.LineSingle),
                Triple("DOUBLE", "Línea doble", AmarantoIcons.LineDouble),
                Triple("DASHED", "Línea discontinua", AmarantoIcons.LineDashed),
            ).forEach { (id, label, icon) ->
                RibbonPill(label, icon = icon, onClick = { host.run("box.borderStyle", CommandArgs.Text(id)) }, description = "Tipo de borde: $label")
            }
            RibbonPill(
                "Color de fondo",
                onClick = { host.ui.ribbon.show(RibbonPage.CELL_SHADING) },
                icon = AmarantoIcons.Palette,
            )
        }
        RibbonRow {
            val step = maxOf(360, width / 10)
            RibbonPill("Más ancho", icon = AmarantoIcons.WidthMore, onClick = { host.run("box.width", CommandArgs.Number(current + step)) })
            RibbonPill("Más estrecho", icon = AmarantoIcons.WidthLess, onClick = { host.run("box.width", CommandArgs.Number(current - step)) })
            listOf(
                Triple(com.amaranto.core.model.block.TableAlignment.START, "A la izquierda", AmarantoIcons.AlignStart),
                Triple(com.amaranto.core.model.block.TableAlignment.CENTER, "Centrado", AmarantoIcons.AlignCenter),
                Triple(com.amaranto.core.model.block.TableAlignment.END, "A la derecha", AmarantoIcons.AlignEnd),
            ).forEach { (value, label, icon) ->
                RibbonPill(label, icon = icon, onClick = { host.run("table.alignment", CommandArgs.TableAlign(value)) })
            }
        }
    }
}

/** Formas: se elige el estilo (contorno, relleno, grosor) y se toca la forma para ponerla en el cursor. */
@Composable
private fun ShapesSection(host: EditorHost) {
    val selected = host.observe<com.amaranto.core.model.block.ShapeSpec?> { state.selectedPicture?.shape }
    val spec = selected ?: host.ui.shapeDefaults
    val enabled = host.state("insert.image").enabled
    RibbonSection(if (selected != null) "Formato de la forma" else "Formas") {
        RibbonRow {
            com.amaranto.feature.editor.media.ShapeKind.entries.forEach { kind ->
                RibbonPill(
                    kind.label,
                    icon = when (kind) {
                        com.amaranto.feature.editor.media.ShapeKind.RECTANGLE -> AmarantoIcons.ShapeRectangle
                        com.amaranto.feature.editor.media.ShapeKind.ROUNDED -> AmarantoIcons.ShapeRounded
                        com.amaranto.feature.editor.media.ShapeKind.OVAL -> AmarantoIcons.ShapeOval
                        com.amaranto.feature.editor.media.ShapeKind.TRIANGLE -> AmarantoIcons.ShapeTriangle
                        com.amaranto.feature.editor.media.ShapeKind.LINE -> AmarantoIcons.ShapeLine
                        com.amaranto.feature.editor.media.ShapeKind.ARROW -> AmarantoIcons.ShapeArrow
                    },
                    onClick = { host.ui.insertShape(spec.copy(kind = kind.name)) },
                    enabled = enabled,
                    description = "Insertar ${kind.label.lowercase()} en el cursor",
                )
            }
        }
        RibbonRow {
            RibbonPill(
                "Contorno",
                icon = AmarantoIcons.Swatch,
                iconTint = if (spec.strokeWidth > 0) androidx.compose.ui.graphics.Color(spec.stroke) else null,
                onClick = { host.ui.ribbon.show(RibbonPage.SHAPE_STROKE) },
                description = "Color del contorno de la forma",
            )
            RibbonPill(
                "Relleno",
                icon = AmarantoIcons.Swatch,
                iconTint = spec.fill?.let { androidx.compose.ui.graphics.Color(it) },
                onClick = { host.ui.ribbon.show(RibbonPage.SHAPE_FILL) },
                description = "Color de relleno de la forma, o transparente",
            )
            RibbonPill(
                "Sin relleno",
                icon = AmarantoIcons.LineNone,
                onClick = { host.restyle(spec.copy(fill = null)) },
                selected = spec.fill == null,
                description = "Dejar la forma transparente por dentro",
            )
            RibbonPill(
                "Sin contorno",
                icon = AmarantoIcons.BoxPlain,
                onClick = { host.restyle(spec.copy(strokeWidth = 0)) },
                selected = spec.strokeWidth == 0,
                description = "Quitar la línea alrededor de la forma",
            )
        }
        RibbonRow {
            Stepper(
                name = "grosor del contorno",
                value = "${spec.strokeWidth / 2}",
                onLess = { host.restyle(spec.copy(strokeWidth = maxOf(0, spec.strokeWidth - 4))) },
                onMore = { host.restyle(spec.copy(strokeWidth = minOf(com.amaranto.core.model.block.ShapeSpec.MaxStroke, spec.strokeWidth + 4))) },
            )
        }
    }
}

/** Maneras de colocar una imagen respecto al texto: valor, rótulo, icono y explicación. */
private val wrapChoices = listOf(
    WrapChoice(TextWrap.INLINE, "En línea", AmarantoIcons.WrapInline, "La imagen va dentro de la línea, como una letra grande"),
    WrapChoice(TextWrap.SQUARE, "Alrededor", AmarantoIcons.WrapSquare, "El texto rodea la imagen (izquierda o derecha)"),
    WrapChoice(TextWrap.TOP_AND_BOTTOM, "Arriba y abajo", AmarantoIcons.WrapTopBottom, "El texto queda solo arriba y abajo de la imagen"),
    WrapChoice(TextWrap.BEHIND, "Detrás", AmarantoIcons.WrapBehind, "La imagen queda detrás del texto"),
    WrapChoice(TextWrap.IN_FRONT, "Delante", AmarantoIcons.WrapFront, "La imagen queda delante del texto"),
)

private data class WrapChoice(val wrap: TextWrap, val label: String, val icon: ImageVector, val text: String)
