package com.amaranto.feature.editor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amaranto.core.model.merge.DataTable

/** Lo que se ve y se elige en la ventana de combinar correspondencia. Dura lo que dura el editor abierto. */
@Stable
class MergeUiState {
    /** Los datos cargados; null mientras no se haya elegido un archivo. */
    var table by mutableStateOf<DataTable?>(null)
        private set

    /** Nombre del archivo de datos. */
    var source by mutableStateOf("")
        private set

    /** Registro que se ve en la vista previa (desde 0). */
    var preview by mutableIntStateOf(0)

    /** Registros que se combinan, como «1-5, 8»; vacío son todos. */
    val records = TextFieldState()

    /** Remitente de los sobres, una línea por renglón. */
    val sender = TextFieldState()

    /** Etiquetas que se dejan en blanco al principio de la primera hoja. */
    val skip = TextFieldState()

    /** Distribución de etiquetas elegida (posición en la lista de modelos). */
    var label by mutableIntStateOf(0)

    /** Papel de las etiquetas: Carta o A4. */
    var a4 by mutableStateOf(false)

    /** Tamaño de sobre elegido (posición en la lista de tamaños). */
    var envelope by mutableIntStateOf(0)

    fun load(name: String, data: DataTable) {
        source = name
        table = data
        preview = 0
    }
}
