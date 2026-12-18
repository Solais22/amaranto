package com.amaranto.feature.editor.media

import android.graphics.Bitmap
import android.graphics.Color
import com.amaranto.core.engine.insert.PageDetector
import com.amaranto.core.model.block.Crop

/** Busca la hoja de una foto: reduce la imagen y le pasa la luminosidad al detector. */
object PageFinder {
    fun crop(bitmap: Bitmap): Crop? {
        val longest = maxOf(bitmap.width, bitmap.height)
        val scale = PageDetector.WorkSize.toFloat() / longest
        val width = maxOf(8, (bitmap.width * scale).toInt())
        val height = maxOf(8, (bitmap.height * scale).toInt())
        val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        if (small !== bitmap) small.recycle()
        val lum = IntArray(pixels.size) { i ->
            val p = pixels[i]
            (Color.red(p) * 3 + Color.green(p) * 6 + Color.blue(p)) / 10
        }
        return PageDetector.find(lum, width, height)
    }
}
