package com.amaranto.core.designsystem.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.amaranto.core.designsystem.theme.GlassPalette
import com.amaranto.core.designsystem.theme.LocalGlassPalette

/** Guarda la última paleta vista por un componente. */
private class LastPalette(var value: GlassPalette)

/**
 * Los colores que cambian por seleccionar algo (pestaña, chip, interruptor) se animan con [spec];
 * los que cambian porque se cambió el tema o el acento saltan al instante. Así toda la pantalla
 * cambia de color a la vez, sin mezclas a medias entre componentes.
 */
@Composable
fun <T> themeSnapSpec(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> {
    val palette = LocalGlassPalette.current
    val last = remember { LastPalette(palette) }
    val changed = last.value !== palette
    last.value = palette
    return if (changed) snap() else spec
}
