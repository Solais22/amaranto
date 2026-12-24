package com.amaranto.feature.editor.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.amaranto.core.designsystem.components.SheetAction
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.layout.pageDecorations
import com.amaranto.core.model.block.Image
import com.amaranto.feature.editor.ui.ribbon.ColorGrid
import com.amaranto.feature.editor.ui.ribbon.Palettes

/** Cuánto se corre un adorno con cada toque: medio centímetro, en twips. */
private const val Step = 283

/** Lo que crece o se encoge un adorno con cada toque, en porcentaje del tamaño actual. */
private const val Grow = 110
private const val Shrink = 90

/** Los seis lugares de adornos y cómo se llaman en la lista. */
private val SlotNames = listOf(
    "encabezado", "pie", "encabezado de la primera página", "pie de la primera página",
    "encabezado de las pares", "pie de las pares",
)

/**
 * Los adornos de página (marcos, pestañas y bandas) del encabezado y pie donde está el cursor: se elige uno
 * de la lista y se mueve, cambia de tamaño o color, se duplica, se sube o baja de capa, o se quita.
 * Cada botón ejecuta un comando del motor; sin adornos, la sección no aparece.
 */
@Composable
internal fun PageDecorationsSection(host: EditorHost, withFirst: Boolean, withEven: Boolean) {
    val slots = buildList {
        add(0); add(1)
        if (withFirst) { add(2); add(3) }
        if (withEven) { add(4); add(5) }
    }
    val all = slots.associateWith { host.observe(it) { state.pageDecorations(it) } }
    // Cada adorno se identifica por el lugar y su número dentro de él.
    val entries = all.flatMap { (slot, shapes) -> shapes.indices.map { slot to it } }
    if (entries.isEmpty()) return
    var chosen by remember { mutableIntStateOf(0) }
    val current = chosen.coerceIn(0, entries.lastIndex)
    val (slot, index) = entries[current]
    val shape: Image = all.getValue(slot)[index]

    fun run(command: String, first: Int = 0, second: Int = 0) =
        host.run(command, CommandArgs.Decoration(slot, index, first, second))

    SheetNote("Adornos de página: marcos, pestañas y bandas detrás del texto")
    Column(Modifier.padding(top = GlassTokens.Space.Xs)) {
        entries.forEachIndexed { number, (entrySlot, entryIndex) ->
            SheetAction(
                AmarantoIcons.Document,
                "Adorno ${entryIndex + 1} del ${SlotNames[entrySlot]}",
                { chosen = number },
                selected = number == current,
            )
        }
    }
    SheetAction(AmarantoIcons.Back, "Mover a la izquierda", { run("pagina.adornoMover", -Step, 0) })
    SheetAction(AmarantoIcons.ChevronRight, "Mover a la derecha", { run("pagina.adornoMover", Step, 0) })
    SheetAction(AmarantoIcons.ChevronUp, "Mover hacia arriba", { run("pagina.adornoMover", 0, -Step) })
    SheetAction(AmarantoIcons.ChevronDown, "Mover hacia abajo", { run("pagina.adornoMover", 0, Step) })
    SheetAction(AmarantoIcons.Plus, "Hacerlo más grande", { run("pagina.adornoTamano", Grow) })
    SheetAction(AmarantoIcons.Minus, "Hacerlo más pequeño", { run("pagina.adornoTamano", Shrink) })
    SheetAction(AmarantoIcons.Copy, "Duplicar", { run("pagina.adornoDuplicar") })
    SheetAction(AmarantoIcons.ChevronUp, "Subir de capa", { run("pagina.adornoCapa", 1) })
    SheetAction(AmarantoIcons.ChevronDown, "Bajar de capa", { run("pagina.adornoCapa", -1) })
    if (shape.shape != null) {
        SheetNote("Color de relleno del adorno")
        ColorGrid(
            colors = Palettes.page,
            current = shape.shape?.fill?.toString(),
            noneValue = "none",
            automatic = "Sin relleno",
            custom = host.ui.customColors,
            customTitle = "Color del adorno",
            singleRow = true,
        ) { color -> if (color != null) run("pagina.adornoColor", color, 0) }
    }
    SheetAction(AmarantoIcons.Trash, "Quitar este adorno", { run("pagina.adornoQuitar") })
}
