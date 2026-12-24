package com.amaranto.app

import android.app.Application
import android.os.Build
import com.amaranto.core.model.log.AppLog
import dagger.hilt.android.HiltAndroidApp
import java.io.File

/** Punto de partida de la inyección de dependencias y del registro de actividad. */
@HiltAndroidApp
class AmarantoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startLog()
    }

    /** Activa el registro en archivo, recupera el de antes y anota los cierres inesperados. */
    private fun startLog() {
        val file = LogFile(File(filesDir, "registro.txt"))
        val earlier = file.read()
        AppLog.sink = file
        AppLog.restore(earlier)
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
        AppLog.i("Inicio", "Amaranto $version · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            AppLog.e("Cierre", "La app se cerró por un error en el hilo ${thread.name}", error)
            CrashReport.save(this, thread.name, error)
            previous?.uncaughtException(thread, error)
        }
    }
}
