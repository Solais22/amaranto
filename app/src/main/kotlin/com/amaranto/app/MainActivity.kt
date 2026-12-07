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
            val dark = isDarkTheme(settings.themeMode)
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            AmarantoTheme(settings) {
                AmarantoApp(
                    lastDocument = state.lastDocument,
                    onDocumentOpened = viewModel::onDocumentOpened,
                    word = word,
                    update = update,
                )
            }
        }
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
        intent.data?.let { word.open(it, intent.type) }
    }
}
