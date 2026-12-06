package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.command.ToggleState
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.core.model.block.CellBorders
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.FieldType
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.TextWrap
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.edit.BorderPreset
import com.amaranto.core.model.edit.TableStyle
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ObjectCommandsTest {
    private fun Editor.table(index: Int = 0) = document.block(index) as Table

    private val Editor.span get() = state.selection.anchor to state.selection.focus

    private fun tableEditor(rows: Int = 3, columns: Int = 3): Editor {
        val editor = editor("")
        editor.execute("insert.table", CommandArgs.TableSize(rows, columns))
        return editor
    }

    @Test
    fun `insertar tabla ocupa el ancho de la pagina y deja el cursor dentro`() {
        val editor = tableEditor()
        assertEquals(listOf("Table", ""), editor.texts)
        assertEquals(inCell(0, 0, 0), editor.cursor)
        assertEquals(9360, editor.table().columnWidths.sum())
        assertFalse(editor.commandState("insert.table").enabled)
        assertFalse(editor.commandState("insert.pageBreak").enabled)
        editor.typeText("hola")
        assertEquals("Table", editor.texts[0])
        editor.execute("edit.undo")
        editor.execute("edit.undo")
        assertEquals(listOf(""), editor.texts)
    }

    @Test
    fun `filas y columnas`() {
        val editor = tableEditor(2, 2)
        editor.execute("table.insertRowBelow")
        assertEquals(3 to inCell(0, 1, 0), editor.table().rows.size to editor.cursor)
        editor.execute("table.insertColumnRight")
        assertEquals(3 to inCell(0, 1, 1), editor.table().columnCount to editor.cursor)
        editor.execute("table.deleteRow")
        assertEquals(2, editor.table().rows.size)
        editor.execute("table.deleteColumn")
        assertEquals(2, editor.table().columnCount)
        editor.select(inCell(0, 0, 0), inCell(0, 1, 1))
        editor.execute("table.deleteRow")
        assertEquals(listOf("", ""), editor.texts)
    }

    @Test
    fun `insertar encima y a la izquierda sin salirse de la pagina`() {
        val editor = tableEditor(2, 2)
        editor.typeText("a")
        editor.execute("table.insertRowAbove")
        assertEquals(3 to inCell(0, 0, 0), editor.table().rows.size to editor.cursor)
        assertEquals("a", (editor.table().cell(1, 0).blocks[0] as Paragraph).text)
        editor.execute("table.insertColumnLeft")
        assertEquals(3 to inCell(0, 0, 0), editor.table().columnCount to editor.cursor)
        assertEquals("a", (editor.table().cell(1, 1).blocks[0] as Paragraph).text)
        assertEquals(listOf(3120, 3120, 3120), editor.table().columnWidths)
    }

    @Test
    fun `cambiar medidas es un solo paso de deshacer`() {
        val editor = tableEditor(2, 3)
        val before = editor.table()
        assertTrue(editor.execute("table.resize", CommandArgs.TableShape(listOf(2000, 4240, 3120), mapOf(1 to 900))))
        assertEquals(listOf(2000, 4240, 3120), editor.table().columnWidths)
        assertEquals(listOf(440, 900), editor.table().rows.map { it.minHeight })
        assertEquals(inCell(0, 0, 0), editor.cursor)
        editor.execute("edit.undo")
        assertEquals(before, editor.table())
        // Sin cambios, con columnas de más o con anchos imposibles no hace nada.
        assertFalse(editor.execute("table.resize", CommandArgs.TableShape(before.columnWidths)))
        assertFalse(editor.execute("table.resize", CommandArgs.TableShape(listOf(100, 100))))
        assertFalse(editor.execute("table.resize", CommandArgs.TableShape(listOf(0, 100, 100))))
    }

    @Test
    fun `igualar columnas y ajustar a la pagina`() {
        val editor = tableEditor(1, 3)
        assertFalse(editor.commandState("table.distributeColumns").enabled)
        assertFalse(editor.commandState("table.fitPage").enabled)
        editor.execute("table.resize", CommandArgs.TableShape(listOf(1000, 2000, 3000)))
        editor.execute("table.distributeColumns")
        assertEquals(listOf(2000, 2000, 2000), editor.table().columnWidths)
        editor.execute("table.fitPage")
        assertEquals(listOf(3120, 3120, 3120), editor.table().columnWidths)
        editor.execute("table.resize", CommandArgs.TableShape(listOf(1000, 2000, 3000)))
        editor.select(inCell(0, 0, 0), inCell(0, 0, 1))
        editor.execute("table.distributeColumns")
        assertEquals(listOf(1500, 1500, 3000), editor.table().columnWidths)
    }

    @Test
    fun `seleccionar celda, fila, columna y tabla`() {
        val editor = tableEditor(3, 3)
        // Una celda vacía no tiene nada que resaltar.
        assertFalse(editor.commandState("table.selectCell").enabled)
        editor.typeText("hola")
        editor.select(inCell(0, 0, 0, offset = 2), inCell(0, 0, 0, offset = 2))
        editor.execute("table.selectCell")
        assertEquals(inCell(0, 0, 0) to inCell(0, 0, 0, offset = 4), editor.span)
        editor.select(inCell(0, 1, 1), inCell(0, 1, 1))
        editor.execute("table.selectRow")
        assertEquals(inCell(0, 1, 0) to inCell(0, 1, 2), editor.span)
        assertFalse(editor.commandState("table.selectRow").enabled)
        editor.select(inCell(0, 1, 1), inCell(0, 1, 1))
        editor.execute("table.selectColumn")
        assertEquals(inCell(0, 0, 1) to inCell(0, 2, 1), editor.span)
        editor.execute("table.selectTable")
        assertEquals(inCell(0, 0, 0) to inCell(0, 2, 2), editor.span)
        editor.execute("table.deleteRow")
        assertEquals(listOf("", ""), editor.texts)
    }

    @Test
    fun `seleccionar con celdas combinadas`() {
        val editor = tableEditor(3, 3)
        editor.select(inCell(0, 0, 2), inCell(0, 2, 2))
        editor.execute("table.mergeCells")
        editor.select(inCell(0, 2, 0), inCell(0, 2, 0))
        editor.execute("table.selectRow")
        // La celda alta obliga a incluir las tres filas; el final queda en su origen.
        assertEquals(inCell(0, 2, 0) to inCell(0, 0, 2), editor.span)
        editor.execute("table.insertRowAbove")
        assertEquals(4, editor.table().rows.size)
        assertEquals(VerticalMerge.RESTART, editor.table().cell(1, 2).verticalMerge)
    }

    @Test
    fun `eliminar todas las columnas o la tabla`() {
        val columns = tableEditor(1, 2)
        columns.select(inCell(0, 0, 0), inCell(0, 0, 1))
        columns.execute("table.deleteColumn")
        assertEquals(listOf("", ""), columns.texts)
        val whole = tableEditor()
        whole.execute("table.delete")
        assertEquals(at(0, 0), whole.cursor)
        assertFalse(whole.commandState("table.delete").enabled)
    }

    @Test
    fun `combinar y dividir celdas`() {
        val editor = tableEditor()
        assertFalse(editor.commandState("table.mergeCells").enabled)
        editor.select(inCell(0, 0, 0), inCell(0, 1, 1))
        editor.execute("table.mergeCells")
        assertEquals(2, editor.table().cell(0, 0).gridSpan)
        assertEquals(VerticalMerge.RESTART, editor.table().cell(0, 0).verticalMerge)
        assertFalse(editor.commandState("table.mergeCells").enabled)
        editor.execute("table.splitCell")
        assertTrue(editor.table().rows.all { it.cells.size == 3 })
    }

    @Test
    fun `sombreado, bordes y fila de encabezado`() {
        val editor = tableEditor()
        editor.execute("table.shading", CommandArgs.Color(7))
        assertEquals(7, editor.table().cell(0, 0).shading)
        val borders = CellBorders.all(Border(BorderStyle.DASHED))
        editor.execute("table.borders", CommandArgs.Borders(borders))
        assertEquals(borders, editor.table().cell(0, 0).borders)
        editor.execute("table.headerRow")
        assertTrue(editor.table().rows[0].isHeader)
        assertEquals(ToggleState.ON, editor.commandState("table.headerRow").toggle)
        editor.select(inCell(0, 0, 0), inCell(0, 1, 0))
        assertEquals(ToggleState.MIXED, editor.commandState("table.headerRow").toggle)
        editor.execute("table.headerRow")
        assertTrue(editor.table().rows[1].isHeader)
        editor.execute("table.headerRow")
        assertFalse(editor.table().rows[0].isHeader)
    }

    @Test
    fun `los comandos de tabla se deshabilitan fuera`() {
        val editor = editor("a")
        for (command in editor.registry.all.filter { it.id.startsWith("table.") }) {
            assertFalse(editor.commandState(command.id).enabled, command.id)
            assertFalse(editor.execute(command.id), command.id)
        }
    }

    @Test
    fun `insertar imagen la ajusta al ancho y la selecciona`() {
        val editor = editor("ab")
        editor.select(0, 1)
        editor.execute("insert.image", CommandArgs.Picture(Image("m", 18720, 1000)))
        assertEquals(listOf("a", "Image", "b"), editor.texts)
        val image = editor.document.block(1) as Image
        assertEquals(9360 to 500, image.width to image.height)
        assertTrue(editor.commandState("image.rotate").enabled)
    }

    @Test
    fun `una imagen en una celda se ajusta a la celda`() {
        val editor = tableEditor(1, 3)
        editor.execute("insert.image", CommandArgs.Picture(Image("m", 6240, 6240)))
        assertEquals(3120, (editor.table().cell(0, 0).blocks[0] as Image).width)
        editor.execute("image.rotate")
        assertEquals(90, (editor.table().cell(0, 0).blocks[0] as Image).rotationDegrees)
    }

    @Test
    fun `editar imagen`() {
        val editor = editorOf(Image("m", 100, 100))
        editor.select(0, 0)
        editor.execute("image.resize", CommandArgs.Size(50, 60))
        editor.run("image.rotate", -90)
        editor.execute("image.crop", CommandArgs.Cropping(Crop(left = 0.25f)))
        editor.execute("image.wrap", CommandArgs.Wrapping(TextWrap.SQUARE))
        editor.run("image.altText", "gato")
        val expected = Image("m", 50, 60, 270, Crop(left = 0.25f), TextWrap.SQUARE, "gato")
        assertEquals(expected, editor.document.block(0))
        assertFalse(editor("a").commandState("image.resize").enabled)
    }

    @Test
    fun `escalar una imagen, ajustarla al ancho y borrarla`() {
        val editor = editorOf(Image("m", 2000, 1000))
        editor.select(0, 0)
        editor.execute("image.scale", CommandArgs.Number(50))
        assertEquals(1000 to 500, (editor.document.block(0) as Image).let { it.width to it.height })
        editor.execute("image.scale", CommandArgs.Number(1))
        // Nunca por debajo del mínimo.
        assertEquals(100, (editor.document.block(0) as Image).width)
        editor.execute("image.fitWidth")
        assertEquals(9360 to 4680, (editor.document.block(0) as Image).let { it.width to it.height })
        // Tocar la imagen la selecciona entera; así se borra.
        editor.select(at(0, 0), at(0, 1))
        editor.execute("edit.deleteBackward")
        assertFalse(editor.document.blocks.any { it is Image })
    }

    @Test
    fun `salto de pagina`() {
        val editor = editor("ab")
        editor.select(0, 1)
        editor.execute("insert.pageBreak")
        assertEquals(listOf("a", "PageBreak", "b"), editor.texts)
        assertEquals(at(2, 0), editor.cursor)
    }

    @Test
    fun `configurar pagina y orientacion`() {
        val editor = editor("a")
        editor.execute("layout.pageSetup", CommandArgs.Page(PageSetup(PageSize.A4)))
        assertEquals(PageSize.A4, editor.document.sections[0].pageSetup.size)
        assertEquals(ToggleState.ON, editor.commandState("layout.portrait").toggle)
        editor.execute("layout.landscape")
        assertEquals(Orientation.LANDSCAPE, editor.document.sections[0].pageSetup.orientation)
        assertEquals(ToggleState.OFF, editor.commandState("layout.portrait").toggle)
        assertFalse(editor.execute("layout.landscape"))
        editor.execute("layout.portrait")
        assertEquals(Orientation.PORTRAIT, editor.document.sections[0].pageSetup.orientation)
    }

    @Test
    fun `encabezado, pie y numeros de pagina`() {
        val editor = editor("a")
        editor.run("layout.header", "Informe\n2026")
        assertEquals(listOf("Informe", "2026"), editor.document.sections[0].header!!.paragraphs.map { it.text })
        editor.execute("layout.pageNumbers")
        editor.run("layout.footer", "Pie")
        val footer = editor.document.sections[0].footer!!.paragraphs
        assertEquals(FieldType.PAGE_NUMBER, footer.last().runs[0].field)
        assertEquals("Pie", footer.first().text)
        assertEquals(ToggleState.ON, editor.commandState("layout.pageNumbers").toggle)
        editor.execute("layout.pageNumbers")
        assertEquals(1, editor.document.sections[0].footer!!.paragraphs.size)
        editor.run("layout.footer", "")
        editor.run("layout.header", "")
        assertNull(editor.document.sections[0].footer)
        assertNull(editor.document.sections[0].header)
        editor.execute("layout.pageNumbers")
        editor.execute("layout.pageNumbers")
        assertNull(editor.document.sections[0].footer)
    }

    private fun Editor.fill(vararg values: String) {
        values.forEachIndexed { r, text ->
            select(inCell(0, r, 0), inCell(0, r, 0))
            typeText(text)
        }
    }

    private fun Table.firstColumn() = rows.map { (it.cells[0].blocks[0] as Paragraph).text }

    @Test
    fun `ordenar por columna numeros y texto, sin tocar encabezados`() {
        val editor = tableEditor(4, 2)
        editor.fill("Nombre", "10", "9", "100")
        editor.select(inCell(0, 0, 0), inCell(0, 0, 0))
        editor.execute("table.headerRow")
        editor.select(inCell(0, 1, 0), inCell(0, 1, 0))
        editor.execute("table.sortAscending")
        assertEquals(listOf("Nombre", "9", "10", "100"), editor.table().firstColumn())
        editor.execute("table.sortDescending")
        assertEquals(listOf("Nombre", "100", "10", "9"), editor.table().firstColumn())
        editor.execute("edit.undo")
        assertEquals(listOf("Nombre", "9", "10", "100"), editor.table().firstColumn())
    }

    @Test
    fun `ordenar texto sin distinguir mayusculas y rechazar combinaciones verticales`() {
        val editor = tableEditor(3, 2)
        editor.fill("beta", "Alfa", "carlos")
        editor.select(inCell(0, 0, 0), inCell(0, 0, 0))
        editor.execute("table.sortAscending")
        assertEquals(listOf("Alfa", "beta", "carlos"), editor.table().firstColumn())
        editor.select(inCell(0, 0, 1), inCell(0, 1, 1))
        editor.execute("table.mergeCells")
        assertFalse(editor.commandState("table.sortAscending").enabled)
    }

    @Test
    fun `alineacion horizontal, tamano exacto y borrar celdas`() {
        val editor = tableEditor(3, 3)
        editor.select(inCell(0, 0, 0), inCell(0, 1, 1))
        editor.execute("table.cellAlign", CommandArgs.CellTextAlign(com.amaranto.core.model.style.Alignment.CENTER))
        val table = editor.table()
        assertEquals(com.amaranto.core.model.style.Alignment.CENTER, (table.cell(1, 1).blocks[0] as Paragraph).properties.alignment)
        assertEquals(null, (table.cell(2, 2).blocks[0] as Paragraph).properties.alignment)

        editor.select(inCell(0, 1, 1), inCell(0, 1, 1))
        val baseHeight = editor.table().rows[1].minHeight
        editor.execute("table.rowHeightBy", CommandArgs.Number(400))
        assertEquals(baseHeight + 400, editor.table().rows[1].minHeight)
        assertEquals(baseHeight, editor.table().rows[0].minHeight)
        editor.execute("table.rowHeightBy", CommandArgs.Number(-100000))
        assertEquals(0, editor.table().rows[1].minHeight)

        val before = editor.table().columnWidths[1]
        editor.execute("table.columnWidthBy", CommandArgs.Number(-100))
        assertEquals(before - 100, editor.table().columnWidths[1])
        assertEquals(before, editor.table().columnWidths[0])

        editor.select(inCell(0, 0, 0), inCell(0, 0, 1))
        editor.execute("table.clearCells")
        assertEquals("", (editor.table().cell(0, 1).blocks[0] as Paragraph).text)
    }

    @Test
    fun `texto alrededor de la tabla se activa y se desactiva`() {
        val editor = tableEditor(2, 2)
        editor.select(inCell(0, 0, 0), inCell(0, 0, 0))
        editor.execute("table.alignment", CommandArgs.TableAlign(TableAlignment.CENTER))
        editor.execute("table.wrapAround")
        assertTrue(editor.table().wrapAround)
        // Una tabla centrada no flota: pasa a la izquierda al activar el texto alrededor.
        assertEquals(TableAlignment.START, editor.table().alignment)
        editor.execute("table.alignment", CommandArgs.TableAlign(TableAlignment.END))
        assertEquals(TableAlignment.END, editor.table().alignment)
        editor.execute("table.wrapAround")
        assertEquals(false, editor.table().wrapAround)
    }

    @Test
    fun `alineacion vertical y posicion de la tabla`() {
        val editor = tableEditor(2, 2)
        editor.select(inCell(0, 0, 0), inCell(0, 0, 1))
        editor.execute("table.verticalAlign", CommandArgs.CellAlign(VerticalAlign.CENTER))
        assertEquals(VerticalAlign.CENTER, editor.table().cell(0, 1).verticalAlign)
        assertEquals(VerticalAlign.TOP, editor.table().cell(1, 0).verticalAlign)
        editor.execute("table.alignment", CommandArgs.TableAlign(TableAlignment.END))
        assertEquals(TableAlignment.END, editor.table().alignment)
        // Cambiar el tamaño no pierde la posición.
        editor.execute("table.distributeColumns")
        editor.execute("table.insertRowBelow")
        assertEquals(TableAlignment.END, editor.table().alignment)
    }

    @Test
    fun `bordes predefinidos y estilos de tabla`() {
        val editor = tableEditor(3, 3)
        val red = Border(BorderStyle.DOUBLE, 12, 0xFFFF0000.toInt())
        editor.select(inCell(0, 0, 0), inCell(0, 2, 2))
        editor.execute("table.borderPreset", CommandArgs.BorderChoice(BorderPreset.NONE))
        assertEquals(BorderStyle.NONE, editor.table().cell(1, 1).borders.top.style)
        editor.execute("table.borderPreset", CommandArgs.BorderChoice(BorderPreset.OUTER, red))
        assertEquals(red, editor.table().cell(0, 0).borders.top)
        assertEquals(red, editor.table().cell(2, 2).borders.end)
        assertEquals(BorderStyle.NONE, editor.table().cell(1, 1).borders.top.style)
        editor.execute("table.borderPreset", CommandArgs.BorderChoice(BorderPreset.INNER, red))
        assertEquals(red, editor.table().cell(1, 1).borders.top)
        editor.execute("table.style", CommandArgs.StyleChoice(TableStyle.BANDED))
        assertTrue(editor.table().rows[0].isHeader)
        assertEquals(null, editor.table().cell(1, 0).shading)
        assertEquals(BorderStyle.SINGLE, editor.table().cell(1, 1).borders.top.style)
        editor.execute("table.style", CommandArgs.StyleChoice(TableStyle.NO_BORDERS))
        assertEquals(BorderStyle.NONE, editor.table().cell(1, 1).borders.start.style)
        editor.execute("edit.undo")
        assertTrue(editor.table().rows[0].isHeader)
    }

    @Test
    fun `mover tabla y dividirla`() {
        val editor = editor("antes")
        editor.select(at(0, 5))
        editor.execute("insert.table", CommandArgs.TableSize(3, 2))
        assertEquals(1, editor.cursor.blockIndex)
        editor.execute("table.moveUp")
        assertTrue(editor.document.block(0) is Table)
        assertEquals(0, editor.cursor.blockIndex)
        assertFalse(editor.commandState("table.moveUp").enabled)
        editor.execute("table.moveDown")
        assertTrue(editor.document.block(1) is Table)
        editor.select(inCell(1, 2, 0), inCell(1, 2, 0))
        editor.execute("table.split")
        assertEquals(listOf("Paragraph", "Table", "Paragraph", "Table"), editor.document.blocks.map { it::class.simpleName }.take(4))
        assertEquals(2, (editor.document.block(1) as Table).rows.size)
        assertEquals(1, (editor.document.block(3) as Table).rows.size)
        assertEquals(3, editor.cursor.blockIndex)
        // No se divide por la primera fila.
        editor.select(inCell(1, 0, 0), inCell(1, 0, 0))
        assertFalse(editor.commandState("table.split").enabled)
    }
}
