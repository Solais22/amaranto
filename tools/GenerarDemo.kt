// Genera docs/demo/Informe-de-demostracion.docx con el propio motor de Amaranto.
// Sirve de documento de ejemplo y de base para las capturas del repositorio.
// Se compila con tools/generar_demo.sh (usa kotlinc y las fuentes de core/).
package com.amaranto.core.engine

import com.amaranto.core.docx.DocxWriter
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.references.Bibliography
import com.amaranto.core.model.style.CharFormat
import java.io.File

private fun text(value: String, style: String = "Normal") = Paragraph(listOf(Run(value)), style)

private fun cell(value: String, header: Boolean = false) = TableCell(
    blocks = listOf(Paragraph(listOf(Run(value, CharFormat(bold = true.takeIf { header }))))),
    shading = if (header) 0xFFD9E2F3.toInt() else null,
)

private fun table(): Table {
    val head = listOf("Proyecto", "Trimestre 1", "Trimestre 2", "Total")
    val rows = listOf(
        listOf("Biblioteca", "120", "140", ""),
        listOf("Plantillas", "80", "95", ""),
        listOf("Revisión", "60", "110", ""),
    )
    val width = PageSetup().contentWidth / head.size
    return Table(
        columnWidths = List(head.size) { width },
        rows = listOf(TableRow(head.map { cell(it, true) }, isHeader = true)) + rows.map { r -> TableRow(r.map { cell(it) }) },
    )
}

fun main(args: Array<String>) {
    val editor = editorOf(
        text("Informe trimestral de proyectos", "Title"),
        text("Amaranto · documento de demostración"),
        text("Resumen", "Heading1"),
        text("Este informe muestra lo que Amaranto sabe hacer: títulos con índice, tablas con fórmulas, leyendas, bibliografía, comentarios y control de cambios. Los avances del trimestre se resumen en la tabla de resultados."),
        text("Resultados", "Heading1"),
        text("Cada proyecto sumó horas de trabajo en los dos trimestres. El total se calcula con una fórmula de tabla."),
        table(),
        text("Método", "Heading1"),
        text("Las horas se registraron cada semana y se revisaron entre pares. El criterio sigue el trabajo de referencia sobre medición de proyectos."),
        text("Esquema del proceso: planear, escribir, revisar y publicar."),
        text("Conclusiones", "Heading1"),
        text("El equipo cumplió el plan y la revisión fue el apartado que más creció. El próximo trimestre se reforzarán las plantillas."),
    )
    val table = 6
    // Totales con fórmulas de tabla.
    for (row in 1..3) {
        editor.select(inCell(table, row, 3))
        editor.run("tabla.formula", "=SUMA(IZQUIERDA)")
    }
    // Leyendas: la de la tabla va encima; la de la figura, bajo su párrafo.
    editor.select(inCell(table, 1, 0))
    editor.run("referencias.leyenda", "Tabla")
    val figura = editor.texts.indexOfFirst { it.startsWith("Esquema del proceso") }
    editor.select(figura, 0)
    editor.run("referencias.leyenda", "Figura")
    val leyendaFigura = editor.texts.indexOfFirst { it.startsWith("Figura") }
    editor.select(leyendaFigura, editor.texts[leyendaFigura].length)
    editor.typeText("Fases del proceso de trabajo")
    val leyendaTabla = editor.texts.indexOfFirst { it.startsWith("Tabla") }
    editor.select(leyendaTabla, editor.texts[leyendaTabla].length)
    editor.typeText("Horas por proyecto y trimestre")
    // Bibliografía y una cita.
    editor.execute("referencias.agregarFuente", CommandArgs.Text("García, L.\tMedir proyectos de software\t2021\tEditorial Horizonte"))
    editor.execute("referencias.agregarFuente", CommandArgs.Text("Ruiz, M.\tRevisión entre pares en equipos pequeños\t2019\tEdiciones Norte"))
    val fuente = Bibliography.entries(editor.document).first { it.surname == "García" }
    val metodo = editor.texts.indexOfFirst { it.startsWith("Las horas se registraron") }
    editor.select(metodo, editor.texts[metodo].length - 1)
    editor.typeText(" ")
    editor.execute("referencias.citarFuente", CommandArgs.Text(fuente.name))
    // Un comentario y un cambio controlado.
    val resumen = editor.texts.indexOfFirst { it.startsWith("Este informe") }
    editor.select(resumen, 0, 4)
    editor.run("revision.nuevoComentario", "¿Añadimos una gráfica de barras con estos datos?")
    val conclusion = editor.texts.indexOfFirst { it.startsWith("El equipo cumplió") }
    editor.execute("revision.controlCambios")
    editor.select(conclusion, 10, 17)
    editor.run("edicion.escribirTexto", "superó")
    editor.execute("revision.controlCambios")
    // Índices al principio (después del subtítulo).
    editor.select(1, 0)
    editor.execute("referencias.insertarIndice")
    val bytes = DocxWriter.write(editor.document, title = "Informe de demostración")
    File(args[0]).writeBytes(bytes)
    println("Escrito ${args[0]} (${bytes.size} bytes)")
    println(editor.texts.joinToString("\n"))
}
