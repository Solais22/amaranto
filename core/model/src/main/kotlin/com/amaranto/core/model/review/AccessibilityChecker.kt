package com.amaranto.core.model.review

import com.amaranto.core.model.Document
import com.amaranto.core.model.Outline
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.VerticalMerge
import com.amaranto.core.model.position.CellAddress
import com.amaranto.core.model.position.DocPosition
import kotlin.math.pow

/** Qué tan grave es un problema de accesibilidad. */
enum class AccessibilitySeverity { ERROR, WARNING, TIP }

/** Los tipos de problema que busca [AccessibilityChecker]. */
enum class AccessibilityRule { IMAGE_WITHOUT_ALT, TABLE_WITHOUT_HEADER, HEADING_ORDER, NO_HEADINGS, EMPTY_SPACING, LOW_CONTRAST, VAGUE_LINK, MERGED_CELLS, SMALL_TEXT }

/** Un problema: qué regla falló, cuánto importa, dónde está y cómo se explica y se arregla. */
data class AccessibilityIssue(
    val rule: AccessibilityRule,
    val severity: AccessibilitySeverity,
    val position: DocPosition,
    val message: String,
    val fix: String,
)

/**
 * Revisa que el documento se pueda leer con lector de pantalla y con poca vista. Todas las
 * reglas son propias y están escritas para el español; no se toca el documento.
 */
object AccessibilityChecker {

    /** Contraste mínimo (WCAG AA) para texto normal y para texto grande. */
    const val MinContrast = 4.5
    const val MinLargeContrast = 3.0

    /** Letra por debajo de este tamaño (en medios puntos) se avisa como pequeña. */
    const val SmallHalfPoints = 18

    /** Un texto de enlace que no dice a dónde lleva. */
    private val VagueLinks = setOf(
        "aquí", "aqui", "clic aquí", "clic aqui", "haz clic aquí", "haz clic aqui", "pulsa aquí", "pulsa aqui",
        "click aquí", "click aqui", "ver más", "ver mas", "leer más", "leer mas", "más", "mas", "enlace", "link", "este enlace",
    )

    fun check(document: Document): List<AccessibilityIssue> {
        val issues = ArrayList<AccessibilityIssue>()
        var index = 0
        var emptyRun = 0
        var emptyStart = 0
        for (section in document.sections) {
            val page = section.pageSetup.color ?: WHITE
            for (block in section.blocks) {
                // Varios párrafos vacíos seguidos se usan como espacio: un lector los lee uno a uno.
                val empty = block is Paragraph && block.text.isBlank() && block.runs.none { it.field != null }
                if (empty) {
                    if (emptyRun == 0) emptyStart = index
                    emptyRun++
                    if (emptyRun == EmptyLimit) {
                        issues.add(
                            AccessibilityIssue(
                                AccessibilityRule.EMPTY_SPACING, AccessibilitySeverity.TIP, DocPosition(emptyStart, 0),
                                "Hay varios párrafos vacíos seguidos.",
                                "Usa el espaciado de párrafo en lugar de líneas vacías.",
                            ),
                        )
                    }
                } else {
                    emptyRun = 0
                }
                checkBlock(document, block, DocPosition(index, 0), page, issues, inCell = false)
                index++
            }
        }
        checkHeadings(document, issues)
        return issues.sortedWith(compareBy({ it.severity }, { it.position.blockIndex }))
    }

    private fun checkBlock(
        document: Document,
        block: Block,
        position: DocPosition,
        page: Int,
        issues: MutableList<AccessibilityIssue>,
        inCell: Boolean,
    ) {
        when (block) {
            is Image -> if (block.altText.isBlank()) {
                issues.add(
                    AccessibilityIssue(
                        AccessibilityRule.IMAGE_WITHOUT_ALT, AccessibilitySeverity.ERROR, position,
                        "Una imagen no tiene texto alternativo.",
                        "Selecciona la imagen y escribe una descripción corta en «Texto alternativo».",
                    ),
                )
            }
            is Paragraph -> checkParagraph(document, block, position, page, issues)
            is Table -> checkTable(document, block, position, page, issues, inCell)
            else -> Unit
        }
    }

    private fun checkTable(
        document: Document,
        table: Table,
        position: DocPosition,
        page: Int,
        issues: MutableList<AccessibilityIssue>,
        inCell: Boolean,
    ) {
        if (table.rows.size > 1 && table.rows.none { it.isHeader }) {
            issues.add(
                AccessibilityIssue(
                    AccessibilityRule.TABLE_WITHOUT_HEADER, AccessibilitySeverity.ERROR, position,
                    "Una tabla no tiene fila de encabezado.",
                    "Activa «Encabezado» en la pestaña Tabla para que un lector sepa qué es cada columna.",
                ),
            )
        }
        if (table.rows.any { row -> row.cells.any { it.gridSpan > 1 || it.verticalMerge != VerticalMerge.NONE } }) {
            issues.add(
                AccessibilityIssue(
                    AccessibilityRule.MERGED_CELLS, AccessibilitySeverity.TIP, position,
                    "Una tabla tiene celdas combinadas.",
                    "Las celdas combinadas se leen peor; si puedes, divídelas.",
                ),
            )
        }
        if (inCell) return
        table.rows.forEachIndexed { r, row ->
            row.cells.forEachIndexed { c, cell ->
                cell.blocks.forEachIndexed { b, inner ->
                    val at = DocPosition(position.blockIndex, 0, CellAddress(r, c, b))
                    checkBlock(document, inner, at, page, issues, inCell = true)
                }
            }
        }
    }

    private fun checkParagraph(
        document: Document,
        paragraph: Paragraph,
        position: DocPosition,
        page: Int,
        issues: MutableList<AccessibilityIssue>,
    ) {
        var contrastReported = false
        var smallReported = false
        var linkReported = false
        for (run in paragraph.runs) {
            if (run.text.isBlank() || run.field != null) continue
            val format = document.styles.resolveCharFormat(run.format, run.styleId, paragraph.styleId)
            val half = format.fontSizeHalfPoints ?: 0
            if (!smallReported && half in 1 until SmallHalfPoints) {
                smallReported = true
                issues.add(
                    AccessibilityIssue(
                        AccessibilityRule.SMALL_TEXT, AccessibilitySeverity.TIP, position,
                        "Hay texto de menos de 9 pt.",
                        "Usa 11 pt o más en el texto del cuerpo.",
                    ),
                )
            }
            val color = format.color
            if (!contrastReported && color != null) {
                val background = format.highlight ?: page
                val large = half >= LargeHalfPoints || (format.bold == true && half >= LargeBoldHalfPoints)
                val ratio = contrast(color, background)
                if (ratio < (if (large) MinLargeContrast else MinContrast)) {
                    contrastReported = true
                    issues.add(
                        AccessibilityIssue(
                            AccessibilityRule.LOW_CONTRAST, AccessibilitySeverity.WARNING, position,
                            "Hay texto con poco contraste (%.1f a 1).".format(ratio),
                            "Elige un color de letra más oscuro, o más claro sobre fondo oscuro.",
                        ),
                    )
                }
            }
            val link = run.annotations.link
            if (!linkReported && link != null) {
                val label = run.text.trim().lowercase().trimEnd('.', ':')
                if (label in VagueLinks || label.startsWith("http://") || label.startsWith("https://") || label.startsWith("www.")) {
                    linkReported = true
                    issues.add(
                        AccessibilityIssue(
                            AccessibilityRule.VAGUE_LINK, AccessibilitySeverity.WARNING, position,
                            "Un enlace no dice a dónde lleva: «${run.text.trim().take(MaxQuote)}».",
                            "Escribe como texto del enlace el nombre de la página o lo que se encuentra allí.",
                        ),
                    )
                }
            }
        }
    }

    private fun checkHeadings(document: Document, issues: MutableList<AccessibilityIssue>) {
        val headings = Outline.of(document)
        if (headings.isEmpty()) {
            val words = document.blocks.filterIsInstance<Paragraph>().sumOf { p ->
                p.text.split(Regex("\\s+")).count { it.isNotEmpty() }
            }
            if (words >= LongDocumentWords) {
                issues.add(
                    AccessibilityIssue(
                        AccessibilityRule.NO_HEADINGS, AccessibilitySeverity.WARNING, DocPosition(0, 0),
                        "El documento es largo y no tiene títulos.",
                        "Marca los títulos con un estilo de título para poder moverse por el documento.",
                    ),
                )
            }
            return
        }
        var previous = -1
        for (heading in headings) {
            val jump = heading.level - previous
            if (jump > 1) {
                val what = if (previous < 0) "El primer título no es de nivel 1" else "Se salta de un título de nivel ${previous + 1} a uno de nivel ${heading.level + 1}"
                issues.add(
                    AccessibilityIssue(
                        AccessibilityRule.HEADING_ORDER, AccessibilitySeverity.WARNING, heading.position,
                        "$what: «${heading.text.take(MaxQuote)}».",
                        "Los títulos deben bajar de uno en uno: Título 1, Título 2, Título 3…",
                    ),
                )
            }
            previous = heading.level
        }
    }

    /** Relación de contraste WCAG entre dos colores ARGB, de 1 a 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val v = ((argb shr shift) and 0xFF) / 255.0
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val EmptyLimit = 3
    private const val LongDocumentWords = 300
    private const val LargeHalfPoints = 36
    private const val LargeBoldHalfPoints = 28
    private const val MaxQuote = 40
}
