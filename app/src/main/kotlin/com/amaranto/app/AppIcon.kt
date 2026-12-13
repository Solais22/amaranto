package com.amaranto.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import com.amaranto.data.preferences.AccentChoice

/**
 * Elige qué icono de Amaranto está activo en el lanzador: uno por color de acento, cada uno
 * un alias de MainActivity en el manifiesto. Solo uno queda habilitado a la vez.
 */
object AppIcon {

    /** Matiz (0..360) de cada acento, el de GlassAccent, para elegir el más cercano a un color dinámico. */
    private val Hues: Map<AccentChoice, Float> = mapOf(
        AccentChoice.Red to 0f,
        AccentChoice.Orange to 36f,
        AccentChoice.Green to 140f,
        AccentChoice.Sky to 195f,
        AccentChoice.Violet to 247f,
        AccentChoice.Purple to 285f,
        AccentChoice.Pink to 340f,
    )

    /** El acento cuyo matiz queda más cerca del color [argb] (por ejemplo el dinámico del sistema). */
    fun nearest(argb: Int): AccentChoice {
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        // Un color casi gris no tiene matiz fiable: se queda con el violeta de siempre.
        if (hsv[1] < MinSaturation) return AccentChoice.Violet
        return Hues.minBy { (_, hue) ->
            val distance = kotlin.math.abs(hue - hsv[0])
            minOf(distance, 360f - distance)
        }.key
    }

    /** Activa el icono de [accent] y desactiva los demás; no toca nada si ya estaba. */
    fun apply(context: Context, accent: AccentChoice) {
        val manager = context.packageManager
        AccentChoice.entries.forEach { choice ->
            val component = ComponentName(context, "com.amaranto.app.Icono${choice.name}")
            val wanted = if (choice == accent) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            val now = manager.getComponentEnabledSetting(component)
            // «Por defecto» vale lo que diga el manifiesto: solo el violeta nace activo.
            val isOn = when (now) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> choice == AccentChoice.Violet
            }
            if (isOn != (choice == accent)) manager.setComponentEnabledSetting(component, wanted, PackageManager.DONT_KILL_APP)
        }
    }

    private const val MinSaturation = 0.12f
}
