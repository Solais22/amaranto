package com.amaranto.data.documents

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SaveStatus { SAVED, SAVING, UNSAVED }

/**
 * Autoguardado: tras un cambio espera [delayMillis] y escribe lo último que haya. Escribiendo
 * sin parar, guarda cada [delayMillis]. Se usa desde un solo hilo, el de [scope].
 */
class AutoSaver<T : Any>(
    private val scope: CoroutineScope,
    private val delayMillis: Long,
    private val write: suspend (T) -> Unit,
) {
    private val mutex = Mutex()
    private var pending: T? = null
    private var timer: Job? = null

    /** Con false el guardado es manual: los cambios esperan a [flush] o se tiran con [discard]. */
    @Volatile
    var automatic: Boolean = true

    private val mutableStatus = MutableStateFlow(SaveStatus.SAVED)
    val status: StateFlow<SaveStatus> = mutableStatus.asStateFlow()

    /** Hay algo nuevo que guardar. */
    fun changed(value: T) {
        pending = value
        if (mutableStatus.value != SaveStatus.SAVING) mutableStatus.value = SaveStatus.UNSAVED
        if (automatic) schedule()
    }

    /** Tira lo que estaba pendiente: lo ya escrito se queda como está. */
    fun discard() {
        timer?.cancel()
        timer = null
        pending = null
        if (mutableStatus.value != SaveStatus.SAVING) mutableStatus.value = SaveStatus.SAVED
    }

    /** Guarda ya, sin esperar: al salir del documento o al pasar la app a segundo plano. */
    fun flush(): Job {
        timer?.cancel()
        timer = null
        return scope.launch { writePending() }
    }

    private fun schedule() {
        if (timer != null) return
        timer = scope.launch {
            delay(delayMillis)
            timer = null
            // En otra corrutina: cancelar la espera nunca corta una escritura a medias.
            scope.launch { writePending() }
        }
    }

    private suspend fun writePending() = mutex.withLock {
        val value = pending ?: return@withLock
        mutableStatus.value = SaveStatus.SAVING
        val saved = try {
            write(value)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Sin sitio o sin permiso: queda pendiente y se reintenta.
            false
        }
        if (saved && pending === value) {
            pending = null
            mutableStatus.value = SaveStatus.SAVED
        } else {
            mutableStatus.value = SaveStatus.UNSAVED
            if (automatic) schedule()
        }
    }
}
