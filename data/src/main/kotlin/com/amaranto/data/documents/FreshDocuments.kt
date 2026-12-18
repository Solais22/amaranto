package com.amaranto.data.documents

import java.util.concurrent.ConcurrentHashMap

/**
 * Los documentos recién creados desde Inicio, Plantillas o Biblioteca. Se abren listos para
 * escribir; todos los demás se abren en solo lectura, hasta que se toca Editar.
 */
object FreshDocuments {
    private val ids: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun mark(id: String) {
        ids.add(id)
    }

    /** Si [id] es recién creado. Solo responde que sí una vez. */
    fun consume(id: String): Boolean = ids.remove(id)
}
