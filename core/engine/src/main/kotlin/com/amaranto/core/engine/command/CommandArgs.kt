package com.amaranto.core.engine.command

import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.edit.BorderPreset
import com.amaranto.core.model.edit.TableStyle
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.search.SearchOptions
import com.amaranto.core.model.style.Style
import com.amaranto.core.model.style.TabStop

/** Argumentos de un comando. Son datos puros para poder grabarlos como macros. */
sealed interface CommandArgs {
    data object None : CommandArgs
    data class Text(val value: String) : CommandArgs
    data class Number(val value: Int) : CommandArgs

    /** Una hoja nueva: dónde va respecto a la hoja del cursor, su orientación y su papel. */
    data class NewSheet(val place: SheetPlace, val orientation: Orientation, val size: PageSize) : CommandArgs

    /** Lo que se cambia a la hoja del cursor, o a todas si [allSheets]. */
    data class SheetSettings(
        val margins: Margins,
        val orientation: Orientation,
        val size: PageSize,
        val allSheets: Boolean,
    ) : CommandArgs

    /** Devuelve papel, orientación y márgenes a los de siempre en la hoja del cursor, o en todas. */
    data class SheetReset(val allSheets: Boolean) : CommandArgs

    /** Un número de página por cada título del índice, en orden. Los calcula quien pagina. */
    data class PageList(val pages: List<Int>) : CommandArgs
    /** Etiqueta de las leyendas de un índice de figuras y el número de página de cada una. */
    data class Figures(val label: String, val pages: List<Int>?) : CommandArgs
    data class Color(val argb: Int?) : CommandArgs

    /**
     * Un adorno de página de un encabezado o pie: [slot] dice cuál (0 encabezado, 1 pie, 2 encabezado de
     * la primera página, 3 pie de la primera, 4 encabezado de las pares, 5 pie de las pares), [index] cuál
     * de sus adornos, y [first] y [second] son los datos del cambio (cada comando dice qué significan).
     */
    data class Decoration(val slot: Int, val index: Int, val first: Int = 0, val second: Int = 0) : CommandArgs
    data class Select(val selection: Selection) : CommandArgs
    data class Replace(val range: DocRange, val text: String) : CommandArgs
    data class Fragment(val blocks: List<Block>) : CommandArgs

    /** El documento con el que se compara el abierto. */
    data class Compare(val other: com.amaranto.core.model.Document) : CommandArgs
    data class Find(
        val query: String,
        val replacement: String = "",
        val options: SearchOptions = SearchOptions(),
    ) : CommandArgs
    data class TableSize(val rows: Int, val columns: Int) : CommandArgs
    /** Medidas nuevas de una tabla, en twips. Las filas que no están en [rowHeights] no cambian. */
    data class TableShape(val columnWidths: List<Int>, val rowHeights: Map<Int, Int> = emptyMap()) : CommandArgs
    data class Picture(val image: Image) : CommandArgs

    /** Dibujos hechos a mano: cada imagen va justo después del bloque indicado (-1 es al principio). */
    data class Drawings(val items: List<Pair<Int, Image>>) : CommandArgs
    data class Size(val width: Int, val height: Int) : CommandArgs
    data class Cropping(val crop: Crop) : CommandArgs

    /** Tamaño y recorte de una imagen a la vez, para que un arrastre sea un solo paso del historial. */
    data class ImageShape(val width: Int, val height: Int, val crop: Crop) : CommandArgs
    data class Wrapping(val wrap: TextWrap) : CommandArgs

    /** Brillo y contraste de una imagen, de -100 a 100. */
    data class ImageAdjust(val brightness: Int, val contrast: Int) : CommandArgs
    data class ImageToneChoice(val tone: com.amaranto.core.model.block.ImageTone) : CommandArgs

    /** Cuánto mover una imagen suelta, en twips. */
    data class Nudge(val dx: Int, val dy: Int) : CommandArgs

    /**
     * Vuelve a anclar la imagen con texto alrededor: pasa al lugar [dest] del documento (su índice
     * final entre los bloques) y se coloca a la izquierda, a la derecha o al centro según [align].
     */
    data class Reanchor(val dest: Int, val align: Alignment) : CommandArgs

    /** Una forma ya redibujada: la imagen nueva y cómo se dibujó. */
    data class ShapeChange(val mediaId: String, val spec: com.amaranto.core.model.block.ShapeSpec) : CommandArgs
    data class Borders(val borders: CellBorders) : CommandArgs
    /** Marco de párrafo; null lo quita. */
    data class ParagraphBorder(val border: Border?) : CommandArgs
    data class BorderChoice(val preset: BorderPreset, val border: Border = Border()) : CommandArgs
    data class StyleChoice(val style: TableStyle) : CommandArgs

    /** Estilo de la galería de tablas, con sus opciones. */
    data class LookChoice(val look: com.amaranto.core.model.block.TableLook) : CommandArgs
    data class CellAlign(val align: VerticalAlign) : CommandArgs

    /** Alineación horizontal del texto de las celdas elegidas. */
    data class CellTextAlign(val alignment: Alignment) : CommandArgs
    data class ImageAlign(val alignment: Alignment) : CommandArgs

    data class TableAlign(val alignment: TableAlignment) : CommandArgs
    data class TabChoice(val stop: TabStop) : CommandArgs
    data class Page(val setup: PageSetup) : CommandArgs
    data class PageMargins(val margins: Margins) : CommandArgs
    data class StyleDefinition(val style: Style) : CommandArgs
    data class Revisions(val ids: Set<Int>) : CommandArgs

    /** Comentario [id] y, si hace falta, el texto de la respuesta. */
    data class CommentTarget(val id: Int, val text: String = "") : CommandArgs
}

/** Obtiene los argumentos con el tipo esperado o falla con un mensaje claro. */
inline fun <reified T : CommandArgs> CommandArgs.expect(): T =
    requireNotNull(this as? T) { "Se esperaban argumentos ${T::class.simpleName} y llegaron $this" }

/** Dónde se inserta una hoja nueva respecto a la hoja donde está el cursor. */
enum class SheetPlace { BEFORE, AFTER, END }
