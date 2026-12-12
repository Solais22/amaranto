package com.amaranto.core.designsystem.tokens

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp

/** Clase de ancho de la ventana actual, para adaptar el diseño a móvil, tableta y pantalla ancha. */
enum class WidthClass { PHONE, TABLET, WIDE }

/** Clase de ancho de la ventana, según los umbrales de [GlassTokens.Size]. */
@Composable
fun currentWidthClass(): WidthClass {
    val width = LocalConfiguration.current.screenWidthDp
    return when {
        width >= GlassTokens.Size.WideWidth.value -> WidthClass.WIDE
        width >= GlassTokens.Size.TabletWidth.value -> WidthClass.TABLET
        else -> WidthClass.PHONE
    }
}

/** Ancho máximo del contenido y de las barras: más generoso en una tableta. */
@Composable
fun contentMaxWidth(): Dp =
    if (currentWidthClass() == WidthClass.PHONE) GlassTokens.Size.MaxContentWidth else GlassTokens.Size.TabletContentWidth
