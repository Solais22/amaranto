package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Composable
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableLook
import com.amaranto.core.model.block.TablePattern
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
    StyleSection(host)
}

/** Cada botón selecciona lo que dice (celda, fila, columna o tabla) y abre la paleta de color. */
@Composable
private fun ColorSection(host: EditorHost) {
    RibbonSection("Color · elige qué pintar") {
        RibbonRow {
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
        RibbonRow {
            RibbonPill(
                "Estilos de tabla",
                icon = AmarantoIcons.TableLook,
                onClick = { host.ui.ribbon.show(RibbonPage.TABLE_STYLES) },
                description = "Elegir un estilo con colores para toda la tabla",
            )
        }
        RibbonRow {
            OptionPill(host, "Encabezado", current.header, look != null, "Destacar la fila de encabezado") { it.copy(header = !it.header) }
            OptionPill(host, "Totales", current.total, look != null, "Destacar la última fila como fila de totales") { it.copy(total = !it.total) }
            OptionPill(host, "Primera columna", current.firstColumn, look != null, "Destacar la primera columna") { it.copy(firstColumn = !it.firstColumn) }
        }
        RibbonRow {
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
