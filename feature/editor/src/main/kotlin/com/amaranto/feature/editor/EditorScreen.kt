package com.amaranto.feature.editor

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntSize
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amaranto.core.designsystem.components.GlassBackground
import com.amaranto.core.designsystem.glass.BackdropConsumer
import com.amaranto.core.designsystem.glass.backdropSource
import com.amaranto.core.designsystem.glass.rememberBackdropState
import com.amaranto.core.designsystem.motion.documentSharedKey
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.motion.sharedDocument
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.WidthClass
import com.amaranto.core.designsystem.tokens.contentMaxWidth
import com.amaranto.core.designsystem.tokens.currentWidthClass
import com.amaranto.feature.editor.ui.NavigationPane
import com.amaranto.core.designsystem.tokens.MotionTokens
import com.amaranto.core.engine.input.SessionChange
import com.amaranto.core.model.io.Html
import com.amaranto.core.model.io.Rtf
import com.amaranto.data.word.WordNames
import com.amaranto.feature.editor.export.PdfNames
import com.amaranto.feature.editor.export.PaperGrid
import com.amaranto.feature.editor.export.PdfPrintAdapter
import android.content.Context
import androidx.activity.result.PickVisualMediaRequest
import android.content.Intent
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.amaranto.data.word.WordTransfer
import com.amaranto.feature.editor.canvas.CanvasContext
import com.amaranto.feature.editor.canvas.CanvasState
import com.amaranto.feature.editor.proof.LiveGrammar
import com.amaranto.feature.editor.canvas.ViewMode
import com.amaranto.feature.editor.ui.FocusExit
import com.amaranto.feature.editor.ui.OriginalDialog
import com.amaranto.feature.editor.ui.ExitDialog
import com.amaranto.feature.editor.ui.RecoveryDialog
import com.amaranto.feature.editor.ui.ReadingBar
import com.amaranto.feature.editor.ui.ViewOnlyBar
import com.amaranto.feature.editor.canvas.ViewportState
import com.amaranto.feature.editor.input.InputController
import com.amaranto.feature.editor.input.SystemClipboard
import com.amaranto.feature.editor.ui.ContextMenu
import com.amaranto.feature.editor.ui.DocumentSheet
import com.amaranto.feature.editor.ui.EditorBounds
import com.amaranto.feature.editor.ui.EditorDialog
import com.amaranto.feature.editor.ui.EditorHost
import com.amaranto.feature.editor.ui.EditorSheets
import com.amaranto.feature.editor.ui.EditorTopBar
import com.amaranto.feature.editor.ui.EditorUiState
import com.amaranto.feature.editor.ui.FindBar
import com.amaranto.feature.editor.ui.KeyboardPill
import com.amaranto.feature.editor.ui.ribbon.Ribbon
import com.amaranto.feature.editor.ui.ribbon.RibbonTab
import kotlinx.coroutines.delay

/** Alto (en dp) por debajo del cual un teléfono apaisado cuenta como pantalla baja. */
private const val PhoneLandscapeMaxHeightDp = 480

/** Ancho de la franja del borde que, al deslizarla hacia dentro, abre el panel de navegación. */
private val NavigationEdgeWidth = 18.dp

/** Lo que hay que deslizar para abrir o cerrar el panel de navegación. */
private val NavigationSwipe = 56.dp

/** Aviso de Ctrl+S: no hace falta guardar a mano. */
private const val SaveNotice = "Los cambios se guardan solos"

/**
 * Editor de un documento: barra superior, hoja con zoom y, debajo, la cinta de herramientas
 * o, con el teclado abierto, la píldora. [origin] identifica el elemento tocado en la pantalla anterior, para la transición.
 */
@Composable
fun EditorScreen(
    origin: String,
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val layout = viewModel.layout.collectAsStateWithLifecycle()
    val autocorrect by viewModel.autocorrect.collectAsStateWithLifecycle()
    val smartTyping by viewModel.smartTyping.collectAsStateWithLifecycle()
    val autoCorrectLanguage by viewModel.autoCorrectLanguage.collectAsStateWithLifecycle()
    val zoomIndicator by viewModel.zoomIndicator.collectAsStateWithLifecycle()
    val settings = LocalGlassSettings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current

    val input = remember(viewModel) {
        InputController(
            viewModel.session,
            SystemClipboard(context.applicationContext),
            viewModel.lineNavigator,
        )
    }
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()
    val viewport = remember { ViewportState(scope, decay) }
    val canvas = remember(input) {
        CanvasContext(
            viewModel.session, input, viewport, CanvasState().also { it.viewOnly = viewModel.viewOnly },
            viewModel.screenMeasurer, viewModel.images,
            previewDocument = viewModel::previewDocument,
            onAdjustShape = viewModel::restyleShape,
        ) {
            viewModel.layout.value
        }
    }
    val ui = remember { EditorUiState() }
    // «Mis colores» se guardan en el teléfono para usarlos en otros documentos.
    LaunchedEffect(ui) {
        val prefs = context.getSharedPreferences("amaranto_colores", android.content.Context.MODE_PRIVATE)
        val saved = prefs.getString("propios", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }
        ui.customColors.load(saved)
        ui.customColors.onChange = { prefs.edit().putString("propios", it.joinToString(",")).apply() }
    }
    val host = remember(canvas, ui) { EditorHost(canvas, ui, { viewModel.revision }, input.clipboard) }
    val printGrid = canvas.ui.printGrid
    val printGridStep = canvas.ui.gridStep
    val printInk = canvas.ui.printInk
    SideEffect {
        viewModel.paperGrid = if (printGrid) PaperGrid(printGridStep, PaperGrid.Inks[printInk.coerceIn(0, PaperGrid.Inks.lastIndex)]) else null
    }
    val focusRequester = remember { FocusRequester() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    SideEffect {
        viewport.settings = settings
        canvas.ui.pageMenu = { ui.dialog = EditorDialog.PAGE_MENU }
        canvas.ui.shapeProperties = { ui.dialog = EditorDialog.SHAPE_PROPERTIES }
        input.onFocusNeeded = { focusRequester.requestFocus() }
        input.onFind = {
            canvas.ui.menuVisible = false
            ui.openFind()
        }
        input.onSave = {
            viewModel.saveNow()
            ui.notify(if (viewModel.manualSave.value) "Guardado" else SaveNotice)
        }
        input.onPrint = viewModel::printPdf
        input.onZoom = { step -> if (step == 0) viewport.actualSize() else viewport.zoomStep(step) }
    }
    LaunchedEffect(input, autocorrect) { input.autocorrect = autocorrect }
    LaunchedEffect(viewModel, smartTyping) { viewModel.session.smartTyping = smartTyping }
    LaunchedEffect(viewModel, autocorrect, autoCorrectLanguage) {
        viewModel.session.autoCorrect = autocorrect
        viewModel.session.autoCorrectLanguage = autoCorrectLanguage
    }

    DisposableEffect(canvas) {
        val session = viewModel.session
        val listener: (SessionChange) -> Unit = { change ->
            // Al escribir, el menú y el asa del cursor estorban.
            if (change.textChanged) {
                canvas.ui.menuVisible = false
                canvas.ui.caretHandle = false
            }
        }
        session.addListener(listener)
        onDispose {
            session.removeListener(listener)
            keyboard?.hide()
            viewModel.saveOnLeave()
        }
    }

    // Gramática en vivo: revisa tras una pausa al escribir y marca las dudas en la hoja.
    DisposableEffect(canvas) {
        val live = LiveGrammar(viewModel.session, canvas.grammar, scope)
        canvas.grammar.onRefresh = { live.schedule(0L) }
        live.start()
        onDispose {
            canvas.grammar.onRefresh = {}
            live.stop()
        }
    }

    // Al dejar la app, Android puede cerrarla en cualquier momento.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.saveOnLeave() }
    // Con guardado manual, al volver a la app se recuerda lo que sigue sin guardar.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (viewModel.manualSave.value && viewModel.hasUnsavedChanges()) {
            ui.notify("Hay cambios sin guardar")
        }
    }

    // La paginación o el hueco cambiaron: se recalculan los límites de la hoja. Se observa sin
    // volver a componer la pantalla, porque la paginación cambia con cada tecla.
    LaunchedEffect(viewport, density) {
        snapshotFlow { layout.value to canvasSize }.collect { (pages, size) ->
            if (pages != null) viewport.configure(pages, size, density)
        }
    }

    LaunchedEffect(ui.notice) {
        if (ui.notice != null) {
            delay(MotionTokens.NoticeMillis.toLong())
            ui.clearNotice()
        }
    }

    val imeInsets = WindowInsets.ime
    val keyboardOpen by remember(density) { derivedStateOf { imeInsets.getBottom(density) > 0 } }
    val ribbon = ui.ribbon

    // Un teléfono apaisado tiene muy poca altura: el panel de navegación flota y las barras se encogen.
    val configuration = LocalConfiguration.current
    val phoneLandscape = configuration.screenWidthDp > configuration.screenHeightDp &&
        configuration.screenHeightDp < PhoneLandscapeMaxHeightDp
    val navigationRight by viewModel.navigationRight.collectAsStateWithLifecycle()
    var navigationOpen by rememberSaveable { mutableStateOf(false) }
    val swapNavigationSide = { viewModel.setNavigationRight(!navigationRight) }
    // Con el teclado abierto o fuera de ese caso, el panel flotante se cierra.
    LaunchedEffect(keyboardOpen, phoneLandscape) { if (keyboardOpen || !phoneLandscape) navigationOpen = false }

    // La bandeja de la píldora no sobrevive al teclado.
    LaunchedEffect(keyboardOpen) { if (!keyboardOpen) ribbon.tray = null }

    // Atrás cierra una cosa cada vez: el menú, la búsqueda, la bandeja o las herramientas.
    val toolsOpen = if (keyboardOpen) ribbon.tray != null else ribbon.expanded
    val mode = canvas.ui.mode
    // Al leer no se toca la pantalla por ratos largos: que no se apague.
    val screen = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(screen, mode) {
        screen.keepScreenOn = mode == ViewMode.READING
        onDispose { screen.keepScreenOn = false }
    }
    // Quien edita no sale sin que se le pregunte por los cambios.
    var confirmExit by remember { mutableStateOf(false) }
    var askOriginal by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel.loadState, viewModel.isExternalOriginal) {
        if (viewModel.loadState == LoadState.READY && viewModel.isExternalOriginal) {
            ui.notify("Abierto desde otra app: tu archivo original no se modifica")
        }
    }
    val requestBack = {
        if (viewModel.hasUnsavedChanges()) confirmExit = true else onBack()
    }
    // Un documento abierto para leer no escribe: el motor lo sabe por este mismo interruptor.
    SideEffect { viewModel.session.editor.readOnly = canvas.ui.viewOnly || mode == ViewMode.READING }
    BackHandler(
        enabled = navigationOpen || ui.draw != null || mode != ViewMode.EDIT || ui.findVisible ||
            canvas.ui.menuVisible || toolsOpen || !canvas.ui.viewOnly,
    ) {
        when {
            navigationOpen -> navigationOpen = false
            ui.draw != null -> ui.finishDrawing()
            mode != ViewMode.EDIT -> host.enter(ViewMode.EDIT)
            canvas.ui.menuVisible -> canvas.ui.menuVisible = false
            ui.findVisible -> ui.closeFind()
            keyboardOpen && ribbon.tray != null -> ribbon.tray = null
            toolsOpen -> ribbon.back()
            else -> requestBack()
        }
    }

    val savePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(WordTransfer.MimeType),
    ) { uri -> uri?.let(viewModel::exportWord) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { viewModel.insertImage(it) } }
    // La ruta se guarda por si Android cierra la app mientras está abierta la cámara.
    var scanPath by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val scanCamera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { taken ->
        val path = scanPath
        if (taken && path != null) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", java.io.File(path))
            viewModel.insertImage(uri, scanned = true)
        }
    }
    val comparePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::compareWith) }
    val mergePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.loadMergeData(it) { name, table -> ui.merge.load(name, table) } } }
    SideEffect {
        ui.pickMergeData = {
            try {
                mergePicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            } catch (_: ActivityNotFoundException) {
                ui.notify("Este teléfono no tiene un selector de archivos")
            }
        }
        ui.createMerge = viewModel::createMerge
        ui.pickCompare = {
            try {
                comparePicker.launch(arrayOf("*/*"))
            } catch (_: ActivityNotFoundException) {
                ui.notify("Este teléfono no tiene un selector de archivos")
            }
        }
        ui.insertShape = viewModel::insertShape
        ui.insertDrawing = viewModel::insertDrawing
        ui.restyleShape = viewModel::restyleShape
        ui.pasteImage = viewModel::pasteClipboardImage
        ui.scanDocument = {
            val folder = java.io.File(context.cacheDir, "escaneos").apply { mkdirs() }
            folder.listFiles()?.forEach { if (it.path != scanPath) it.delete() }
            val file = java.io.File(folder, "escaneo-${System.currentTimeMillis()}.jpg")
            scanPath = file.path
            try {
                scanCamera.launch(FileProvider.getUriForFile(context, "${context.packageName}.archivos", file))
            } catch (_: ActivityNotFoundException) {
                ui.notify("Este teléfono no tiene una cámara disponible")
            }
        }
        ui.pickImage = {
            try {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                ui.notify("Este teléfono no tiene una galería para elegir imágenes")
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PdfMimeType),
    ) { uri -> uri?.let(viewModel::exportPdf) }

    val textPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(WordTransfer.TextMimeType),
    ) { uri -> uri?.let { viewModel.exportText(it, markdown = false) } }
    val markdownPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(WordTransfer.MarkdownMimeType),
    ) { uri -> uri?.let { viewModel.exportText(it, markdown = true) } }

    val htmlPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(Html.MimeType),
    ) { uri -> uri?.let { viewModel.exportHtml(it, title) } }

    val rtfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(Rtf.MimeType),
    ) { uri -> uri?.let { viewModel.exportRtf(it, title) } }

    val odtPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(WordTransfer.OdtMimeType),
    ) { uri -> uri?.let { viewModel.exportOdt(it, title) } }

    // La página que se guarda se fija al abrir el selector, no al volver de él.
    var imagePage by remember { mutableIntStateOf(0) }
    val pageImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PngMimeType),
    ) { uri -> uri?.let { viewModel.exportPageImage(it, imagePage) } }
    val allImagesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ZipMimeType),
    ) { uri -> uri?.let(viewModel::exportAllPageImages) }

    LaunchedEffect(viewModel.pdfAction) {
        val action = viewModel.pdfAction ?: return@LaunchedEffect
        viewModel.onPdfActionHandled()
        when (action) {
            is PdfAction.Share -> {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", action.file)
                val send = Intent(Intent.ACTION_SEND)
                    .setType(PdfMimeType)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try {
                    context.startActivity(Intent.createChooser(send, null))
                } catch (_: ActivityNotFoundException) {
                    ui.notify("Este teléfono no tiene con qué compartir archivos")
                }
            }
            is PdfAction.Print -> {
                val printing = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printing == null) {
                    ui.notify("Este teléfono no puede imprimir")
                } else {
                    printing.print(action.name, PdfPrintAdapter(action.file, action.name, action.pages), null)
                }
            }
        }
    }

    LaunchedEffect(viewModel.exportNotice) {
        viewModel.exportNotice?.let {
            ui.notify(it)
            viewModel.onExportNoticeShown()
        }
    }

    val backdrop = rememberBackdropState()
    val bounds = remember { EditorBounds() }

    Box(
        Modifier
            .fillMaxSize()
            .then(bounds.rootModifier),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .backdropSource(backdrop),
        ) {
            GlassBackground(Modifier.matchParentSize())
            // En una pantalla ancha el esquema queda fijo junto a la hoja (en un teléfono apaisado flota).
            val pane = currentWidthClass() == WidthClass.WIDE && !phoneLandscape && mode != ViewMode.FOCUS
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    // El hueco inferior sigue al teclado cuadro a cuadro, sin saltos.
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            ) {
            if (pane && !navigationRight) NavigationPane(host, false, false, swapNavigationSide, {})
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(
                    visible = mode != ViewMode.FOCUS && ui.draw == null && !(keyboardOpen && phoneLandscape),
                    enter = expandVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeIn(settings.fadeSpec()),
                    exit = shrinkVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeOut(settings.fadeSpec()),
                ) {
                    EditorTopBar(
                        title = title,
                        status = saveStatus.takeIf { viewModel.loadState == LoadState.READY },
                        host = host,
                        onRename = {
                            canvas.ui.menuVisible = false
                            input.hideKeyboard()
                            ui.dialog = EditorDialog.RENAME
                        },
                        compact = keyboardOpen || phoneLandscape,
                        onBack = requestBack,
                        onNavigation = if (phoneLandscape) ({ navigationOpen = !navigationOpen }) else null,
                        viewOnly = canvas.ui.viewOnly,
                        onMore = {
                            canvas.ui.menuVisible = false
                            input.hideKeyboard()
                            ui.dialog = EditorDialog.OPTIONS
                        },
                    )
                }
                AnimatedVisibility(
                    visible = ui.findVisible,
                    enter = expandVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeIn(settings.fadeSpec()),
                    exit = shrinkVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeOut(settings.fadeSpec()),
                ) {
                    FindBar(
                        state = ui,
                        session = viewModel.session,
                        onClose = {
                            ui.closeFind()
                            input.focus()
                        },
                    )
                }
                DocumentSheet(
                    context = canvas,
                    layout = layout,
                    loadState = viewModel.loadState,
                    revision = { viewModel.revision },
                    focusRequester = focusRequester,
                    ui = ui,
                    onSize = { canvasSize = it },
                    sheetModifier = Modifier.sharedDocument(documentSharedKey(origin, viewModel.documentId)),
                    canvasModifier = bounds.canvasModifier,
                    // La hoja llega a los dos bordes de la pantalla.
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = contentMaxWidth())
                        .fillMaxWidth()
                        .padding(bottom = GlassTokens.Space.Xxs),
                    zoomIndicator = zoomIndicator,
                )
                AnimatedVisibility(
                    // Con el teclado escribiendo en la búsqueda, la píldora no tiene sentido.
                    visible = keyboardOpen && ui.documentFocused && mode != ViewMode.READING && ui.draw == null,
                    enter = expandVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeIn(settings.fadeSpec()),
                    exit = shrinkVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeOut(settings.fadeSpec()),
                ) {
                    KeyboardPill(
                        host = host,
                        onMore = {
                            input.hideKeyboard()
                            ribbon.open(RibbonTab.HOME)
                        },
                        onHideKeyboard = input::hideKeyboard,
                    )
                }
                ui.draw?.let { draw ->
                    com.amaranto.feature.editor.ui.DrawToolbar(draw, onDone = ui::finishDrawing, onCancel = { ui.draw = null })
                }
                AnimatedVisibility(
                    visible = !keyboardOpen && mode == ViewMode.EDIT && ui.draw == null && !canvas.ui.viewOnly,
                    enter = expandVertically(
                        settings.motionSpring(visibilityThreshold = IntSize.VisibilityThreshold),
                    ) + fadeIn(settings.fadeSpec()),
                    // La cinta se va de golpe: encogiéndose a la vez que sube el teclado, se
                    // veía montada sobre él.
                    exit = ExitTransition.None,
                ) {
                    Ribbon(
                        host = host,
                        zoomIndicator = zoomIndicator,
                        onZoomIndicator = viewModel::setZoomIndicator,
                    )
                }
            }
            if (pane && navigationRight) NavigationPane(host, true, false, swapNavigationSide, {})
            }
            if (phoneLandscape && mode != ViewMode.FOCUS) {
                FloatingNavigation(
                    host = host,
                    open = navigationOpen,
                    right = navigationRight,
                    swipeEnabled = !keyboardOpen && ui.draw == null,
                    onOpen = { navigationOpen = true },
                    onClose = { navigationOpen = false },
                    onSwapSide = swapNavigationSide,
                )
            }
        }
        BackdropConsumer(backdrop) {
            ReadingBar(host, visible = mode == ViewMode.READING)
            ViewOnlyBar(
                visible = canvas.ui.viewOnly && mode == ViewMode.EDIT && viewModel.loadState == LoadState.READY,
                onEdit = {
                    if (viewModel.isExternalOriginal) {
                        askOriginal = true
                    } else {
                        canvas.ui.viewOnly = false
                        viewModel.beginEditing()
                        host.enter(ViewMode.EDIT)
                    }
                },
                onRead = { host.enter(ViewMode.READING) },
            )
            OriginalDialog(
                visible = askOriginal,
                onEditCopy = {
                    askOriginal = false
                    viewModel.acceptEditingCopy()
                    canvas.ui.viewOnly = false
                    viewModel.beginEditing()
                    host.enter(ViewMode.EDIT)
                },
                onCancel = { askOriginal = false },
            )
            FocusExit(onClick = { host.enter(ViewMode.EDIT) }, visible = mode == ViewMode.FOCUS)
            ContextMenu(
                context = canvas,
                bounds = bounds,
                layout = layout,
                revision = { viewModel.revision },
                clipboard = input.clipboard,
                onFormat = {
                    canvas.ui.menuVisible = false
                    input.hideKeyboard()
                    ribbon.open(RibbonTab.HOME)
                },
                onObjectFormat = { page ->
                    canvas.ui.menuVisible = false
                    input.hideKeyboard()
                    ribbon.open(RibbonTab.FIGURE, onPage = page)
                },
            )
            EditorSheets(
                host = host,
                title = title,
                onRename = viewModel::rename,
                onSaveAsWord = {
                    try {
                        savePicker.launch(WordNames.fileName(title))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsPdf = {
                    try {
                        pdfPicker.launch(PdfNames.fileName(title))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsText = {
                    try {
                        textPicker.launch(WordNames.fileName(title, ".txt"))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsMarkdown = {
                    try {
                        markdownPicker.launch(WordNames.fileName(title, ".md"))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsHtml = {
                    try {
                        htmlPicker.launch(WordNames.fileName(title, ".html"))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsOdt = {
                    try {
                        odtPicker.launch(WordNames.fileName(title, ".odt"))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsRtf = {
                    try {
                        rtfPicker.launch(WordNames.fileName(title, ".rtf"))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAsTemplate = viewModel::saveAsTemplate,
                onSavePageImage = {
                    imagePage = viewport.currentPage()
                    try {
                        pageImagePicker.launch(PdfNames.imageName(title, imagePage + 1))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSaveAllImages = {
                    try {
                        allImagesPicker.launch(PdfNames.imagesZipName(title))
                    } catch (_: ActivityNotFoundException) {
                        ui.notify("Este teléfono no tiene un selector de archivos")
                    }
                },
                onSharePdf = viewModel::sharePdf,
                manualSave = viewModel.manualSave.collectAsStateWithLifecycle().value,
                onSaveNow = {
                    viewModel.saveNow()
                    ui.notify("Guardado")
                },
                onPrint = viewModel::printPdf,
            )
            RecoveryDialog(
                visible = viewModel.recoveredDraft != null,
                onRestore = {
                    canvas.ui.viewOnly = false
                    viewModel.restoreRecovery()
                },
                onDiscard = viewModel::discardRecovery,
            )
            ExitDialog(
                visible = confirmExit,
                onSave = {
                    confirmExit = false
                    viewModel.saveNow()
                    onBack()
                },
                onDiscard = {
                    confirmExit = false
                    viewModel.discardChanges()
                    onBack()
                },
                onCancel = { confirmExit = false },
            )
        }
    }
}

private const val PdfMimeType = "application/pdf"
private const val PngMimeType = "image/png"
private const val ZipMimeType = "application/zip"

/**
 * El panel de navegación de un teléfono apaisado: flota sobre la hoja, se abre con el botón de la
 * barra o deslizando desde el borde de su lado, y se cierra deslizándolo hacia ese borde o tocando
 * fuera. Debe ir dentro de un cuadro que ocupe toda la pantalla.
 */
@Composable
private fun BoxScope.FloatingNavigation(
    host: EditorHost,
    open: Boolean,
    right: Boolean,
    swipeEnabled: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onSwapSide: () -> Unit,
) {
    val density = LocalDensity.current
    val threshold = with(density) { NavigationSwipe.toPx() }
    // Hacia dónde se desliza para abrir: de izquierda a derecha si el panel está a la izquierda.
    val towardInside = if (right) -1f else 1f
    val side = if (right) Alignment.CenterEnd else Alignment.CenterStart

    if (!open && swipeEnabled) {
        Box(
            Modifier
                .align(side)
                .fillMaxHeight()
                .width(NavigationEdgeWidth)
                .pointerInput(right) {
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { dragged = 0f },
                        onDragCancel = { dragged = 0f },
                    ) { _, amount ->
                        dragged += amount * towardInside
                        if (dragged > threshold) {
                            dragged = 0f
                            onOpen()
                        }
                    }
                },
        )
    }
    if (open) {
        // Tocar fuera del panel lo cierra.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
    }
    AnimatedVisibility(
        visible = open,
        modifier = Modifier.align(side),
        enter = slideInHorizontally { full -> if (right) full else -full },
        exit = slideOutHorizontally { full -> if (right) full else -full },
    ) {
        NavigationPane(
            host = host,
            right = right,
            overlay = true,
            onSwapSide = onSwapSide,
            onClose = onClose,
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(right) {
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { dragged = 0f },
                        onDragCancel = { dragged = 0f },
                    ) { _, amount ->
                        // Hacia el borde de su lado: cierra.
                        dragged -= amount * towardInside
                        if (dragged > threshold) {
                            dragged = 0f
                            onClose()
                        }
                    }
                },
        )
    }
}
