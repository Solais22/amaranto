package com.amaranto.app

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.amaranto.app.navigation.AmarantoNavHost
import com.amaranto.app.navigation.Routes
import com.amaranto.app.navigation.destinationOf
import com.amaranto.app.navigation.openDocument
import com.amaranto.app.navigation.openTab
import com.amaranto.app.navigation.route
import com.amaranto.app.nwish.ConvertWithNwish
import com.amaranto.app.nwish.NwishCliente
import com.amaranto.app.nwish.NwishOutcome
import com.amaranto.app.update.UpdateDialog
import com.amaranto.app.update.UpdateViewModel
import com.amaranto.app.word.PdfSheet
import com.amaranto.app.word.WordSheet
import com.amaranto.app.word.WordViewModel
import com.amaranto.core.designsystem.components.LocalChromeState
import com.amaranto.core.designsystem.components.rememberChromeState
import com.amaranto.core.designsystem.glass.BackdropConsumer
import com.amaranto.core.designsystem.glass.backdropSource
import com.amaranto.core.designsystem.glass.rememberBackdropState
import com.amaranto.core.designsystem.motion.LocalSharedTransitionScope
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.ui.MainDestination
import com.amaranto.data.model.DocumentSummary
import com.amaranto.data.nwish.NwishLink
import com.amaranto.data.nwish.NwishStatus
import com.amaranto.data.word.WordNames
import com.amaranto.data.word.WordTransfer

/** Solo Inicio muestra la mini barra: en las listas taparía los documentos. */
private fun showsMiniBar(route: String?): Boolean = route == Routes.Home

/** Espacio que cada ruta deja libre al final para las barras flotantes. */
private fun bottomPaddingFor(route: String): Dp = when {
    showsMiniBar(route) ->
        GlassTokens.Size.NavHeight + GlassTokens.Size.MiniBarHeight + GlassTokens.Space.M
    destinationOf(route) != null -> GlassTokens.Size.NavHeight + GlassTokens.Space.S
    else -> GlassTokens.Space.None
}

/** Contenedor de la app: navegación, transición compartida y barras flotantes. */
@Composable
internal fun AmarantoApp(
    lastDocument: DocumentSummary?,
    onDocumentOpened: (String) -> Unit,
    word: WordViewModel,
    update: UpdateViewModel,
) {
    val navController = rememberNavController()
    val wordState by word.uiState.collectAsStateWithLifecycle()
    val updateState by update.uiState.collectAsStateWithLifecycle()
    // Tras actualizar, la app abre sola las novedades, una vez.
    LaunchedEffect(updateState.openWhatsNew) {
        if (updateState.openWhatsNew) {
            navController.navigate(Routes.WhatsNew) { launchSingleTop = true }
            update.whatsNewOpened()
        }
    }
    val context = LocalContext.current
    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { word.open(it, context.contentResolver.getType(it)) }
    }
    // Un PDF se convierte a Word con Nwish; el Word que devuelve se abre como cualquier otro.
    val nwish = rememberLauncherForActivityResult(ConvertWithNwish()) { outcome ->
        when (outcome) {
            is NwishOutcome.Done -> word.open(outcome.uri)
            is NwishOutcome.Failed -> word.onNwishFailed(outcome.code, outcome.message)
        }
    }
    val savePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(WordTransfer.MimeType),
        word::export,
    )
    fun launching(launch: () -> Unit) {
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            word.onPickerMissing()
        }
    }
    val chrome = rememberChromeState()
    val backdrop = rememberBackdropState()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val destination = destinationOf(route)

    // Mientras se está en el editor la barra recuerda la pestaña de la que se salió.
    var lastDestination by rememberSaveable { mutableStateOf(MainDestination.Home) }
    LaunchedEffect(destination) { destination?.let { lastDestination = it } }
    LaunchedEffect(route) { chrome.show() }

    LaunchedEffect(wordState.documentToOpen) {
        wordState.documentToOpen?.let { id ->
            word.onDocumentOpened()
            // El editor abierto se cierra antes, para que guarde y no se reutilice.
            if (navController.currentDestination?.route == Routes.Editor) navController.popBackStack()
            onDocumentOpened(id)
            navController.openDocument(id, "")
        }
    }

    CompositionLocalProvider(LocalChromeState provides chrome) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                Box(Modifier.fillMaxSize()) {
                    AmarantoNavHost(
                        navController = navController,
                        bottomPadding = ::bottomPaddingFor,
                        onDocumentOpened = onDocumentOpened,
                        onOpenWordFile = {
                            launching { openPicker.launch((WordTransfer.OpenTypes + NwishLink.PdfMime).toTypedArray()) }
                        },
                        onSaveAsWord = { id, title ->
                            word.prepareExport(id)
                            launching { savePicker.launch(WordNames.fileName(title)) }
                        },
                        updateState = updateState,
                        onLoadNotes = update::loadNotes,
                        onCheckUpdate = update::checkNow,
                        modifier = Modifier
                            .fillMaxSize()
                            .backdropSource(backdrop)
                            .nestedScroll(chrome.scrollConnection),
                    )
                    BackdropConsumer(backdrop) {
                        BottomBars(
                            // En Apariencia la barra queda fija: es la vista previa en vivo.
                            visible = destination != null &&
                                (chrome.barsVisible || route == Routes.Appearance),
                            selected = destination ?: lastDestination,
                            miniDocument = lastDocument.takeIf { showsMiniBar(route) },
                            onSelect = navController::openTab,
                            onContinue = { id ->
                                onDocumentOpened(id)
                                navController.openDocument(id, MiniBarOrigin)
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                        WordSheet(wordState, onClose = word::onNoticeClosed)
                        val pdf = wordState.pdf
                        val nwishStatus = remember(pdf) {
                            if (pdf != null) NwishCliente.status(context) else NwishStatus.NotInstalled
                        }
                        PdfSheet(
                            visible = pdf != null,
                            status = nwishStatus,
                            onConvert = {
                                if (pdf != null) {
                                    word.onPdfClosed()
                                    try {
                                        nwish.launch(pdf)
                                    } catch (_: ActivityNotFoundException) {
                                        word.onNwishFailed(null, "No se pudo abrir Nwish.")
                                    } catch (_: SecurityException) {
                                        word.onNwishFailed(null, "Android no deja que Amaranto llame a esta versión de Nwish.")
                                    }
                                }
                            },
                            onOpenRepository = { NwishCliente.openRepository(context) },
                            onClose = word::onPdfClosed,
                        )
                        UpdateDialog(
                            state = updateState,
                            onInstall = update::install,
                            onSkip = update::skip,
                            onLater = update::later,
                        )
                    }
                }
            }
        }
    }
}
