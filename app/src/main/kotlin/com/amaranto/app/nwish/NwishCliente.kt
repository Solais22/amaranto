package com.amaranto.app.nwish

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContract
import com.amaranto.data.nwish.NwishLink
import com.amaranto.data.nwish.NwishStatus

/** Lo que devuelve Nwish después de intentar convertir un PDF. */
internal sealed interface NwishOutcome {
    /** El Word está listo en [uri] (Amaranto tiene permiso para leerlo). */
    data class Done(val uri: Uri) : NwishOutcome

    /** No hubo Word; [code] y [message] vienen de Nwish. */
    data class Failed(val code: String?, val message: String?) : NwishOutcome
}

/** Pide a Nwish que convierta un PDF a Word (modo limpio, el que se sigue editando). */
internal class ConvertWithNwish : ActivityResultContract<Uri, NwishOutcome>() {
    override fun createIntent(context: Context, input: Uri): Intent =
        Intent(NwishLink.Action)
            .setPackage(NwishLink.Package)
            .setDataAndType(input, NwishLink.PdfMime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(NwishLink.ExtraMode, NwishLink.ModeClean)

    override fun parseResult(resultCode: Int, intent: Intent?): NwishOutcome {
        val word = intent?.data
        return if (resultCode == Activity.RESULT_OK && word != null) {
            NwishOutcome.Done(word)
        } else {
            NwishOutcome.Failed(
                code = intent?.getStringExtra(NwishLink.ExtraCode),
                message = intent?.getStringExtra(NwishLink.ExtraMessage),
            )
        }
    }
}

/** Todo lo que Amaranto hace con Android para hablar con Nwish. */
internal object NwishCliente {

    /** Mira el teléfono: si Nwish está, qué versión del contrato habla y si comparte firma. */
    fun status(context: Context): NwishStatus {
        val pm = context.packageManager
        val info = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    NwishLink.Package,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(NwishLink.Package, PackageManager.GET_META_DATA)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            return NwishLink.decide(installed = false, protocol = null, sameSignature = false)
        }
        val protocol = info.metaData?.getInt(NwishLink.ProtocolKey, 0)?.takeIf { it > 0 }
        @Suppress("DEPRECATION")
        val sameSignature = try {
            pm.checkSignatures(context.packageName, NwishLink.Package) == PackageManager.SIGNATURE_MATCH
        } catch (_: RuntimeException) {
            false
        }
        return NwishLink.decide(installed = true, protocol = protocol, sameSignature = sameSignature)
    }

    /** Abre la página de descargas de Nwish en el navegador. */
    fun openRepository(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(NwishLink.ReleasesUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Sin navegador no hay a dónde ir: la hoja ya explica dónde está el repositorio.
        }
    }
}
