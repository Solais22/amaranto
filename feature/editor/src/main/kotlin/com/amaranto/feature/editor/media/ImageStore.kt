package com.amaranto.feature.editor.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** Tamaño de una imagen en píxeles. */
data class PixelSize(val width: Int, val height: Int)

/**
 * Las imágenes del documento abierto. Solo se decodifican las que se ven: [bitmap] devuelve lo que
 * ya está listo y, si falta, pide leerla y decodificarla fuera del hilo principal; al terminar
 * cambia [version], que el dibujo consulta para repintarse. Lo decodificado ocupa como mucho
 * [budget] bytes: al pasarse se sueltan las que hace más tiempo que no se dibujan y se vuelven a
 * leer del documento cuando hagan falta.
 */
class ImageStore(
    private val scope: CoroutineScope,
    private val budget: Long = MemoryBudget,
    /** Lee los bytes originales de una imagen del documento; null si no existe. */
    private val loader: suspend (String) -> ByteArray?,
) {
    /** El orden de la lista es el de uso: la última en dibujarse va al final. */
    private val cache = LinkedHashMap<String, Bitmap>(16, 0.75f, true)
    private val failed = HashSet<String>()
    private val loading = HashSet<String>()
    private var used = 0L

    /** Sube cada vez que llega una imagen nueva; leerlo al dibujar hace que se repinte. */
    var version by mutableIntStateOf(0)
        private set

    /** La imagen lista para dibujar, o null si aún no está (se pide en segundo plano) o no se pudo. */
    fun bitmap(mediaId: String): Bitmap? {
        // Se lee siempre para que el dibujo quede suscrito a los cambios.
        @Suppress("UNUSED_EXPRESSION")
        version
        synchronized(this) {
            cache[mediaId]?.let { return it }
            if (mediaId in failed || !loading.add(mediaId)) return null
        }
        scope.launch(Dispatchers.Default) {
            val decoded = try {
                loader(mediaId)?.let(::decode)
            } catch (_: IOException) {
                null
            }
            synchronized(this@ImageStore) {
                loading.remove(mediaId)
                if (decoded == null) failed += mediaId else store(mediaId, decoded)
            }
            version++
        }
        return null
    }

    /** Como [bitmap] pero esperando a tenerla; solo para hilos de fondo, como el de exportar. */
    fun bitmapBlocking(mediaId: String): Bitmap? {
        synchronized(this) {
            cache[mediaId]?.let { return it }
            if (mediaId in failed) return null
        }
        val decoded = try {
            runBlocking { loader(mediaId) }?.let(::decode)
        } catch (_: IOException) {
            null
        }
        synchronized(this) {
            if (decoded == null) failed += mediaId else store(mediaId, decoded)
        }
        return decoded
    }

    /** Decodifica [bytes] y la guarda con el nombre [mediaId]; false si no es una imagen. */
    fun put(mediaId: String, bytes: ByteArray): Boolean {
        val decoded = decode(bytes) ?: return false
        synchronized(this) {
            failed -= mediaId
            store(mediaId, decoded)
        }
        version++
        return true
    }

    /** Guarda [bitmap] y suelta las más antiguas si se pasa del tope; siempre se queda la nueva. */
    private fun store(mediaId: String, bitmap: Bitmap) {
        cache.put(mediaId, bitmap)?.let { used -= it.byteCount }
        used += bitmap.byteCount
        val iterator = cache.entries.iterator()
        while (used > budget && cache.size > 1 && iterator.hasNext()) {
            val oldest = iterator.next()
            if (oldest.key == mediaId) continue
            used -= oldest.value.byteCount
            iterator.remove()
        }
    }

    companion object {
        /** Memoria máxima de imágenes decodificadas: 64 MB, unas cuatro de 2048 píxeles. */
        const val MemoryBudget = 64L * 1024 * 1024

        /** Lado mayor con el que se guarda cada imagen en memoria: de sobra para una hoja. */
        const val MaxSide = 2048

        /** Lo que mide la imagen en píxeles, sin decodificarla; null si no es una imagen. */
        fun measure(bytes: ByteArray): PixelSize? {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            return PixelSize(options.outWidth, options.outHeight)
        }

        fun decode(bytes: ByteArray): Bitmap? {
            val size = measure(bytes) ?: return null
            var sample = 1
            while (maxOf(size.width, size.height) / (sample * 2) >= MaxSide) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            return try {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            } catch (_: OutOfMemoryError) {
                null
            }
        }
    }
}
