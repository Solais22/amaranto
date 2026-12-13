package com.amaranto.core.model.review

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Protección contra cambios: mientras el documento la tenga, la aplicación no deja editarlo.
 * Con contraseña, solo se guarda su huella (SHA-256 con sal), nunca el texto.
 *
 * Es una protección de uso, no un cifrado: otro programa que abra el archivo puede ignorarla.
 */
data class EditProtection(val salt: String? = null, val hash: String? = null) {

    /** Si hace falta contraseña para quitar la protección. */
    val needsPassword: Boolean get() = hash != null

    /** Si [password] permite quitar la protección. Sin contraseña guardada, cualquiera sirve. */
    fun accepts(password: String): Boolean {
        val expected = hash ?: return true
        return digest(salt.orEmpty(), password) == expected
    }

    companion object {
        const val MaxPassword = 64

        /** Una protección con [password]; vacía deja la protección sin contraseña. */
        fun create(password: String): EditProtection {
            val clean = password.take(MaxPassword)
            if (clean.isEmpty()) return EditProtection()
            val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val salt = bytes.joinToString("") { "%02x".format(it) }
            return EditProtection(salt, digest(salt, clean))
        }

        private fun digest(salt: String, password: String): String =
            MessageDigest.getInstance("SHA-256").digest((salt + password).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
    }
}
