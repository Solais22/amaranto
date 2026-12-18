package com.amaranto.feature.editor.export

import android.graphics.Bitmap
import android.graphics.Canvas
import com.amaranto.core.layout.DocumentLayout
import com.amaranto.core.layout.LayoutUnits
import com.amaranto.feature.editor.media.ImageStore
import java.io.IOException
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

/**
 * Convierte páginas de la paginación en imágenes PNG. Usa el mismo dibujo que el PDF, así
 * que cada imagen queda igual que la página que se ve.
 */
object PageImageExporter {
    /** Resolución de las imágenes: puntos de pantalla por punto tipográfico (150 ppp). */
    private const val Scale = 150f / 72f

    /** Lado máximo permitido, para no agotar la memoria con páginas enormes. */
    private const val MaxSide = 4096

    /** Escribe la página [pageIndex] de [layout] como PNG en [out]; devuelve false si no existe. */
    fun writePage(layout: DocumentLayout, pageIndex: Int, images: ImageStore, out: OutputStream, grid: PaperGrid? = null): Boolean {
        if (pageIndex !in layout.pages.indices) return false
        val bitmap = render(layout, pageIndex, images, grid)
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw IOException("No se pudo crear la imagen")
        } finally {
            bitmap.recycle()
        }
        return true
    }

    /** Escribe todas las páginas como PNG numerados dentro de un ZIP; devuelve cuántas. */
    fun writeAll(layout: DocumentLayout, images: ImageStore, out: OutputStream, grid: PaperGrid? = null): Int {
        val zip = ZipOutputStream(out)
        val digits = layout.pages.size.toString().length.coerceAtLeast(2)
        layout.pages.indices.forEach { index ->
            zip.putNextEntry(ZipEntry("pagina-" + (index + 1).toString().padStart(digits, '0') + ".png"))
            // Bitmap.compress no cierra el flujo, así que el ZIP sigue abierto entre páginas.
            val bitmap = render(layout, index, images, grid)
            try {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, zip)) throw IOException("No se pudo crear la imagen")
            } finally {
                bitmap.recycle()
            }
            zip.closeEntry()
        }
        zip.finish()
        return layout.pages.size
    }

    private fun render(layout: DocumentLayout, pageIndex: Int, images: ImageStore, grid: PaperGrid?): Bitmap {
        val page = layout.pages[pageIndex]
        val points = Scale / LayoutUnits.PerPoint
        var factor = points
        val longest = maxOf(page.width, page.height) * factor
        if (longest > MaxSide) factor *= MaxSide / longest
        val width = (page.width * factor).roundToInt().coerceAtLeast(1)
        val height = (page.height * factor).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(width / page.width, height / page.height)
        PdfExporter.drawPage(canvas, page, images, grid)
        return bitmap
    }
}
