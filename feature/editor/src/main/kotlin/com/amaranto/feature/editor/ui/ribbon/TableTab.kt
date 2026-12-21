package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Composable
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableLook
import com.amaranto.core.model.block.TablePattern
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost

/**
 * Pestaña «Tabla»: aparece sola con el cursor dentro de una tabla y reúne todo lo que se
 * puede cambiar de ella. Primero el color, que se elige por celda, fila, columna o toda la
 * tabla; después estilo, bordes, filas y columnas, tamaño, posición y orden.
 */
@Composable
internal fun TableTab(host: EditorHost) {
    ColorSection(host)
    TableToolsSection(host)
    FormulaSection(host)
    ConvertSection(host)
    StyleSection(host)
    InnerSection(host)
}

/** Radios con nombre de las esquinas de una tabla, en twips. */
private val CornerChoices = listOf("Rectas" to 0, "Suaves" to 108, "Medias" to 216, "Redondas" to 360, "Muy redondas" to Table.MaxCornerRadius)

/** Lo que cambian «Menos» y «Más» (unos 1,3 mm). */
private const val CornerStep = 72

/** Márgenes internos de las celdas y descripción de la tabla. */
@Composable
private fun InnerSection(host: EditorHost) {
    val current = host.observe {
        val focus = state.selection.focus
        if (focus.cell == null) null else (state.document.block(focus.blockIndex) as? Table)?.cellMargin
    }
    val corner = host.observe {
        val focus = state.selection.focus
        if (focus.cell == null) null else (state.document.block(focus.blockIndex) as? Table)?.cornerRadius
    }
    @Composable
    fun Margin(label: String, twips: Int) {
        RibbonPill(
            label,
            icon = when (twips) {
                0 -> AmarantoIcons.PadNone
                57 -> AmarantoIcons.PadNarrow
                216 -> AmarantoIcons.PadWide
                else -> AmarantoIcons.PadNormal
            },
            selected = current == twips,
            onClick = { if (current != twips) host.run("tabla.margenInterno", CommandArgs.Number(twips)) },
            description = "Espacio entre el texto y los lados de cada celda",
        )
    }
    RibbonSection("Márgenes internos") {
        RibbonList {
            Margin("Ninguno", 0)
            Margin("Estrechos", 57)
            Margin("Normales", Table.DefaultCellMargin)
            Margin("Amplios", 216)
        }
    }
    RibbonSection("Esquinas") {
        RibbonList {
            for ((label, twips) in CornerChoices) {
                RibbonPill(
                    label,
                    selected = corner == twips,
                    onClick = { if (corner != twips) host.run("tabla.esquinas", CommandArgs.Number(twips)) },
                    description = "Redondear las esquinas de fuera de la tabla",
                )
            }
            RibbonPill(
                "Menos",
                enabled = (corner ?: 0) > 0,
                onClick = { host.run("tabla.esquinas", CommandArgs.Number(((corner ?: 0) - CornerStep).coerceAtLeast(0))) },
                description = "Esquinas un poco más rectas",
            )
            RibbonPill(
                "Más",
                enabled = (corner ?: 0) < Table.MaxCornerRadius,
                onClick = { host.run("tabla.esquinas", CommandArgs.Number(((corner ?: 0) + CornerStep).coerceAtMost(Table.MaxCornerRadius))) },
                description = "Esquinas un poco más redondas",
            )
        }
    }
    RibbonSection("Accesibilidad") {
        RibbonList {
            RibbonPill(
                "Texto alternativo",
                onClick = { host.ui.dialog = EditorDialog.ALT_TEXT },
                description = "Describir la tabla para lectores de pantalla",
                icon = AmarantoIcons.AltText,
            )
        }
    }
}

/** Fórmulas rápidas: escriben el resultado en la celda del cursor (texto fijo, no se recalcula). */
@Composable
private fun FormulaSection(host: EditorHost) {
    val ui = host.ui
    @Composable
    fun Formula(label: String, formula: String, description: String) {
        RibbonPill(
            label,
            onClick = {
                if (!host.run("tabla.formula", CommandArgs.Text(formula))) {
                    ui.notify("No se pudo calcular: no hay números en esa dirección")
                }
            },
            description = description,
        )
    }
    RibbonSection("Fórmula · resultado en la celda") {
        RibbonList {
            Formula("Suma arriba", "=SUMA(ARRIBA)", "Sumar los números de las celdas de arriba")
            Formula("Suma izquierda", "=SUMA(IZQUIERDA)", "Sumar los números de las celdas de la izquierda")
        }
        RibbonList {
            Formula("Promedio arriba", "=PROMEDIO(ARRIBA)", "Promedio de las celdas de arriba")
            Formula("Promedio izquierda", "=PROMEDIO(IZQUIERDA)", "Promedio de las celdas de la izquierda")
        }
        RibbonList {
            Formula("Máximo arriba", "=MAX(ARRIBA)", "Valor más alto de las celdas de arriba")
            Formula("Mínimo arriba", "=MIN(ARRIBA)", "Valor más bajo de las celdas de arriba")
            Formula("Contar arriba", "=CONTAR(ARRIBA)", "Cuántas celdas con número hay arriba")
        }
    }
}

/** Convierte la tabla del cursor en texto separado por el carácter elegido. */
@Composable
private fun ConvertSection(host: EditorHost) {
    RibbonSection("Tabla a texto") {
        RibbonList {
            RibbonPill("Con tabulador", onClick = { host.run("tabla.tablaATexto", CommandArgs.Text("tabulador")) }, description = "Convertir la tabla en texto separado por tabuladores", icon = AmarantoIcons.TabInsert)
            RibbonPill("Con punto y coma", onClick = { host.run("tabla.tablaATexto", CommandArgs.Text("punto_y_coma")) }, description = "Convertir la tabla en texto separado por punto y coma", icon = AmarantoIcons.SepSemicolon)
            RibbonPill("Con coma", onClick = { host.run("tabla.tablaATexto", CommandArgs.Text("coma")) }, description = "Convertir la tabla en texto separado por comas", icon = AmarantoIcons.SepComma)
        }
    }
}

/** Cada botón selecciona lo que dice (celda, fila, columna o tabla) y abre la paleta de color. */
@Composable
private fun ColorSection(host: EditorHost) {
    RibbonSection("Color · elige qué pintar") {
        RibbonList {
            ShadePill(host, "Celda", "tabla.seleccionarCelda", "Pintar la celda del cursor")
            ShadePill(host, "Fila", "tabla.seleccionarFila", "Pintar toda la fila del cursor")
            ShadePill(host, "Columna", "tabla.seleccionarColumna", "Pintar toda la columna del cursor")
            ShadePill(host, "Tabla", "tabla.seleccionarTabla", "Pintar toda la tabla")
        }
    }
}

@Composable
private fun ShadePill(host: EditorHost, label: String, select: String, description: String) {
    RibbonPill(
        label,
        icon = AmarantoIcons.Palette,
        enabled = host.state(select).enabled,
        onClick = {
            host.run(select)
            host.ui.ribbon.show(RibbonPage.CELL_SHADING)
        },
        description = "$description; en la paleta puedes crear un color propio",
    )
}

/** El estilo por defecto de la galería cuando la tabla aún no tiene ninguno: cuadrícula gris. */
private val DefaultLook = TableLook(TablePattern.GRID, 0xFF595959.toInt())

/** El estilo de la tabla donde está el cursor, si lo tiene. */
@Composable
internal fun EditorHost.tableLook(): TableLook? = observe {
    val focus = state.selection.focus
    if (focus.cell == null) null else (state.document.block(focus.blockIndex) as? Table)?.look
}

/** Galería de estilos y las opciones que destacan filas y columnas. */
@Composable
private fun StyleSection(host: EditorHost) {
    val look = host.tableLook()
    val current = look ?: DefaultLook
    RibbonSection("Estilo de la tabla") {
        RibbonList {
            RibbonPill(
                "Estilos de tabla",
                icon = AmarantoIcons.TableLook,
                onClick = { host.ui.ribbon.show(RibbonPage.TABLE_STYLES) },
                description = "Elegir un estilo con colores para toda la tabla",
            )
        }
        RibbonList {
            OptionPill(host, "Encabezado", current.header, look != null, "Destacar la fila de encabezado") { it.copy(header = !it.header) }
            OptionPill(host, "Totales", current.total, look != null, "Destacar la última fila como fila de totales") { it.copy(total = !it.total) }
            OptionPill(host, "Primera columna", current.firstColumn, look != null, "Destacar la primera columna") { it.copy(firstColumn = !it.firstColumn) }
        }
        RibbonList {
            OptionPill(host, "Última columna", current.lastColumn, look != null, "Destacar la última columna") { it.copy(lastColumn = !it.lastColumn) }
            OptionPill(host, "Filas alternas", current.bandedRows, look != null, "Sombrear una de cada dos filas") { it.copy(bandedRows = !it.bandedRows) }
            OptionPill(host, "Columnas alternas", current.bandedColumns, look != null, "Sombrear una de cada dos columnas") { it.copy(bandedColumns = !it.bandedColumns) }
        }
    }
}

@Composable
private fun OptionPill(
    host: EditorHost,
    label: String,
    on: Boolean,
    hasLook: Boolean,
    description: String,
    change: (TableLook) -> TableLook,
) {
    val stored = host.tableLook()
    RibbonPill(
        label,
        icon = AmarantoIcons.TableLook,
        // Sin estilo elegido, la opción aparece apagada y, al tocarla, aplica el estilo por defecto con ella.
        selected = hasLook && on,
        onClick = {
            val base = stored ?: DefaultLook.copy(header = false, bandedRows = false)
            host.run("tabla.opcionesEstilo", CommandArgs.LookChoice(change(base)))
        },
        description = description,
    )
}
