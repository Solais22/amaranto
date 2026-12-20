package com.amaranto.data.documents

import android.content.Context

/**
 * Documentos que llegaron de otra app («Abrir con Amaranto» desde Drive, el correo o un gestor de
 * archivos). Mientras estén marcados se abren solo para leer: para editarlos hay que aceptar que se
 * trabaja con la copia que guarda Amaranto. El archivo original nunca se modifica.
 */
class ExternalOrigins(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(File, Context.MODE_PRIVATE)

    /** Los documentos marcados. */
    fun all(): Set<String> = preferences.getStringSet(Key, emptySet()).orEmpty().toSet()

    fun isMarked(id: String): Boolean = id in all()

    fun mark(id: String) = save(all() + id)

    /** Ya se aceptó editar la copia: el documento deja de estar protegido. */
    fun clear(id: String) = save(all() - id)

    private fun save(ids: Set<String>) {
        preferences.edit().putStringSet(Key, ids).apply()
    }

    private companion object {
        const val File = "origenes_externos"
        const val Key = "documentos"
    }
}
