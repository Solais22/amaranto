package com.amaranto.app.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.amaranto.app.BuildConfig
import com.amaranto.core.designsystem.components.LocalBottomBarPadding
import com.amaranto.core.designsystem.motion.LocalBackGesture
import com.amaranto.core.designsystem.motion.LocalScreenVisibilityScope
import com.amaranto.core.designsystem.motion.backGestureSpec
import com.amaranto.core.designsystem.motion.fadeSpec
import com.amaranto.core.designsystem.motion.motionSpring
import com.amaranto.core.designsystem.theme.LocalGlassSettings
import com.amaranto.core.designsystem.tokens.MotionTokens
import com.amaranto.core.ui.MainDestination
import com.amaranto.feature.editor.DocumentIdArgument
import com.amaranto.feature.editor.EditorScreen
import com.amaranto.feature.home.HomeScreen
import com.amaranto.feature.library.LibraryScreen
import com.amaranto.app.update.UpdateUiState
import com.amaranto.app.update.WhatsNewScreen
import com.amaranto.feature.settings.AboutScreen
import com.amaranto.feature.settings.AppearanceScreen
import com.amaranto.feature.settings.EditingScreen
import com.amaranto.feature.settings.ShortcutDetailScreen
import com.amaranto.feature.settings.ShortcutsScreen
import com.amaranto.feature.settings.LogsScreen
import com.amaranto.feature.settings.PendingSection
import com.amaranto.feature.settings.SettingsScreen
import com.amaranto.feature.settings.StageNoticeScreen
import com.amaranto.feature.settings.motionLabScreen
import com.amaranto.feature.templates.TemplatesScreen
import kotlin.math.roundToInt

/**
 * Grafo de navegación. [bottomPadding] dice cuánto espacio deja libre cada ruta para
 * las barras flotantes.
 */
@Composable
internal fun AmarantoNavHost(
    navController: NavHostController,
    bottomPadding: (route: String) -> Dp,
    onDocumentOpened: (String) -> Unit,
    onOpenWordFile: () -> Unit,
    onSaveAsWord: (documentId: String, title: String) -> Unit,
    updateState: UpdateUiState,
    onLoadNotes: () -> Unit,
    onCheckUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalGlassSettings.current
    val openDocument: (String, String) -> Unit = { id, origin ->
        onDocumentOpened(id)
        navController.openDocument(id, origin)
    }

    // La transición compartida necesita saber si la está dirigiendo el gesto Atrás.
    val backGesture = LocalBackGesture.current
    fun <T> choose(fromGesture: Boolean = false, spec: () -> T): T {
        backGesture.seeking = fromGesture
        return spec()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.Home,
        modifier = modifier,
        enterTransition = {
            choose {
                fadeIn(settings.fadeSpec()) +
                    scaleIn(settings.motionSpring(), initialScale = MotionTokens.ForwardScale)
            }
        },
        exitTransition = { choose { fadeOut(settings.fadeSpec()) } },
        popEnterTransition = { choose { fadeIn(settings.fadeSpec()) } },
        popExitTransition = {
            choose {
                fadeOut(settings.fadeSpec()) +
                    scaleOut(settings.motionSpring(), targetScale = MotionTokens.ForwardScale)
            }
        },
        // Atrás predictivo: la pantalla anterior espera debajo y la actual, todavía opaca,
        // se encoge y se aparta en proporción al gesto. Solo se desvanece al final.
        predictivePopEnterTransition = { choose(fromGesture = true) { EnterTransition.None } },
        predictivePopExitTransition = { edge ->
            choose(fromGesture = true) {
                val fade = fadeOut(settings.backGestureSpec(from = MotionTokens.BackGestureFadeStart))
                if (settings.animationsRemoved) {
                    fade
                } else {
                    // Se aparta hacia el lado contrario al borde desde el que se desliza.
                    val direction = if (edge == BackEventCompat.EDGE_RIGHT) -1 else 1
                    scaleOut(settings.backGestureSpec(), targetScale = MotionTokens.PredictiveExitScale) +
                        slideOutHorizontally(settings.backGestureSpec()) { width ->
                            direction * (width * MotionTokens.PredictiveSlideFraction).roundToInt()
                        } +
                        fade
                }
            }
        },
    ) {
        screen(Routes.Home, bottomPadding) {
            HomeScreen(
                onOpenDocument = openDocument,
                onOpenLibrary = { navController.openTab(MainDestination.Library) },
                onOpenTemplates = { navController.openTab(MainDestination.Templates) },
                onOpenSettings = { navController.openTab(MainDestination.Settings) },
                onOpenWordFile = onOpenWordFile,
            )
        }
        screen(Routes.Library, bottomPadding) {
            LibraryScreen(
                onOpenDocument = openDocument,
                onOpenWordFile = onOpenWordFile,
                onSaveAsWord = onSaveAsWord,
            )
        }
        screen(Routes.Templates, bottomPadding) { TemplatesScreen(onOpenDocument = openDocument) }
        settingsGraph(navController, bottomPadding, updateState, onLoadNotes, onCheckUpdate)
        editor(navController, bottomPadding)
    }
}

private fun NavGraphBuilder.settingsGraph(
    navController: NavHostController,
    bottomPadding: (route: String) -> Dp,
    updateState: UpdateUiState,
    onLoadNotes: () -> Unit,
    onCheckUpdate: () -> Unit,
) {
    val lab = motionLabScreen()
    fun open(route: String) = navController.navigate(route) { launchSingleTop = true }

    screen(Routes.Settings, bottomPadding) {
        SettingsScreen(
            onOpenAppearance = { open(Routes.Appearance) },
            onOpenEditing = { open(Routes.Editing) },
            onOpenShortcuts = { open(Routes.Shortcuts) },
            onOpenSaving = { open(Routes.Saving) },
            onOpenBackup = { open(Routes.Backup) },
            onOpenLogs = { open(Routes.Logs) },
            onOpenWhatsNew = { open(Routes.WhatsNew) },
            onOpenAbout = { open(Routes.About) },
            onOpenLab = if (lab != null) {
                { open(Routes.Lab) }
            } else {
                null
            },
        )
    }
    screen(Routes.Appearance, bottomPadding) {
        AppearanceScreen(onBack = rememberBack(navController))
    }
    screen(Routes.Editing, bottomPadding) {
        EditingScreen(onBack = rememberBack(navController))
    }
    screen(Routes.Shortcuts, bottomPadding) {
        ShortcutsScreen(
            onBack = rememberBack(navController),
            onOpen = { id -> open(Routes.shortcut(id)) },
        )
    }
    composable(
        route = Routes.ShortcutDetail,
        arguments = listOf(navArgument(ShortcutIdArgument) { type = NavType.StringType }),
    ) { entry ->
        val id = remember(entry) { entry.arguments?.getString(ShortcutIdArgument).orEmpty() }
        ScreenLocals(bottomPadding(Routes.ShortcutDetail)) {
            ShortcutDetailScreen(id = id, onBack = rememberBack(navController))
        }
    }
    screen(Routes.Saving, bottomPadding) {
        StageNoticeScreen(PendingSection.Saving, onBack = rememberBack(navController))
    }
    screen(Routes.Backup, bottomPadding) {
        StageNoticeScreen(PendingSection.Backup, onBack = rememberBack(navController))
    }
    screen(Routes.Logs, bottomPadding) {
        LogsScreen(onBack = rememberBack(navController))
    }
    screen(Routes.WhatsNew, bottomPadding) {
        WhatsNewScreen(
            state = updateState,
            onLoad = onLoadNotes,
            onCheck = onCheckUpdate,
            onBack = rememberBack(navController),
        )
    }
    screen(Routes.About, bottomPadding) {
        AboutScreen(versionName = BuildConfig.VERSION_NAME, onBack = rememberBack(navController))
    }
    if (lab != null) {
        screen(Routes.Lab, bottomPadding) { lab(rememberBack(navController)) }
    }
}

private fun NavGraphBuilder.editor(
    navController: NavHostController,
    bottomPadding: (route: String) -> Dp,
) {
    composable(
        route = Routes.Editor,
        arguments = listOf(
            navArgument(DocumentIdArgument) { type = NavType.StringType },
            navArgument(OriginArgument) {
                type = NavType.StringType
                defaultValue = ""
            },
        ),
    ) { entry ->
        val origin = remember(entry) { entry.arguments?.getString(OriginArgument).orEmpty() }
        ScreenLocals(bottomPadding(Routes.Editor)) {
            EditorScreen(origin = origin, onBack = rememberBack(navController))
        }
    }
}

/** Destino sin argumentos con los valores locales que necesitan las pantallas. */
private fun NavGraphBuilder.screen(
    route: String,
    bottomPadding: (route: String) -> Dp,
    content: @Composable () -> Unit,
) {
    composable(route) {
        ScreenLocals(bottomPadding(route), content)
    }
}

@Composable
private fun AnimatedVisibilityScope.ScreenLocals(
    bottomPadding: Dp,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalScreenVisibilityScope provides this,
        LocalBottomBarPadding provides bottomPadding,
        content = content,
    )
}

/** "Atrás" que ignora pulsaciones repetidas mientras la pantalla se está cerrando. */
@Composable
private fun rememberBack(navController: NavHostController): () -> Unit =
    dropUnlessResumed { navController.popBackStack() }
