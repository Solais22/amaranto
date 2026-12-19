package com.amaranto.core.model.merge

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.PageBreak
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.merge.MailMerge.withoutAnchors
import com.amaranto.core.model.page.Margins
import com.amaranto.core.model.page.Orientation
import com.amaranto.core.model.page.PageSetup
import com.amaranto.core.model.page.PageSize
import com.amaranto.core.model.page.Section
import com.amaranto.core.model.style.CharFormat
import com.amaranto.core.model.style.ParagraphProperties

/** Sobres comunes. [short] y [long] son los lados en twips; el sobre se imprime acostado. */
enum class EnvelopeSize(val label: String, val short: Int, val long: Int) {
    DL("DL (110 × 220 mm)", 6236, 12472),
    C5("C5 (162 × 229 mm)", 9185, 12983),
    C6("C6 (114 × 162 mm)", 6463, 9185),
    NUMBER_10("N.º 10 (105 × 241 mm)", 5940, 13680),
}

/** Sobres: el remitente arriba a la izquierda y el destinatario hacia el centro, un sobre por registro. */
object Envelopes {
    private const val Margin = 720
    private const val SenderHalfPoints = 20

    fun setup(size: EnvelopeSize): PageSetup =
        PageSetup(PageSize(size.short, size.long), Orientation.LANDSCAPE, Margins(Margin, Margin, Margin, Margin))

    /**
     * El destinatario es el texto del documento [template] (con sus campos) y el remitente las líneas
     * de [sender]. Se crea una página por registro de [chosen].
     */
    fun build(
        template: Document,
        table: DataTable,
        chosen: List<Int>,
        size: EnvelopeSize,
        sender: String,
    ): Document {
        val page = setup(size)
        val recipient = template.blocks.filterIsInstance<Paragraph>().dropLastWhile { it.text.isBlank() }
        require(recipient.isNotEmpty()) { "El documento no tiene el texto del destinatario" }
        val senderLines = sender.lines().map { it.trim() }.dropLastWhile { it.isEmpty() }
        val indent = page.contentWidth * 4 / 10
        val top = page.contentHeight * 3 / 10

        val blocks = ArrayList<Block>()
        chosen.forEachIndexed { turn, index ->
            val record = table.record(index)
            val envelope = template.copy(sections = listOf(Section(
                senderLines.map { Paragraph(listOf(Run(it, CharFormat(fontSizeHalfPoints = SenderHalfPoints)))) } + recipient,
            ))).let { MailMerge.fill(it, record) }.withoutAnchors()
            val paragraphs = envelope.blocks.filterIsInstance<Paragraph>()
            val lines = senderLines.size
            paragraphs.forEachIndexed { n, paragraph ->
                val isRecipient = n >= lines
                blocks.add(
                    when {
                        !isRecipient -> paragraph
                        else -> paragraph.copy(
                            properties = paragraph.properties.withIndent(indent, if (n == lines) top else null),
                        )
                    },
                )
            }
            if (turn < chosen.lastIndex) blocks.add(PageBreak)
        }
        return template.copy(sections = listOf(Section(blocks, page)), comments = emptyMap())
    }

    private fun ParagraphProperties.withIndent(indent: Int, before: Int?): ParagraphProperties =
        copy(indentStart = indent, spaceBefore = before ?: spaceBefore)
}
