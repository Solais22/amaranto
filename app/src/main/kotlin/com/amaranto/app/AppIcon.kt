package com.amaranto.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import com.amaranto.data.preferences.AccentChoice

/**
 * Elige qué icono de Amaranto está activo en el lanzador: uno por color de acento y por modo (claro u
 * oscuro), cada uno un alias de MainActivity en el manifiesto. Solo uno queda habilitado a la vez.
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

    /** Nombre del alias del manifiesto: IconoPink para el claro, IconoPinkOscuro para el oscuro. */
    internal fun aliasName(accent: AccentChoice, dark: Boolean): String =
        "com.amaranto.app.Icono${accent.name}${if (dark) "Oscuro" else ""}"

    /**
     * Activa el icono de [accent] en el modo [dark] y desactiva los demás. Primero se enciende el nuevo y
     * después se apagan los viejos: así el lanzador nunca se queda sin icono de Amaranto, y el acceso
     * directo de la pantalla de inicio pasa al icono nuevo en vez de desaparecer.
     */
    fun apply(context: Context, accent: AccentChoice, dark: Boolean) {
        val manager = context.packageManager
        val wanted = aliasName(accent, dark)
        val others = mutableListOf<ComponentName>()
        AccentChoice.entries.forEach { choice ->
            listOf(false, true).forEach { isDark ->
                val name = aliasName(choice, isDark)
                val component = ComponentName(context, name)
                if (name == wanted) {
                    // Se escribe el estado explícito aunque ya parezca activo: algunos lanzadores
                    // (MIUI, HyperOS) solo refrescan el icono cuando reciben la orden.
                    if (manager.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                        manager.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP,
                        )
                    }
                } else {
                    others += component
                }
            }
        }
        others.forEach { component ->
            // «Por defecto» vale lo que diga el manifiesto: solo el violeta claro nace activo.
            val isOn = when (manager.getComponentEnabledSetting(component)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> component.className == aliasName(AccentChoice.Violet, false)
            }
            if (isOn) {
                manager.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    private const val MinSaturation = 0.12f
}
