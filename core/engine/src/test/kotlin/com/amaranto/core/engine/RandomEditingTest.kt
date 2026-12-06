package com.amaranto.core.engine

import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.paragraph.SpecialIndent
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableAlignment
import com.amaranto.core.model.block.VerticalAlign
import com.amaranto.core.model.edit.BorderPreset
import com.amaranto.core.model.edit.TableStyle
import com.amaranto.core.model.list.ListLabels
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.SpacingPreset
import com.amaranto.core.model.style.StyleSet
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Miles de comandos al azar: nada debe fallar y deshacer y rehacer deben ser exactos. */
class RandomEditingTest {
    private fun randomPosition(editor: Editor, random: Random): DocPosition {
        val document = editor.document
        val index = random.nextInt(document.blockCount)
        return when (val block = document.block(index)) {
            is Table -> if (random.nextInt(4) == 0) {
                DocPosition(index, random.nextInt(2))
            } else {
                val row = random.nextInt(block.rows.size)
                val cell = random.nextInt(block.rows[row].cells.size)
                val inner = random.nextInt(block.cell(row, cell).blocks.size)
                val length = block.cell(row, cell).blocks[inner].positionLength
                inCell(index, row, cell, random.nextInt(length + 1))
                    .let { it.copy(cell = it.cell!!.copy(block = inner)) }
            }
            else -> DocPosition(index, random.nextInt(block.positionLength + 1))
        }
    }

    private fun randomArgs(id: String, editor: Editor, random: Random): CommandArgs = when (id) {
        "edit.replaceText" -> {
            val first = randomPosition(editor, random)
            val second = if (random.nextBoolean()) first else randomPosition(editor, random)
            CommandArgs.Replace(
                DocRange(minOf(first, second), maxOf(first, second)),
                listOf("", "a", " ", "hola", "😀", "\n", "x\ny").random(random),
            )
        }
        "edit.insertText" -> CommandArgs.Text(listOf("a", " ", "hola ", "😀", "\n", "- ", "1.", "é").random(random))
        "edit.findNext", "edit.replace", "edit.replaceAll" ->
            CommandArgs.Find(listOf("a", "ho", " ").random(random), listOf("", "aa", "b").random(random))
        "format.fontFamily", "image.altText", "layout.header", "layout.footer", "layout.firstHeader", "layout.firstFooter", "layout.evenHeader", "layout.evenFooter" -> CommandArgs.Text("x")
        "format.fontSize" -> CommandArgs.Number(random.nextInt(10, 60))
        "format.color", "format.highlight", "table.shading", "para.shading" -> CommandArgs.Color(random.nextInt(3))
        "para.lineSpacing" -> CommandArgs.Number(random.nextInt(120, 480))
        "para.spaceBefore", "para.spaceAfter", "para.indentStart", "para.indentEnd", "para.firstLineIndent" ->
            CommandArgs.Number(random.nextInt(0, 500))
        "style.apply" -> CommandArgs.Text(listOf("Normal", "Title", "Heading1").random(random))
        "insert.table" -> CommandArgs.TableSize(random.nextInt(1, 4), random.nextInt(1, 4))
        "table.resize" -> {
            // Casi siempre el número de columnas de la tabla donde está el cursor.
            val table = editor.state.selection.anchor.cell
                ?.let { editor.document.block(editor.state.selection.anchor.blockIndex) as? Table }
            val columns = if (table == null || random.nextInt(10) == 0) random.nextInt(1, 4) else table.columnCount
            CommandArgs.TableShape(
                List(columns) { random.nextInt(200, 5000) },
                mapOf(random.nextInt(0, 3) to random.nextInt(0, 900)),
            )
        }
        "table.verticalAlign" -> CommandArgs.CellAlign(VerticalAlign.entries.random(random))
        "para.border" -> CommandArgs.ParagraphBorder(if (random.nextBoolean()) null else com.amaranto.core.model.block.Border())
        "table.cellAlign" -> CommandArgs.CellTextAlign(com.amaranto.core.model.style.Alignment.entries.random(random))
        "table.rowHeightBy", "table.columnWidthBy" -> CommandArgs.Number(random.nextInt(-300, 300))
        "table.alignment" -> CommandArgs.TableAlign(TableAlignment.entries.random(random))
        "table.look" -> CommandArgs.LookChoice(
            com.amaranto.core.model.block.TableLook(
                com.amaranto.core.model.block.TablePattern.entries.random(random),
                0xFF4472C4.toInt(),
                header = random.nextBoolean(),
                total = random.nextBoolean(),
                firstColumn = random.nextBoolean(),
                lastColumn = random.nextBoolean(),
                bandedRows = random.nextBoolean(),
                bandedColumns = random.nextBoolean(),
            ),
        )
        "table.style" -> CommandArgs.StyleChoice(TableStyle.entries.random(random))
        "table.borderPreset" -> CommandArgs.BorderChoice(BorderPreset.entries.random(random))
        "insert.image" -> CommandArgs.Picture(Image("m", 500, 500))
        "image.resize" -> CommandArgs.Size(200, 200)
        "image.reshape" -> CommandArgs.ImageShape(300, 150, Crop(left = 0.1f))
        "image.scale" -> CommandArgs.Number(random.nextInt(1, 500))
        "image.align" -> CommandArgs.ImageAlign(com.amaranto.core.model.style.Alignment.entries[random.nextInt(3)])
        "review.addComment" -> CommandArgs.Text("comentario")
        "para.tabStop" -> CommandArgs.TabChoice(com.amaranto.core.model.style.TabStop(random.nextInt(1, 9000) * 2))
        "references.endnote" -> CommandArgs.Text(listOf("", "nota", " x ").random(random))
        "image.adjust" -> CommandArgs.ImageAdjust(random.nextInt(-150, 150), random.nextInt(-150, 150))
        "image.tone" -> CommandArgs.ImageToneChoice(com.amaranto.core.model.block.ImageTone.entries.random(random))
        "image.move" -> CommandArgs.Nudge(random.nextInt(-3000, 3000), random.nextInt(-3000, 3000))
        "image.shape" -> CommandArgs.ShapeChange("forma-azar", com.amaranto.core.model.block.ShapeSpec("OVAL", -1, null, random.nextInt(0, 61)))
        "box.preset" -> CommandArgs.Text(listOf("frame", "plain", "note", "quote", "highlight", "zzz").random(random))
        "box.borderStyle" -> CommandArgs.Text(listOf("NONE", "SINGLE", "DOUBLE", "DASHED", "zzz").random(random))
        "box.width" -> CommandArgs.Number(random.nextInt(0, 20000))
        "layout.columns" -> CommandArgs.Number(random.nextInt(1, 5))
        "para.tabStopRemove" -> CommandArgs.Number(1440)
        "insert.link" -> CommandArgs.Text(listOf("ejemplo.com", "ana@ejemplo.com", "no válido").random(random))
        "references.caption" -> CommandArgs.Text(listOf("Figura", "Tabla", "Ilustración").random(random))
        "layout.pageSize" -> CommandArgs.Size(random.nextInt(0, 20000), random.nextInt(0, 20000))
        "layout.margins" -> CommandArgs.PageMargins(
            Margins(random.nextInt(0, 6000), random.nextInt(0, 6000), random.nextInt(0, 6000), random.nextInt(0, 6000)),
        )
        "layout.pageColor" -> CommandArgs.Color(listOf(null, -1, -2).random(random))
        "para.specialIndent" -> CommandArgs.Text(SpecialIndent.entries.random(random).name)
        "design.paragraphSpacing" -> CommandArgs.Text(SpacingPreset.entries.random(random).name)
        "design.styleSet" -> CommandArgs.Text(StyleSet.entries.random(random).name)
        else -> CommandArgs.None
    }

    /** Comandos que necesitan argumentos preparados y se prueban aparte. */
    private val excluded = setOf(
        "select.set", "edit.undo", "edit.redo", "style.create", "style.update", "image.crop", "image.wrap",
        "table.borders", "layout.pageSetup", "review.accept", "review.reject", "review.replyComment",
        "review.resolveComment", "review.deleteComment",
    )

    @Test
    fun `secuencias al azar`() {
        repeat(150) { seed ->
            val random = Random(seed)
            val clock = FakeClock()
            val editor = editor("Hola a todos", "", "Segundo párrafo 😀", clock = clock)
            val initial = editor.document
            val ids = editor.registry.all.map { it.id }.filterNot { it in excluded }
            val typical = listOf("edit.insertText", "edit.deleteBackward", "edit.deleteForward", "edit.newParagraph")
            val trace = ArrayList<String>()
            repeat(120) {
                clock.advance(random.nextLong(0, 1500))
                if (random.nextInt(3) == 0) {
                    val anchor = randomPosition(editor, random)
                    val focus = if (random.nextBoolean()) anchor else randomPosition(editor, random)
                    editor.execute("select.set", CommandArgs.Select(Selection(anchor, focus)))
                    trace.add("select $anchor $focus")
                }
                val id = if (random.nextBoolean()) typical.random(random) else ids.random(random)
                val args = randomArgs(id, editor, random)
                trace.add("$id $args")
                try {
                    editor.execute(id, args)
                    editor.registry.all.forEach { editor.commandState(it.id) }
                    ListLabels.compute(editor.document)
                    val selection = editor.state.selection
                    check(editor.document.clamp(selection.anchor) == selection.anchor) { "ancla no válida" }
                    check(editor.document.clamp(selection.focus) == selection.focus) { "foco no válido" }
                    check(editor.document.blocks.filterIsInstance<Paragraph>().none { '\n' in it.text })
                } catch (error: Throwable) {
                    throw AssertionError("semilla $seed: ${trace.takeLast(8).joinToString("\n")}", error)
                }
            }
            val final = editor.document
            var steps = 0
            while (editor.canUndo) {
                editor.execute("edit.undo")
                steps++
            }
            if (steps < 200) assertEquals(initial, editor.document, "deshacer, semilla $seed")
            while (editor.canRedo) editor.execute("edit.redo")
            assertEquals(final, editor.document, "rehacer, semilla $seed")
        }
    }
}
