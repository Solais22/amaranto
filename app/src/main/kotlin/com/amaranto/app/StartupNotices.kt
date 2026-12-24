package com.amaranto.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.io.File

/**
 * Avisos que salen al abrir la app: el motivo del último cierre inesperado, si lo hubo, y los permisos
 * que la app puede necesitar la primera vez. Primero el cierre, que es lo más urgente de entender.
 */
@Composable
fun StartupNotices() {
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashReport.pending(context)) }
    val report = crash
    if (report != null) {
        CrashDialog(report) {
            CrashReport.clear(context)
            crash = null
        }
    } else {
        PermissionsDialog()
    }
}

/** El motivo del último cierre inesperado, con un botón para copiarlo y mandarlo. */
@Composable
private fun CrashDialog(report: String, onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Amaranto se cerró la última vez") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Copia este texto y mándalo para que se pueda corregir:")
                Text(report, Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Motivo del cierre", report)) }) { Text("Copiar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
    )
}

/** Cuántas veces se mostró el aviso de permisos; solo sale la primera vez. */
private const val PermissionsPrefs = "permisos"
private const val PermissionsShown = "aviso_mostrado"

@Composable
private fun PermissionsDialog() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PermissionsPrefs, Context.MODE_PRIVATE) }
    var visible by remember { mutableStateOf(!prefs.getBoolean(PermissionsShown, false)) }
    // Al volver de los ajustes del sistema se vuelve a leer qué permisos ya están dados.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    if (!visible) return

    fun close() {
        prefs.edit().putBoolean(PermissionsShown, true).apply()
        visible = false
    }
    // Se lee refresh para que el estado de los permisos se recalcule al volver.
    val tick = refresh
    val legacyStorage = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
    val storageGranted = tick >= 0 && hasStorage(context)
    val installGranted = tick >= 0 && context.packageManager.canRequestPackageInstalls()

    AlertDialog(
        onDismissRequest = ::close,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("Permisos de Amaranto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Amaranto abre y guarda tus documentos con el selector de archivos del sistema, " +
                        "y casi siempre no necesita nada más. Estos permisos son opcionales.",
                )
                Text(
                    "Almacenamiento: " + if (storageGranted) "permitido" else "sin permitir",
                    Modifier.padding(top = 12.dp),
                )
                Text("Instalar actualizaciones: " + if (installGranted) "permitido" else "sin permitir", Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = {
            Column {
                if (!storageGranted) {
                    TextButton(onClick = {
                        if (legacyStorage) {
                            storage.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
                        } else {
                            openAllFilesAccess(context)
                        }
                    }) { Text("Permitir almacenamiento") }
                }
                if (!installGranted) {
                    TextButton(onClick = { openInstallSettings(context) }) { Text("Permitir actualizaciones") }
                }
                TextButton(onClick = ::close) { Text("Continuar") }
            }
        },
    )
}

/** Si la app puede leer y escribir en el almacenamiento: el permiso clásico o, desde Android 11, el acceso a todos los archivos. */
private fun hasStorage(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> true
    else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE).all {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }
}

/** Abre la pantalla de «Acceso a todos los archivos» de esta app (Android 11 o más nuevo). */
private fun openAllFilesAccess(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val uri = Uri.parse("package:${context.packageName}")
    val specific = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, uri)
    runCatching { context.startActivity(specific) }
        .recoverCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
}

/** Abre el ajuste que deja a esta app instalar actualizaciones. */
private fun openInstallSettings(context: Context) {
    val uri = Uri.parse("package:${context.packageName}")
    runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, uri)) }
}

/**
 * El motivo del último cierre inesperado. Lo escribe el manejador de errores en un archivo propio
 * y se muestra una sola vez en la siguiente apertura.
 */
internal object CrashReport {
    private const val FileName = "ultimo-cierre.txt"
    private const val MaxChars = 6000

    fun save(context: Context, thread: String, error: Throwable) {
        runCatching {
            val text = buildString {
                appendLine("Amaranto · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Hilo: $thread")
                append(error.stackTraceToString())
            }
            File(context.filesDir, FileName).writeText(text.take(MaxChars))
        }
    }

    fun pending(context: Context): String? =
        runCatching { File(context.filesDir, FileName).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FileName).delete() }
    }
}
