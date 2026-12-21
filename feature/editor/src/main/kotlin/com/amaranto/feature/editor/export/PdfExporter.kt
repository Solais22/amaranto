package com.amaranto.feature.editor.export

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.layout.BreakFragment
import com.amaranto.core.layout.CellFragment
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.ImageFragment
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.core.layout.PageLayout
import com.amaranto.core.layout.TextFragment
import com.amaranto.core.model.block.Border
import com.amaranto.core.model.block.BorderStyle
import com.amaranto.feature.editor.media.ImageStore
import com.amaranto.feature.editor.media.drawImageFragment
import com.amaranto.feature.editor.text.AndroidMeasuredParagraph
import androidx.compose.ui.graphics.toArgb
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Convierte la paginación en un archivo PDF. Dibuja con las mismas medidas que la pantalla,
 * así que cada página queda igual que se ve; el texto sigue siendo texto en el PDF.
 */
object PdfExporter {
    private const val EighthsPerPoint = 8f
    private const val White = 0xFFFFFFFF.toInt()

    /** Escribe [layout] en [out]; devuelve el número de páginas. No cierra [out]. */
    fun write(layout: DocumentLayout, images: ImageStore, out: OutputStream, grid: PaperGrid? = null): Int {
        val pdf = PdfDocument()
        try {
            layout.pages.forEachIndexed { index, page ->
                val width = (page.width / LayoutUnits.PerPoint).roundToInt().coerceAtLeast(1)
                val height = (page.height / LayoutUnits.PerPoint).roundToInt().coerceAtLeast(1)
                val sheet = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, index + 1).create())
                // Las medidas de la maquetación se llevan a puntos.
                sheet.canvas.scale(width / page.width, height / page.height)
                drawPage(sheet.canvas, page, images, grid)
                pdf.finishPage(sheet)
            }
            pdf.writeTo(out)
            return layout.pages.size
        } finally {
            pdf.close()
        }
    }

    /** Dibuja una página en unidades de maquetación; la usan el PDF y las imágenes. */
    internal fun drawPage(canvas: Canvas, page: PageLayout, images: ImageStore, grid: PaperGrid? = null) {
        val fill = Paint().apply { style = Paint.Style.FILL }
        fill.color = page.setup.color ?: White
        canvas.drawRect(0f, 0f, page.width, page.height, fill)
        PaperPattern.draw(canvas, page.setup, page.width, page.height)
        if (grid != null) PaperGrid.draw(canvas, page, grid)
        for (fragment in page.fragments) {
            when (fragment) {
                is CellFragment -> drawCell(canvas, fragment)
                is TextFragment -> drawText(canvas, fragment)
                is ImageFragment -> {
                    // Una figura se dibuja en vectores y no necesita su imagen.
                    val bitmap = if (fragment.image.shape != null) null else images.bitmapBlocking(fragment.image.mediaId)
                    if (bitmap != null || fragment.image.shape != null) canvas.drawImageFragment(fragment, bitmap) else drawImagePlaceholder(canvas, fragment)
                }
                // La marca de salto de página solo sirve para editar.
                is BreakFragment -> Unit
            }
        }
    }

    private fun drawText(canvas: Canvas, fragment: TextFragment) {
        val measured = fragment.measured as? AndroidMeasuredParagraph ?: return
        canvas.save()
        canvas.translate(fragment.x, fragment.paragraphTop)
        measured.draw(canvas, fragment.firstLine, fragment.lastLine)
        canvas.restore()
    }

    private fun drawCell(canvas: Canvas, cell: CellFragment) {
        if (cell.corners.isRound) {
            com.amaranto.feature.editor.media.RoundedCell.draw(canvas, cell, GlassTokens.Colors.PaperInk.toArgb())
            return
        }
        val bounds = cell.bounds
        cell.shading?.let {
            val fill = Paint().apply { style = Paint.Style.FILL; color = it }
            canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, fill)
        }
        cell.top?.let { drawBorder(canvas, it, bounds.left, bounds.top, bounds.right, bounds.top) }
        cell.bottom?.let { drawBorder(canvas, it, bounds.left, bounds.bottom, bounds.right, bounds.bottom) }
        drawBorder(canvas, cell.start, bounds.left, bounds.top, bounds.left, bounds.bottom)
        drawBorder(canvas, cell.end, bounds.right, bounds.top, bounds.right, bounds.bottom)
    }

    private fun drawBorder(canvas: Canvas, border: Border, x1: Float, y1: Float, x2: Float, y2: Float) {
        if (border.style == BorderStyle.NONE) return
        val dash = LayoutUnits.PerPoint * 3f
        val line = Paint().apply {
            style = Paint.Style.STROKE
            color = border.color ?: GlassTokens.Colors.PaperInk.toArgb()
            strokeWidth = border.widthEighthPoints * LayoutUnits.PerPoint / EighthsPerPoint
            if (border.style == BorderStyle.DASHED) pathEffect = DashPathEffect(floatArrayOf(dash, dash), 0f)
        }
        canvas.drawLine(x1, y1, x2, y2, line)
    }

    /** Si la imagen no se puede leer, se deja su recuadro para que el acomodo se vea. */
    private fun drawImagePlaceholder(canvas: Canvas, image: ImageFragment) {
        val bounds = image.bounds
        val outline = Paint().apply {
            style = Paint.Style.STROKE
            color = 0xFF9E9E9E.toInt()
            strokeWidth = LayoutUnits.PerPoint.toFloat()
        }
        canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, outline)
    }
}
