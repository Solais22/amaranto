package com.amaranto.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.app.update.UpdateViewModel
import com.amaranto.app.word.WordViewModel
import com.amaranto.core.designsystem.theme.AmarantoTheme
import com.amaranto.core.designsystem.theme.isDarkTheme
import com.amaranto.core.ui.toGlassSettings
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()
    private val word: WordViewModel by viewModels()
    private val update: UpdateViewModel by viewModels()

    /**
     * Icono del lanzador que toca según el acento y el modo claro u oscuro. Cambiar el alias con la app abierta hace que
     * algunos lanzadores (MIUI, HyperOS) se refresquen y la app se congele o se reinicie unos
     * segundos, así que el cambio espera a que la app pase a segundo plano.
     */
    private var pendingIcon: Pair<com.amaranto.data.preferences.AccentChoice, Boolean>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Al recrearse la pantalla, el archivo ya se había abierto.
        if (savedInstanceState == null) openFileFrom(intent)
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val state = uiState ?: return@setContent
            val settings = state.appearance.toGlassSettings()

            // Los iconos de las barras del sistema siguen al tema de la app, no al del sistema.
            // En Glass el fondo es de color intenso (también en modo claro): iconos claros.
            val dark = isDarkTheme(settings.themeMode)
            val lightIcons = dark || settings.style == com.amaranto.core.designsystem.theme.GlassStyle.Glass
            LaunchedEffect(lightIcons) {
                val style = if (lightIcons) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            // El icono del lanzador sigue al acento; con color dinámico, al más parecido al del sistema.
            val appearance = state.appearance
            val context = androidx.compose.ui.platform.LocalContext.current
            LaunchedEffect(appearance.accent, appearance.dynamicColor, appearance.iconFollowsAccent, dark) {
                val accent = when {
                    !appearance.iconFollowsAccent -> com.amaranto.data.preferences.AccentChoice.Violet
                    appearance.dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S ->
                        AppIcon.nearest(
                            androidx.compose.material3.dynamicLightColorScheme(context).primary.toArgb(),
                        )
                    else -> appearance.accent
                }
                pendingIcon = accent to dark
            }

            AmarantoTheme(settings) {
                AmarantoApp(
                    lastDocument = state.lastDocument,
                    onDocumentOpened = viewModel::onDocumentOpened,
                    word = word,
                    update = update,
                )
                // Aviso del último cierre inesperado y, la primera vez, de los permisos.
                StartupNotices()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Se aplica una sola vez, ya fuera de la vista: sin congelar la pantalla al elegir un color.
        // No se borra: apply no hace nada si el icono ya es el correcto, y si algún lanzador no
        // refrescó la primera vez, la siguiente vez que la app pase a segundo plano lo reintenta.
        pendingIcon?.let { (accent, dark) -> AppIcon.apply(applicationContext, accent, dark) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFileFrom(intent)
    }

    /** "Abrir con Amaranto" desde otra app. */
    private fun openFileFrom(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        // Al volver desde las apps recientes, Android repite el aviso: no se importa otra vez.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.data?.let { word.open(it, external = true) }
    }
}
