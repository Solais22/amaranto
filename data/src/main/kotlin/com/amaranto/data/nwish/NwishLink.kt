package com.amaranto.data.nwish

/** Cómo está Nwish (la app que convierte PDF a Word) en este teléfono. */
sealed interface NwishStatus {
    /** No está instalada. */
    data object NotInstalled : NwishStatus

    /** Está instalada pero habla una versión del contrato más vieja que la que Amaranto necesita. */
    data class Outdated(val protocol: Int?) : NwishStatus

    /** Está instalada, pero firmada con otra clave: Android no deja que Amaranto la llame. */
    data object OtherSignature : NwishStatus

    /** Lista para convertir. */
    data object Ready : NwishStatus
}

/** Contrato con la app Nwish: nombres, versión mínima y mensajes. Sin nada de Android. */
object NwishLink {
    const val Package = "com.solais22.nwish"
    const val Action = "com.solais22.nwish.action.PDF_A_WORD"
    const val Permission = "com.solais22.nwish.permission.CONVERTIR"
    const val ProtocolKey = "com.solais22.nwish.PROTOCOLO"
    const val ExtraMode = "modo"
    const val ExtraCode = "codigo"
    const val ExtraMessage = "mensaje"
    const val ModeClean = "limpio"
    const val PdfMime = "application/pdf"
    const val ReleasesUrl = "https://github.com/Solais22/Nwish/releases"

    /** Versión del contrato que Amaranto sabe usar. */
    const val MinProtocol = 1

    /** Códigos con que Nwish devuelve un fallo que no es un error del PDF. */
    const val CodeCancelled = "E_CANCELADO"
    const val CodeRefused = "E_RECHAZADO"

    /** Decide si Nwish se puede usar, a partir de lo que dice el teléfono. */
    fun decide(installed: Boolean, protocol: Int?, sameSignature: Boolean): NwishStatus = when {
        !installed -> NwishStatus.NotInstalled
        protocol == null || protocol < MinProtocol -> NwishStatus.Outdated(protocol)
        !sameSignature -> NwishStatus.OtherSignature
        else -> NwishStatus.Ready
    }

    /**
     * Lo que se le cuenta a la persona cuando Nwish no devuelve el Word, o null si no hay nada
     * que contar (ella misma canceló).
     */
    fun failureLines(code: String?, message: String?): List<String>? = when (code) {
        CodeCancelled -> null
        CodeRefused -> listOf(
            "Nwish no acepta encargos de otras apps.",
            "Actívalo en Ajustes de Nwish, en «Encargos de Amaranto».",
        )
        else -> buildList {
            add(message?.takeIf { it.isNotBlank() } ?: "No se pudo convertir el PDF.")
            if (!code.isNullOrBlank()) add("Código $code.")
        }
    }

    /** ¿Es [mimeType] el de un PDF? */
    fun isPdf(mimeType: String?): Boolean = mimeType.equals(PdfMime, ignoreCase = true)
}
