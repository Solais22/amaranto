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
        "edicion.sustituirTexto" -> {
            val first = randomPosition(editor, random)
            val second = if (random.nextBoolean()) first else randomPosition(editor, random)
            CommandArgs.Replace(
                DocRange(minOf(first, second), maxOf(first, second)),
                listOf("", "a", " ", "hola", "😀", "\n", "x\ny").random(random),
            )
        }
        "edicion.escribirTexto" -> CommandArgs.Text(listOf("a", " ", "hola ", "😀", "\n", "- ", "1.", "é").random(random))
        "edicion.buscarSiguiente", "edicion.reemplazar", "edicion.reemplazarTodo" ->
            CommandArgs.Find(listOf("a", "ho", " ").random(random), listOf("", "aa", "b").random(random))
        "formato.tipoLetra", "imagen.textoAlternativo", "pagina.encabezado", "pagina.pie", "pagina.encabezadoPrimera", "pagina.piePrimera", "pagina.encabezadoPar", "pagina.piePar" -> CommandArgs.Text("x")
        "formato.tamanoLetra" -> CommandArgs.Number(random.nextInt(10, 60))
        "formato.espaciadoCaracteres" -> CommandArgs.Number(random.nextInt(-100, 400))
        "formato.colorLetra", "formato.resaltado", "tabla.sombreadoCelda", "parrafo.sombreado" -> CommandArgs.Color(random.nextInt(3))
        "tabla.textoATabla", "tabla.tablaATexto" -> CommandArgs.Text(listOf("tabulador", "coma", "punto_y_coma", "x").random(random))
        "tabla.formula" -> CommandArgs.Text(listOf("=SUMA(ARRIBA)", "=A1+B2", "=PROMEDIO(A1:B2)", "=(", "").random(random))
        "parrafo.letraCapital" -> CommandArgs.Number(random.nextInt(0, 7))
        "parrafo.interlineado" -> CommandArgs.Number(random.nextInt(120, 480))
        "parrafo.espacioAntes", "parrafo.espacioDespues", "parrafo.sangriaIzquierda", "parrafo.sangriaDerecha", "parrafo.sangriaPrimeraLinea" ->
            CommandArgs.Number(random.nextInt(0, 500))
        "estilo.aplicar" -> CommandArgs.Text(listOf("Normal", "Title", "Heading1", "Cita", "Enfasis", "Codigo").random(random))
        "estilo.crearDeCaracter", "estilo.crearDeParrafo" -> CommandArgs.Text(listOf("Uno", "Dos tres", "Mi estilo").random(random))
        "estilo.redefinir" -> CommandArgs.Text(listOf("Normal", "Heading1", "Cita", "Enfasis").random(random))
        "estilo.eliminar" -> CommandArgs.Text(listOf("uno", "Uno", "Dos_tres", "Mi_estilo", "DosTres", "MiEstilo", "Cita").random(random))
        "pagina.portada" -> CommandArgs.Text("hoy")
        "insertar.tabla" -> CommandArgs.TableSize(random.nextInt(1, 4), random.nextInt(1, 4))
        "tabla.redimensionar" -> {
            // Casi siempre el número de columnas de la tabla donde está el cursor.
            val table = editor.state.selection.anchor.cell
                ?.let { editor.document.block(editor.state.selection.anchor.blockIndex) as? Table }
            val columns = if (table == null || random.nextInt(10) == 0) random.nextInt(1, 4) else table.columnCount
            CommandArgs.TableShape(
                List(columns) { random.nextInt(200, 5000) },
                mapOf(random.nextInt(0, 3) to random.nextInt(0, 900)),
            )
        }
        "tabla.alineacionVertical" -> CommandArgs.CellAlign(VerticalAlign.entries.random(random))
        "parrafo.borde" -> CommandArgs.ParagraphBorder(if (random.nextBoolean()) null else com.amaranto.core.model.block.Border())
        "tabla.alinearCelda" -> CommandArgs.CellTextAlign(com.amaranto.core.model.style.Alignment.entries.random(random))
        "tabla.altoFila", "tabla.anchoColumna" -> CommandArgs.Number(random.nextInt(-300, 300))
        "tabla.alineacion" -> CommandArgs.TableAlign(TableAlignment.entries.random(random))
        "tabla.opcionesEstilo" -> CommandArgs.LookChoice(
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
        "tabla.estiloTabla" -> CommandArgs.StyleChoice(TableStyle.entries.random(random))
        "tabla.modeloBordes" -> CommandArgs.BorderChoice(BorderPreset.entries.random(random))
        "insertar.imagen" -> CommandArgs.Picture(Image("m", 500, 500))
        "insertar.dibujo" -> CommandArgs.Drawings(listOf(-1 to Image("d", 400, 400)))
        "imagen.redimensionar" -> CommandArgs.Size(200, 200)
        "imagen.deformar" -> CommandArgs.ImageShape(300, 150, Crop(left = 0.1f))
        "imagen.escalar" -> CommandArgs.Number(random.nextInt(1, 500))
        "imagen.alinear" -> CommandArgs.ImageAlign(com.amaranto.core.model.style.Alignment.entries[random.nextInt(3)])
        "revision.nuevoComentario" -> CommandArgs.Text("comentario")
        "parrafo.tabulacion" -> CommandArgs.TabChoice(com.amaranto.core.model.style.TabStop(random.nextInt(1, 9000) * 2))
        "referencias.notaAlFinal", "referencias.notaAlPie" -> CommandArgs.Text(listOf("", "nota", " x ").random(random))
        "referencias.marcador", "referencias.quitarMarcador" -> CommandArgs.Text(listOf("A", "B", " ").random(random))
        "correspondencia.insertarCampo" -> CommandArgs.Text(listOf("Nombre", "Código postal", " ", "a|b").random(random))
        "parrafo.formatoLista", "parrafo.formatoListaSoloAqui" -> CommandArgs.Text(listOf("1.", "a)", "I.", "•", "zz", "1\tArt %n:", "a\t(%n)").random(random))
        "referencias.citarPagina" -> CommandArgs.Text(listOf("A\t2", "B\t1", "A", "A\tx").random(random))
        "imagen.brilloContraste" -> CommandArgs.ImageAdjust(random.nextInt(-150, 150), random.nextInt(-150, 150))
        "imagen.tonoColor" -> CommandArgs.ImageToneChoice(com.amaranto.core.model.block.ImageTone.entries.random(random))
        "tabla.reanclar", "imagen.reanclar" -> CommandArgs.Reanchor(
            random.nextInt(editor.document.blockCount),
            com.amaranto.core.model.style.Alignment.entries.random(random),
        )
        "tabla.margenInterno" -> CommandArgs.Number(random.nextInt(-100, 2000))
        "tabla.esquinas" -> CommandArgs.Number(random.nextInt(-100, 2000))
        "tabla.textoAlternativo" -> CommandArgs.Text(listOf("", "Ventas", " x ").random(random))
        "objeto.agrupar", "objeto.desagrupar" -> CommandArgs.Text(listOf("", "0", "0,1", "0,1,2", "1,3", "x").random(random))
        "imagen.mover" -> CommandArgs.Nudge(random.nextInt(-3000, 3000), random.nextInt(-3000, 3000))
        "imagen.figura" -> CommandArgs.ShapeChange("forma-azar", com.amaranto.core.model.block.ShapeSpec("OVAL", -1, null, random.nextInt(0, 61)))
        "cuadro.modelo" -> CommandArgs.Text(listOf("frame", "plain", "note", "quote", "highlight", "zzz").random(random))
        "cuadro.tipoBorde" -> CommandArgs.Text(listOf("NONE", "SINGLE", "DOUBLE", "DASHED", "zzz").random(random))
        "cuadro.grosorBorde" -> CommandArgs.Number(random.nextInt(0, 20000))
        "pagina.columnas" -> CommandArgs.Number(random.nextInt(1, 5))
        "pagina.marcaAgua" -> CommandArgs.Text(listOf("", "BORRADOR", "  copia  ", "x".repeat(60)).random(random))
        "pagina.bordePagina" -> CommandArgs.Number(random.nextInt(-1, 5))
        "parrafo.quitarTabulacion" -> CommandArgs.Number(1440)
        "insertar.enlace" -> CommandArgs.Text(listOf("ejemplo.com", "ana@ejemplo.com", "no válido").random(random))
        "referencias.leyenda" -> CommandArgs.Text(listOf("Figura", "Tabla", "Ilustración").random(random))
        "pagina.tamanoPagina" -> CommandArgs.Size(random.nextInt(0, 20000), random.nextInt(0, 20000))
        "pagina.margenes" -> CommandArgs.PageMargins(
            Margins(random.nextInt(0, 6000), random.nextInt(0, 6000), random.nextInt(0, 6000), random.nextInt(0, 6000)),
        )
        "pagina.colorPagina" -> CommandArgs.Color(listOf(null, -1, -2).random(random))
        "parrafo.sangriaEspecial" -> CommandArgs.Text(SpecialIndent.entries.random(random).name)
        "diseno.espaciadoParrafo" -> CommandArgs.Text(SpacingPreset.entries.random(random).name)
        "diseno.conjuntoEstilos" -> CommandArgs.Text(StyleSet.entries.random(random).name)
        "diseno.temaColor" -> CommandArgs.Text(com.amaranto.core.model.style.ColorTheme.entries.random(random).name)
        "hoja.mover" -> CommandArgs.Number(listOf(-1, 1).random(random))
        "pagina.adornoQuitar", "pagina.adornoMover", "pagina.adornoColor", "pagina.adornoTamano", "pagina.adornoDuplicar", "pagina.adornoCapa" ->
            CommandArgs.Decoration(random.nextInt(-1, 7), random.nextInt(-1, 3), random.nextInt(-500, 500), random.nextInt(0, 2))
        else -> CommandArgs.None
    }

    /** Comandos que necesitan argumentos preparados y se prueban aparte. */
    private val excluded = setOf(
        "seleccion.fijar", "edicion.deshacer", "edicion.rehacer", "estilo.crear", "estilo.actualizar", "imagen.recortar", "imagen.ajusteTexto",
        "tabla.bordes", "pagina.configurarPagina", "hoja.insertar", "pagina.configurarHoja", "pagina.restablecer", "revision.aceptar", "revision.rechazar", "revision.responderComentario",
        "revision.resolverComentario", "revision.borrarComentario", "revision.proteger", "revision.quitarProteccion", "revision.comparar", "referencias.agregarFuente", "referencias.quitarFuente", "referencias.citarFuente", "referencias.marcarEntrada", "referencias.referenciaCruzada",
    )

    @Test
    fun `secuencias al azar`() {
        repeat(150) { seed ->
            val random = Random(seed)
            val clock = FakeClock()
            val editor = editor("Hola a todos", "", "Segundo párrafo 😀", clock = clock)
            val initial = editor.document
            val ids = editor.registry.all.map { it.id }.filterNot { it in excluded }
            val typical = listOf("edicion.escribirTexto", "edicion.borrarAtras", "edicion.borrarAdelante", "edicion.nuevoParrafo")
            val trace = ArrayList<String>()
            // Solo «salto de línea» puede dejar un '\n' dentro de un párrafo (y lo que luego lo copie).
            var lineBreaks = false
            repeat(120) {
                clock.advance(random.nextLong(0, 1500))
                if (random.nextInt(3) == 0) {
                    val anchor = randomPosition(editor, random)
                    val focus = if (random.nextBoolean()) anchor else randomPosition(editor, random)
                    editor.execute("seleccion.fijar", CommandArgs.Select(Selection(anchor, focus)))
                    trace.add("select $anchor $focus")
                }
                val id = if (random.nextBoolean()) typical.random(random) else ids.random(random)
                val args = randomArgs(id, editor, random)
                trace.add("$id $args")
                try {
                    editor.execute(id, args)
                    if (id == "edicion.saltoLinea") lineBreaks = true
                    editor.registry.all.forEach { editor.commandState(it.id) }
                    ListLabels.compute(editor.document)
                    val selection = editor.state.selection
                    check(editor.document.clamp(selection.anchor) == selection.anchor) { "ancla no válida" }
                    check(editor.document.clamp(selection.focus) == selection.focus) { "foco no válido" }
                    check(lineBreaks || editor.document.blocks.filterIsInstance<Paragraph>().none { '\n' in it.text })
                } catch (error: Throwable) {
                    throw AssertionError("semilla $seed: ${trace.takeLast(8).joinToString("\n")}", error)
                }
            }
            val final = editor.document
            var steps = 0
            while (editor.canUndo) {
                editor.execute("edicion.deshacer")
                steps++
            }
            if (steps < 200) assertEquals(initial, editor.document, "deshacer, semilla $seed")
            while (editor.canRedo) editor.execute("edicion.rehacer")
            assertEquals(final, editor.document, "rehacer, semilla $seed")
        }
    }
}
