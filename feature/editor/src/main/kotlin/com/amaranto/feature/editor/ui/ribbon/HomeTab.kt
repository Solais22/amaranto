package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.paragraph.SpecialIndent
import com.amaranto.core.engine.paragraph.tabStops
import com.amaranto.core.model.style.FontSizes
import com.amaranto.core.model.style.StyleType
import com.amaranto.feature.editor.ui.BarButton
import com.amaranto.feature.editor.ui.CommandButton
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost
import kotlin.math.roundToInt

/** Interlineados que se ofrecen, con 240 como sencillo. */
private val LineSpacings = listOf(
    240 to "1,0",
    259 to "1,08",
    276 to "1,15",
    360 to "1,5",
    480 to "2,0",
    600 to "2,5",
    720 to "3,0",
)

/** Seis puntos, en twips: el paso del espacio antes y después de un párrafo. */
private const val SpaceStep = 120
private const val MaxSpace = 31680
private const val TwipsPerPoint = 20f

/** El menor tamaño de letra de la selección, en medios puntos. */
private fun EditorSession.fontSize(): Int? = editor.registry.require("formato.tamanoLetra")
    .values(state)
    .mapNotNull { it.toIntOrNull() }
    .minOrNull()

/** Puntos de una medida en twips: "6 pt"; "–" si la selección mezcla varias. */
internal fun pointsText(twips: String?): String {
    val value = twips?.toIntOrNull() ?: return "–"
    val points = value / TwipsPerPoint
    val text = if (points == points.roundToInt().toFloat()) {
        "${points.roundToInt()}"
    } else {
        points.toString().replace('.', ',')
    }
    return "$text pt"
}

/** Lo que más se usa de Inicio, siempre a la vista: la letra y su formato. */
@Composable
internal fun HomePinned(host: EditorHost) {
    Column(Modifier.fillMaxWidth()) {
        FontRow(host)
        CharacterRow(host)
    }
}

/** El resto de Inicio, que se desplaza. */
@Composable
internal fun HomeTab(host: EditorHost) {
    // La fila de alineación y listas queda a mano en el primer nivel del menú.
    if (LocalRibbonMenu.current?.openId == null) ParagraphRow(host)
    StyleGallery(host)
    LetterCaseSection(host)
    LetterSpacingSection(host)
    ParagraphFrameSection(host)
    DropCapSection(host)
    PaginationSection(host)
    LineSpacingSection(host)
    SpacingSection(host)
    SpecialIndentSection(host)
    TabsSection(host)
    ArrangeSection(host)
    CleanupSection(host)
    SelectTextSection(host)
    RibbonSection("Copiar y pegar formato") {
        RibbonList {
            ActionPill(host, "formato.copiarFormato", "Copiar formato", AmarantoIcons.FormatCopy)
            ActionPill(host, "formato.pegarFormato", "Pegar formato", AmarantoIcons.FormatPaste)
        }
    }
    RibbonSection("Subrayado doble y orden") {
        RibbonList {
            ActionPill(host, "formato.subrayadoDoble", "Subrayado doble", AmarantoIcons.Underline)
            ActionPill(host, "parrafo.ordenar", "Ordenar párrafos (A-Z / Z-A)", AmarantoIcons.NumberedList)
        }
    }
    RibbonSection("Buscar y reemplazar") {
        RibbonList {
            RibbonPill(
                "Buscar y reemplazar",
                onClick = { host.ui.openFind(replace = true) },
                icon = AmarantoIcons.Search,
            )
        }
    }
}

/** Control de saltos de página del párrafo donde está el cursor. */
@Composable
private fun PaginationSection(host: EditorHost) {
    RibbonSection("Saltos de página") {
        RibbonList {
            PaginationPill(host, "parrafo.conSiguiente", "Con el siguiente", "Mantener el párrafo en la misma página que el siguiente")
            PaginationPill(host, "parrafo.derechaAIzquierda", "De derecha a izquierda", "Escribir el párrafo de derecha a izquierda, para árabe o hebreo")
            PaginationPill(host, "parrafo.lineasJuntas", "Líneas juntas", "No partir el párrafo entre dos páginas")
        }
        RibbonList {
            PaginationPill(host, "parrafo.saltoAntes", "Salto antes", "Empezar el párrafo siempre en una página nueva")
            PaginationPill(host, "parrafo.controlViudas", "Viudas y huérfanas", "Evitar una sola línea suelta al principio o al final de una página")
        }
    }
}

@Composable
private fun PaginationPill(host: EditorHost, command: String, label: String, description: String) {
    val state = host.state(command)
    RibbonPill(
        label,
        onClick = { host.run(command) },
        enabled = state.enabled,
        selected = state.toggle == ToggleState.ON,
        description = description,
    )
}

/** Letra capital del párrafo donde está el cursor. */
@Composable
private fun DropCapSection(host: EditorHost) {
    val current = host.state("parrafo.letraCapital").value?.toIntOrNull() ?: 0
    RibbonSection("Letra capital") {
        RibbonList {
            listOf(0 to "Ninguna", 2 to "2 líneas", 3 to "3 líneas", 4 to "4 líneas").forEach { (lines, name) ->
                RibbonPill(
                    name,
                    icon = when (lines) {
                        0 -> AmarantoIcons.Close
                        2 -> AmarantoIcons.Lines2
                        3 -> AmarantoIcons.Lines3
                        else -> AmarantoIcons.Lines4
                    },
                    onClick = { host.run("parrafo.letraCapital", CommandArgs.Number(lines)) },
                    selected = current == lines,
                    description = if (lines == 0) "Quitar la letra capital" else "La primera letra del párrafo ocupa $lines líneas",
                )
            }
        }
    }
}

/** Sombreado y marco del párrafo donde está el cursor. */
@Composable
private fun ParagraphFrameSection(host: EditorHost) {
    RibbonSection("Marco y fondo del párrafo") {
        RibbonList {
            RibbonPill(
                "Sombreado",
                icon = AmarantoIcons.Palette,
                onClick = { host.ui.ribbon.show(RibbonPage.PARAGRAPH_SHADING) },
                description = "Color de fondo del párrafo; puedes crear un color propio",
            )
        }
        RibbonList {
            FrameChoice(host, "Sin marco", null)
            FrameChoice(host, "Marco fino", Border(BorderStyle.SINGLE, 4, null))
            FrameChoice(host, "Marco grueso", Border(BorderStyle.SINGLE, 12, null))
        }
        RibbonList {
            FrameChoice(host, "Marco doble", Border(BorderStyle.DOUBLE, 6, null))
            FrameChoice(host, "Marco de rayas", Border(BorderStyle.DASHED, 4, null))
        }
    }
}

@Composable
private fun FrameChoice(host: EditorHost, label: String, border: Border?) {
    RibbonPill(
        label,
        icon = when {
            border == null -> AmarantoIcons.BorderNone
            border.style == BorderStyle.DOUBLE -> AmarantoIcons.BorderMedium
            border.style == BorderStyle.DASHED -> AmarantoIcons.LineDashed
            border.widthEighthPoints >= 6 -> AmarantoIcons.BorderThick
            else -> AmarantoIcons.BorderThin
        },
        onClick = { host.run("parrafo.borde", CommandArgs.ParagraphBorder(border)) },
        description = "Marco alrededor del párrafo: ${label.lowercase()}",
    )
}

/** Mayúsculas, minúsculas o inicial de cada palabra; se activan al seleccionar texto. */
@Composable
private fun LetterCaseSection(host: EditorHost) {
    val session = host.session
    val revision = host.revision
    RibbonSection("Cambiar mayúsculas") {
        RibbonRow {
            CommandButton(session, revision, "formato.todoMayusculas", AmarantoIcons.AllCaps, "Todo en mayúsculas sin cambiar las letras escritas")
            CommandButton(
                session, revision, "formato.mayusculas", AmarantoIcons.Uppercase, "Cambiar a mayúsculas",
                toggles = false,
            )
            CommandButton(
                session, revision, "formato.minusculas", AmarantoIcons.Lowercase, "Cambiar a minúsculas",
                toggles = false,
            )
            CommandButton(
                session, revision, "formato.capitalizar", AmarantoIcons.Capitalize, "Mayúscula en cada palabra",
                toggles = false,
            )
        }
    }
}

/** Versalitas y espacio entre letras del texto seleccionado (o de lo que se escriba a partir del cursor). */
@Composable
private fun LetterSpacingSection(host: EditorHost) {
    val session = host.session
    val revision = host.revision
    val current = host.state("formato.espaciadoCaracteres").value?.toIntOrNull() ?: 0
    RibbonSection("Versalitas y espaciado") {
        RibbonRow {
            CommandButton(
                session, revision, "formato.versalitas", AmarantoIcons.SmallCaps,
                "Versalitas: las minúsculas se ven como mayúsculas pequeñas",
            )
        }
        RibbonList {
            LetterSpacings.forEach { (label, value) ->
                RibbonPill(
                    label = label,
                    icon = when {
                        value < 0 -> AmarantoIcons.LetterTight
                        value == 0 -> AmarantoIcons.LetterNormal
                        value <= 20 -> AmarantoIcons.LetterWide
                        else -> AmarantoIcons.LetterWider
                    },
                    selected = current == value,
                    onClick = { host.run("formato.espaciadoCaracteres", CommandArgs.Number(value)) },
                    description = "Espacio entre letras: ${label.lowercase()}",
                )
            }
        }
    }
}

/** Opciones de espaciado entre letras, en veinteavos de punto: de unir a separar mucho. */
private val LetterSpacings = listOf(
    "Junto" to -20,
    "Normal" to 0,
    "Separado" to 20,
    "Muy separado" to 60,
)

/** Una píldora que ejecuta un comando sin argumentos. */
@Composable
internal fun ActionPill(host: EditorHost, command: String, label: String, icon: ImageVector? = null) {
    val state = host.state(command)
    RibbonPill(label, onClick = { host.run(command) }, enabled = state.enabled, icon = icon)
}

@Composable
private fun FontRow(host: EditorHost) {
    val session = host.session
    val family = host.state("formato.tipoLetra").value
    val size = host.state("formato.tamanoLetra").value?.toIntOrNull()
    val color = host.state("formato.colorLetra").value?.toIntOrNull()
    val highlight = host.state("formato.resaltado").value?.toIntOrNull()
    fun step(direction: Int) {
        val current = session.fontSize() ?: return
        host.run("formato.tamanoLetra", CommandArgs.Number(FontSizes.step(current, direction)))
    }
    // Sin desplazamiento: el nombre de la fuente se queda con el sitio que sobre.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            RibbonPill(
                label = family ?: "Varias",
                onClick = { host.ui.ribbon.show(RibbonPage.FONT) },
                trailing = AmarantoIcons.ChevronDown,
                description = "Fuente: ${family ?: "varias"}",
                shrinks = true,
            )
        }
        Stepper(
            name = "tamaño de letra",
            value = size?.let(FontSizes::text) ?: "–",
            onLess = { step(-1) },
            onMore = { step(1) },
        )
        ColorButton(
            AmarantoIcons.TextColor,
            "Color de letra",
            current = color,
            onClick = { host.ui.ribbon.show(RibbonPage.TEXT_COLOR) },
        )
        ColorButton(
            AmarantoIcons.Highlighter,
            "Resaltado",
            current = highlight,
            onClick = { host.ui.ribbon.show(RibbonPage.HIGHLIGHT) },
        )
    }
}

@Composable
private fun CharacterRow(host: EditorHost) {
    val session = host.session
    val revision = host.revision
    // Los ocho botones se reparten el ancho para que se vean todos a la vez.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val share = Modifier.weight(1f)
        CommandButton(session, revision, "formato.negrita", AmarantoIcons.Bold, "Negrita", share)
        CommandButton(session, revision, "formato.cursiva", AmarantoIcons.Italic, "Cursiva", share)
        CommandButton(session, revision, "formato.subrayado", AmarantoIcons.Underline, "Subrayado", share)
        CommandButton(session, revision, "formato.tachado", AmarantoIcons.Strikethrough, "Tachado", share)
        CommandButton(session, revision, "formato.superindice", AmarantoIcons.Superscript, "Superíndice", share)
        CommandButton(session, revision, "formato.subindice", AmarantoIcons.Subscript, "Subíndice", share)
        CommandButton(
            session, revision, "formato.borrarFormato", AmarantoIcons.FormatClear, "Borrar formato", share,
            toggles = false,
        )
        CommandButton(session, revision, "edicion.rehacer", AmarantoIcons.Redo, "Rehacer", share, toggles = false)
    }
}

/** Alineación, listas y sangría; pasan a otra línea en vez de esconderse a un lado. */
@Composable
private fun ParagraphRow(host: EditorHost) {
    val session = host.session
    val revision = host.revision
    // Seis por fila: arriba alineación y sangría, abajo las listas.
    FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = 6) {
        CommandButton(session, revision, "parrafo.alinearIzquierda", AmarantoIcons.AlignStart, "Alinear a la izquierda")
        CommandButton(session, revision, "parrafo.centrar", AmarantoIcons.AlignCenter, "Centrar")
        CommandButton(session, revision, "parrafo.alinearDerecha", AmarantoIcons.AlignEnd, "Alinear a la derecha")
        CommandButton(session, revision, "parrafo.justificar", AmarantoIcons.Justify, "Justificar")
        CommandButton(
            session, revision, "parrafo.reducirSangria", AmarantoIcons.IndentDecrease, "Disminuir sangría",
            toggles = false,
        )
        CommandButton(
            session, revision, "parrafo.aumentarSangria", AmarantoIcons.IndentIncrease, "Aumentar sangría",
            toggles = false,
        )
        CommandButton(session, revision, "parrafo.vinetas", AmarantoIcons.BulletList, "Viñetas")
        CommandButton(session, revision, "parrafo.numeracion", AmarantoIcons.NumberedList, "Numeración")
        CommandButton(session, revision, "parrafo.letras", AmarantoIcons.LetterList, "Lista con letras")
        CommandButton(session, revision, "parrafo.listaMultinivel", AmarantoIcons.Multilevel, "Lista de esquema (1., 1.1., 1.1.1.)")
        BarButton(
            icon = AmarantoIcons.ListFormat,
            description = "Formato de la lista",
            onClick = { host.ui.dialog = EditorDialog.LIST_FORMAT },
            enabled = host.state("parrafo.formatoLista").enabled,
        )
        BarButton(
            icon = AmarantoIcons.Restart,
            description = "Empezar la numeración en…",
            onClick = { host.ui.dialog = EditorDialog.LIST_START },
            enabled = host.state("parrafo.reiniciarNumeracion").enabled,
        )
    }
}

@Composable
private fun LineSpacingSection(host: EditorHost) {
    val current = host.state("parrafo.interlineado").value?.toIntOrNull()
    RibbonSection("Interlineado") {
        RibbonList {
            LineSpacings.forEach { (value, label) ->
                RibbonPill(
                    label = label,
                    onClick = { host.run("parrafo.interlineado", CommandArgs.Number(value)) },
                    selected = value == current,
                    description = "Interlineado $label",
                    icon = AmarantoIcons.LineSpacing,
                )
            }
        }
    }
}

/** Espacio antes y después del párrafo, de seis en seis puntos. */
@Composable
internal fun SpacingSection(host: EditorHost) {
    val before = host.state("parrafo.espacioAntes").value
    val after = host.state("parrafo.espacioDespues").value
    fun change(command: String, current: String?, direction: Int) {
        val next = ((current?.toIntOrNull() ?: 0) + direction * SpaceStep).coerceIn(0, MaxSpace)
        host.run(command, CommandArgs.Number(next))
    }
    RibbonSection("Espacio antes y después del párrafo") {
        RibbonRow {
            Stepper(
                name = "espacio antes",
                value = pointsText(before),
                onLess = { change("parrafo.espacioAntes", before, -1) },
                onMore = { change("parrafo.espacioAntes", before, 1) },
            )
            RibbonDivider()
            Stepper(
                name = "espacio después",
                value = pointsText(after),
                onLess = { change("parrafo.espacioDespues", after, -1) },
                onMore = { change("parrafo.espacioDespues", after, 1) },
            )
        }
    }
}

@Composable
private fun SpecialIndentSection(host: EditorHost) {
    val state = host.state("parrafo.sangriaEspecial")
    RibbonSection("Sangría especial") {
        RibbonList {
            listOf(
                SpecialIndent.NONE to "Ninguna",
                SpecialIndent.FIRST_LINE to "Primera línea",
                SpecialIndent.HANGING to "Francesa",
            ).forEach { (kind, label) ->
                RibbonPill(
                    label = label,
                    onClick = { host.run("parrafo.sangriaEspecial", CommandArgs.Text(kind.name)) },
                    selected = state.value == kind.name,
                    enabled = state.enabled,
                    icon = AmarantoIcons.IndentSpecial,
                )
            }
        }
    }
}

@Composable
private fun TabsSection(host: EditorHost) {
    val count = host.observe { state.tabStops.size }
    RibbonSection("Tabuladores") {
        RibbonList {
            RibbonPill(
                "Insertar tabulador",
                onClick = { host.run("edicion.escribirTexto", CommandArgs.Text("\t")) },
                description = "Escribe un tabulador en el cursor",
                icon = AmarantoIcons.TabInsert,
            )
            RibbonPill(
                if (count == 0) "Tabuladores…" else "Tabuladores ($count)…",
                onClick = { host.ui.dialog = EditorDialog.TABS },
                description = "Elige dónde se detienen los tabuladores del párrafo",
                icon = AmarantoIcons.TabStops,
            )
        }
    }
}

@Composable
private fun ArrangeSection(host: EditorHost) {
    RibbonSection("Mover y niveles") {
        RibbonList {
            RibbonPill("Subir párrafo", onClick = { host.run("parrafo.subir") }, icon = AmarantoIcons.MoveUp, enabled = host.state("parrafo.subir").enabled)
            RibbonPill("Bajar párrafo", onClick = { host.run("parrafo.bajar") }, icon = AmarantoIcons.MoveDown, enabled = host.state("parrafo.bajar").enabled)
            RibbonPill("Duplicar párrafo", onClick = { host.run("parrafo.duplicar") }, icon = AmarantoIcons.Copy, enabled = host.state("parrafo.duplicar").enabled)
            RibbonPill("Subir nivel de título", onClick = { host.run("parrafo.promover") }, icon = AmarantoIcons.MoveUp, enabled = host.state("parrafo.promover").enabled)
            RibbonPill("Bajar nivel de título", onClick = { host.run("parrafo.degradar") }, icon = AmarantoIcons.MoveDown, enabled = host.state("parrafo.degradar").enabled)
        }
    }
}

@Composable
private fun CleanupSection(host: EditorHost) {
    RibbonSection("Limpiar texto") {
        RibbonList {
            RibbonPill("Quitar espacios dobles", onClick = { host.run("edicion.quitarEspaciosDobles") }, icon = AmarantoIcons.Eraser, enabled = host.state("edicion.quitarEspaciosDobles").enabled)
            RibbonPill("Quitar líneas en blanco", onClick = { host.run("parrafo.quitarVacios") }, icon = AmarantoIcons.Trash, enabled = host.state("parrafo.quitarVacios").enabled)
            RibbonPill("Restablecer párrafo", onClick = { host.run("parrafo.restablecer") }, icon = AmarantoIcons.Reopen, enabled = host.state("parrafo.restablecer").enabled)
        }
    }
}

@Composable
private fun SelectTextSection(host: EditorHost) {
    RibbonSection("Seleccionar texto") {
        RibbonList {
            RibbonPill("Oración", onClick = { host.run("seleccion.frase") }, icon = AmarantoIcons.TextBox, enabled = host.state("seleccion.frase").enabled)
            RibbonPill("Párrafo", onClick = { host.run("seleccion.parrafo") }, icon = AmarantoIcons.Document, enabled = host.state("seleccion.parrafo").enabled)
        }
    }
}
