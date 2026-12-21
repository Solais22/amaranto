package com.amaranto.feature.editor.ui.ribbon

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.amaranto.core.model.block.BorderStyle

/** Pestañas de la cinta. Las que aún no tienen ninguna función no se muestran. */
enum class RibbonTab(val label: String) {
    HOME("Inicio"),
    INSERT("Insertar"),
    DESIGN("Diseño"),
    LAYOUT("Disposición"),
    REVIEW("Revisar"),
    VIEW("Vista"),

    /** Solo se ofrece con una figura o imagen seleccionada. */
    FIGURE("Figura"),

    /** Solo se ofrece con el cursor dentro de una tabla. */
    TABLE("Tabla"),
}

/** Elecciones que necesitan todo el panel; se vuelve de ellas a la pestaña. */
enum class RibbonPage(val title: String) {
    FONT("Fuente"),
    TEXT_COLOR("Color de letra"),
    HIGHLIGHT("Resaltado"),
    CELL_SHADING("Color de relleno"),
    PARAGRAPH_SHADING("Sombreado del párrafo"),
    BORDER_COLOR("Color de borde"),
    SHAPE_STROKE("Contorno de la forma"),
    SHAPE_FILL("Relleno de la forma"),
    SHAPE_FILL_END("Segundo color del degradado"),
    SHAPE_FILL_MID("Color intermedio del degradado"),
    TABLE_STYLES("Estilos de tabla"),
    SYMBOLS("Símbolo"),
    DATE("Fecha y hora"),
}

/** Lo que se despliega sobre la píldora del teclado. */
enum class PillTray { TEXT_COLOR, HIGHLIGHT, STYLES, ALIGNMENT, SYMBOLS }

private const val DefaultTableSide = 3

/** Qué pestaña está abierta y con qué valores a medio elegir. */
@Stable
class RibbonState {
    var tab by mutableStateOf(RibbonTab.HOME)
        private set

    /** El panel está desplegado; recogido solo se ven las pestañas. */
    var expanded by mutableStateOf(false)
        private set

    var page by mutableStateOf<RibbonPage?>(null)
        private set

    var tray by mutableStateOf<PillTray?>(null)

    var tableRows by mutableIntStateOf(DefaultTableSide)

    var tableColumns by mutableIntStateOf(DefaultTableSide)

    /** Borde que se aplica con los botones de bordes de tabla. */
    var borderStyle by mutableStateOf(BorderStyle.SINGLE)

    var borderEighths by mutableIntStateOf(4)

    var borderColor by mutableStateOf<Int?>(null)

    /** Tocar una pestaña la abre; tocar la que está abierta recoge el panel. */
    fun select(next: RibbonTab) {
        if (next == tab && expanded) {
            collapse()
        } else {
            tab = next
            page = null
            expanded = true
        }
    }

    /** Se acabó el contexto de [contextual] (figura o tabla): si su pestaña estaba abierta, se vuelve a Insertar. */
    fun leave(contextual: RibbonTab) {
        if (tab == contextual) {
            tab = RibbonTab.INSERT
            page = null
        }
    }

    fun open(next: RibbonTab, onPage: RibbonPage? = null) {
        tab = next
        page = onPage
        expanded = true
        tray = null
    }

    fun show(next: RibbonPage) {
        page = next
    }

    fun closePage() {
        page = null
    }

    fun collapse() {
        expanded = false
        page = null
    }

    fun toggleTray(next: PillTray) {
        tray = if (tray == next) null else next
    }

    /** Atrás: primero sale de la subpágina y luego recoge el panel. */
    fun back() {
        if (page != null) closePage() else collapse()
    }
}


/**
 * Menú desplegable de una pestaña: en el primer nivel cada sección es una fila con flecha y,
 * al tocarla, el panel muestra solo esa sección con una flecha para volver.
 * [active] es falso donde la pestaña se ve completa (Revisar, Vista, Figura, Tabla).
 */
@Stable
class RibbonMenu(val active: Boolean) {
    var openId by mutableStateOf<String?>(null)
        private set
    var openTitle by mutableStateOf("")
        private set

    fun open(id: String, title: String) {
        openId = id
        openTitle = title
    }

    fun close() {
        openId = null
    }
}

/** Menú de la pestaña abierta; null fuera de la cinta. */
val LocalRibbonMenu = staticCompositionLocalOf<RibbonMenu?> { null }

/** Pestañas que se muestran como menú con submenús. */
fun RibbonTab.hasMenu(): Boolean = this == RibbonTab.HOME || this == RibbonTab.INSERT ||
    this == RibbonTab.DESIGN || this == RibbonTab.LAYOUT
