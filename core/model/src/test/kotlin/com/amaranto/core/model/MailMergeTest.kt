package com.amaranto.core.model

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.merge.Csv
import com.amaranto.core.model.merge.EnvelopeSize
import com.amaranto.core.model.merge.FieldCase
import com.amaranto.core.model.merge.LabelLayout
import com.amaranto.core.model.merge.Labels
import com.amaranto.core.model.merge.MailMerge
import com.amaranto.core.model.merge.MergeFields
import com.amaranto.core.model.merge.MergeJob
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MailMergeTest {
    private val data = Csv.parse("Nombre,Ciudad,Empresa\nana lópez,Morelia,\nLUIS DE LA ROSA,\"Mérida, Yuc.\",Acme\n")

    @Test
    fun elCsvLeeComillasComasYSaltosDentroDeUnDato() {
        val table = Csv.parse("a,b\n\"x, y\",\"dice \"\"hola\"\"\"\n\"uno\ndos\",3\n")
        assertEquals(listOf("a", "b"), table.headers)
        assertEquals(listOf("x, y", "dice \"hola\""), table.rows[0])
        assertEquals(listOf("uno\ndos", "3"), table.rows[1])
    }

    @Test
    fun elCsvDetectaElSeparadorYQuitaLaMarcaDeOrden() {
        assertEquals(';', Csv.detectDelimiter("a;b;c\n1;2;3"))
        assertEquals('\t', Csv.detectDelimiter("a\tb\n1\t2"))
        assertEquals(',', Csv.detectDelimiter("solo una columna"))
        // Una coma dentro de comillas en la primera fila no cuenta como separador.
        assertEquals(';', Csv.detectDelimiter("\"a,b,c\";d\n1;2"))
        val table = Csv.parse("\uFEFFNombre;Edad\r\nAna;30\r\n\r\nLuis;41\r\n")
        assertEquals(listOf("Nombre", "Edad"), table.headers)
        assertEquals(2, table.size)
        assertEquals("41", table.rows[1][1])
    }

    @Test
    fun elCsvCompletaFilasCortasYArreglaNombresDeColumna() {
        val table = Csv.parse("Nombre,,nombre,a|b\nAna\n")
        assertEquals(listOf("Nombre", "Columna 2", "nombre 2", "ab"), table.headers)
        assertEquals(listOf("Ana", "", "", ""), table.rows[0])
        assertEquals(0, Csv.parse("").size)
    }

    @Test
    fun elCsvLimitaLosRegistrosYAvisa() {
        val big = "n\n" + (1..Csv.MaxRecords + 3).joinToString("\n") { "$it" }
        val table = Csv.parse(big)
        assertEquals(Csv.MaxRecords, table.size)
        assertTrue(table.truncated)
        assertTrue(!Csv.parse("n\n1\n").truncated)
    }

    @Test
    fun losCamposSeLeenConFormatoYValorPorOmision() {
        val fields = MergeFields.parse("Hola «Nombre:titulo», de «Empresa|su casa» y «Mal:raro» «sin cierre")
        assertEquals(listOf("Nombre", "Empresa"), fields.map { it.name })
        assertEquals(FieldCase.TITLE, fields[0].case)
        assertEquals("su casa", fields[1].fallback)
        assertEquals(emptyList(), MergeFields.parse("«» «  » nada"))
        // Con dos « seguidos, el campo es el segundo.
        assertEquals(listOf("B"), MergeFields.parse("«A «B»").map { it.name })
        assertEquals("«Código postal»", MergeFields.token("Código: postal|"))
    }

    @Test
    fun cambiarLasLetrasRespetaLasPartículasDelNombre() {
        assertEquals("Luis de la Rosa", FieldCase.TITLE.apply("LUIS DE LA ROSA"))
        assertEquals("LUIS", FieldCase.UPPER.apply("luis"))
        assertEquals("luis", FieldCase.LOWER.apply("LUIS"))
        assertEquals("Hola mundo", FieldCase.CAPITALIZE.apply("HOLA MUNDO"))
        assertEquals(FieldCase.UPPER, FieldCase.fromKeyword("Mayúsculas"))
        assertNull(FieldCase.fromKeyword("otra"))
    }

    @Test
    fun alCombinarSeConservaElFormatoDelCampo() {
        val template = documentOf(
            Paragraph(listOf(Run("Estimada ", com.amaranto.core.model.style.CharFormat()), Run("«Nombre:titulo»", BOLD), Run(":"))),
        )
        val filled = MailMerge.fill(template, data.record(1))
        val paragraph = filled.block(0) as Paragraph
        assertEquals("Estimada Luis de la Rosa:", paragraph.text)
        assertEquals(listOf("Estimada ", "Luis de la Rosa", ":"), paragraph.runs.map { it.text })
        assertEquals(true, paragraph.runs[1].format.bold)
    }

    @Test
    fun losCamposSinDatoUsanElValorPorOmisionYLosDesconocidosSeQuedan() {
        val template = document("«Empresa|particular» / «Ciudad» / «Pais» / «empresa:mayusculas»")
        assertEquals("particular / Morelia / «Pais» / ", MailMerge.fill(template, data.record(0)).plainText())
        assertEquals("Acme / Mérida, Yuc. / «Pais» / ACME", MailMerge.fill(template, data.record(1)).plainText())
    }

    @Test
    fun losCamposTambienSeSustituyenEnTablasEncabezadosYPies() {
        val cell = com.amaranto.core.model.block.TableCell(listOf(paragraph("Para «Nombre»")))
        val table = Table(listOf(3000), listOf(com.amaranto.core.model.block.TableRow(listOf(cell))))
        val base = documentOf(table)
        val withHeader = base.copy(
            sections = base.sections.map {
                it.copy(header = com.amaranto.core.model.page.HeaderFooter(listOf(paragraph("«Ciudad»"))))
            },
        )
        val filled = MailMerge.fill(withHeader, data.record(0))
        assertEquals("Para ana lópez", filled.plainText())
        assertEquals("Morelia", filled.sections[0].header!!.paragraphs[0].text)
        assertEquals(listOf("Nombre", "Ciudad"), MergeFields.names(withHeader))
    }

    @Test
    fun losDatosConSaltosDeLineaSePonenEnUnaSolaLinea() {
        val table = Csv.parse("dir\n\"Calle 1\nCol. Centro\"\n")
        assertEquals("Calle 1 Col. Centro", MailMerge.fill(document("«dir»"), table.record(0)).plainText())
    }

    @Test
    fun losCamposQueNoEstanEnLosDatosSeDetectan() {
        assertEquals(listOf("Pais"), MergeFields.missing(document("«Nombre» «Pais»"), data))
    }

    @Test
    fun lasCartasSonUnaCopiaPorRegistroSeparadaPorSaltoDePagina() {
        val result = MailMerge.create(document("Hola «Nombre»"), data, MergeJob.Letters())
        assertEquals(listOf("Hola ana lópez", "PageBreak", "Hola LUIS DE LA ROSA"), result.texts)
        val first = MailMerge.create(document("Hola «Nombre»"), data, MergeJob.Letters(listOf(1)))
        assertEquals(listOf("Hola LUIS DE LA ROSA"), first.texts)
    }

    @Test
    fun lasCartasNoRepitenMarcadoresNiComentarios() {
        val marked = Paragraph(
            listOf(Run("«Nombre»", annotations = com.amaranto.core.model.review.RunAnnotations(bookmark = "meta", commentIds = setOf(1)))),
        )
        val result = MailMerge.create(
            documentOf(marked).copy(comments = mapOf(1 to com.amaranto.core.model.review.Comment(1, "a", 0, "nota"))),
            data,
            MergeJob.Letters(),
        )
        assertTrue(result.comments.isEmpty())
        val runs = result.blocks.filterIsInstance<Paragraph>().flatMap { it.runs }
        assertTrue(runs.all { it.annotations.bookmark == null && it.annotations.commentIds.isEmpty() })
    }

    @Test
    fun losRegistrosSeEligenConUnaListaDeNumeros() {
        assertEquals(listOf(0, 1, 2, 3, 7), MailMerge.parseRecords("1-3, 4; 8", 10))
        assertEquals((0 until 4).toList(), MailMerge.parseRecords("  ", 4))
        assertEquals(listOf(0, 1), MailMerge.parseRecords("1,2,1", 5))
        assertNull(MailMerge.parseRecords("0", 5))
        assertNull(MailMerge.parseRecords("3-1", 5))
        assertNull(MailMerge.parseRecords("6", 5))
        assertNull(MailMerge.parseRecords("a", 5))
        assertNull(MailMerge.parseRecords("1-2-3", 5))
    }

    @Test
    fun sinRegistrosNoSeCreaNada() {
        assertFailsWith<IllegalArgumentException> { MailMerge.create(document("x"), data, MergeJob.Letters(emptyList())) }
        assertFailsWith<IllegalArgumentException> { MailMerge.create(document("x"), data, MergeJob.Letters(listOf(5))) }
    }

    @Test
    fun lasEtiquetasSeRepartenEnHojasConHuecosAlPrincipio() {
        val names = Csv.parse("n\n" + (1..7).joinToString("\n") { "e$it" })
        val layout = LabelLayout("test", 2, 2)
        val result = MailMerge.create(
            document("«n»"),
            names,
            MergeJob.LabelSheets(layout, PageSize.LETTER, skip = 1),
        )
        val blocks = result.sections.single().blocks
        // 1 hueco + 7 etiquetas = 8 celdas: dos hojas de 4.
        assertEquals(listOf("Table", "PageBreak", "Table"), blocks.map { it::class.simpleName })
        val firstPage = blocks[0] as Table
        assertEquals(3, firstPage.columnCount)
        val texts = firstPage.rows.map { row -> row.cells.map { cell -> (cell.blocks[0] as Paragraph).text } }
        assertEquals(listOf(listOf("", "", "e1"), listOf("e2", "", "e3")), texts)
        val second = blocks[2] as Table
        assertEquals(listOf("e4", "e5"), second.rows[0].cells.filterIndexed { i, _ -> i != 1 }.map { (it.blocks[0] as Paragraph).text })
        assertEquals("e6", (second.rows[1].cells[0].blocks[0] as Paragraph).text)
        assertEquals("e7", (second.rows[1].cells[2].blocks[0] as Paragraph).text)
    }

    @Test
    fun laHojaDeEtiquetasCabeExactamenteEnLaPagina() {
        val layout = Labels.Presets.first()
        val setup = com.amaranto.core.model.page.PageSetup(
            PageSize.A4,
            Orientation.PORTRAIT,
            com.amaranto.core.model.page.Margins(720, 720, 450, 450),
        )
        val names = Csv.parse("n\nx")
        val doc = MailMerge.create(document("«n»"), names, MergeJob.LabelSheets(layout, PageSize.A4))
        val table = doc.blocks.single() as Table
        assertTrue(table.columnWidths.sum() <= setup.contentWidth)
        assertTrue(table.rows[0].minHeight * layout.rows <= setup.contentHeight)
        assertEquals(setup.margins, doc.sections.single().pageSetup.margins)
    }

    @Test
    fun lasEtiquetasValidanLaCuadriculaYElHuecoInicial() {
        assertFailsWith<IllegalArgumentException> { LabelLayout("mal", 0, 3) }
        assertFailsWith<IllegalArgumentException> {
            MailMerge.create(document("«Nombre»"), data, MergeJob.LabelSheets(LabelLayout("t", 2, 2), PageSize.LETTER, skip = 4))
        }
    }

    @Test
    fun lasEtiquetasSoloLlevanTextoEImagenes() {
        val picture = Image("m1", 900, 900)
        val template = documentOf(picture, paragraph("«Nombre»"), com.amaranto.core.model.block.PageBreak)
        val doc = MailMerge.create(template, data, MergeJob.LabelSheets(LabelLayout("t", 1, 4), PageSize.LETTER, records = listOf(0)))
        val cell = (doc.blocks.single() as Table).rows[0].cells[0]
        assertEquals(listOf("Image", "Paragraph"), cell.blocks.map { it::class.simpleName })
        assertEquals(setOf("m1"), MailMerge.mediaIds(doc))
    }

    @Test
    fun cadaSobreLlevaElRemitenteYElDestinatarioHaciaElCentro() {
        val template = document("«Nombre:titulo»", "«Ciudad»", "")
        val doc = MailMerge.create(
            template,
            data,
            MergeJob.Envelopes(EnvelopeSize.DL, sender = "Mi Casa\nCalle 5\n"),
        )
        val setup = doc.sections.single().pageSetup
        assertEquals(Orientation.LANDSCAPE, setup.orientation)
        assertEquals(12472, setup.width)
        assertEquals(6236, setup.height)
        assertEquals(
            listOf("Mi Casa", "Calle 5", "Ana López", "Morelia", "PageBreak", "Mi Casa", "Calle 5", "Luis de la Rosa", "Mérida, Yuc."),
            doc.texts,
        )
        val sender = doc.block(0) as Paragraph
        assertEquals(20, sender.runs.single().format.fontSizeHalfPoints)
        assertNull(sender.properties.indentStart)
        val recipient = doc.block(2) as Paragraph
        assertEquals(setup.contentWidth * 4 / 10, recipient.properties.indentStart)
        assertEquals(setup.contentHeight * 3 / 10, recipient.properties.spaceBefore)
        assertNull((doc.block(3) as Paragraph).properties.spaceBefore)
    }

    @Test
    fun unSobreSinRemitenteSoloLlevaElDestinatario() {
        val doc = MailMerge.create(document("«Nombre»"), data, MergeJob.Envelopes(EnvelopeSize.C5, records = listOf(0)))
        assertEquals(listOf("ana lópez"), doc.texts)
        assertFailsWith<IllegalArgumentException> {
            MailMerge.create(document("", ""), data, MergeJob.Envelopes(EnvelopeSize.C5))
        }
    }

    @Test
    fun cadaSobreTieneUnTamañoVerticalMenorQueHorizontal() {
        assertTrue(EnvelopeSize.entries.all { it.short < it.long })
        assertTrue(doc().blocks.none { it is PageBreak })
    }

    private fun doc() = document("x")
}
