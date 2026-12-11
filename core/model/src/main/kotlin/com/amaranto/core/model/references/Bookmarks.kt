package com.amaranto.core.model.references

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.edit.normalized
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange

/**
 * Marcadores: un nombre puesto sobre un tramo de texto del cuerpo, para volver a él o citar su
 * página. El nombre se guarda en las anotaciones del texto, así que viaja con él al editar.
 */
object Bookmarks {
    const val MaxNameLength = 40

    /** Prefijo de los marcadores ocultos que Amaranto pone en los títulos (y que Word también usa). */
    const val AutoPrefix = "_Toc"

    /** Un marcador: su nombre y dónde empieza. */
    data class Entry(val name: String, val position: DocPosition)

    /** El nombre limpio (sin espacios sobrantes ni saltos) o null si no sirve. */
    fun clean(raw: String): String? = cleanAny(raw)?.takeIf { !isHidden(it) }

    /** Como [clean], pero admite también los nombres ocultos (los que empiezan por «_»). */
    fun cleanAny(raw: String): String? {
        val name = raw.trim().replace(Regex("\\s+"), " ")
        return name.takeIf { it.isNotEmpty() && it.length <= MaxNameLength }
    }

    /** Los marcadores propios del programa (títulos del índice) no se ofrecen a la persona. */
    fun isHidden(name: String): Boolean = name.startsWith("_")

    /** Todos los marcadores del cuerpo, en orden de lectura. */
    fun list(document: Document, includeHidden: Boolean = false): List<Entry> {
        val result = ArrayList<Entry>()
        val seen = HashSet<String>()
        for (index in 0 until document.blockCount) {
            val paragraph = document.block(index) as? Paragraph ?: continue
            var offset = 0
            for (run in paragraph.runs) {
                val name = run.annotations.bookmark
                if (name != null && (includeHidden || !isHidden(name)) && seen.add(name)) result.add(Entry(name, DocPosition(index, offset)))
                offset += run.length
            }
        }
        return result
    }

    /** Dónde empieza el marcador [name], o null si no existe. */
    fun find(document: Document, name: String): DocPosition? =
        list(document, includeHidden = true).firstOrNull { it.name == name }?.position

    /**
     * Pone el marcador [name] sobre el texto de [range] (un solo párrafo del cuerpo). Si el nombre
     * ya estaba en otro sitio, se mueve. Devuelve null si el rango está vacío o no es válido.
     */
    fun set(document: Document, range: DocRange, name: String): Document? {
        val clean = clean(name) ?: return null
        val r = range.normalized()
        if (r.start.cell != null || r.end.cell != null || r.start.blockIndex != r.end.blockIndex) return null
        if (r.start.offset >= r.end.offset) return null
        val base = remove(document, clean)
        val paragraph = base.block(r.start.blockIndex) as? Paragraph ?: return null
        val marked = paragraph.mapRuns(r.start.offset, r.end.offset) { run ->
            run.copy(annotations = run.annotations.copy(bookmark = clean))
        }
        return base.replaceBlock(r.start.blockIndex, marked)
    }

    /** Quita el marcador [name] (el texto se queda). El mismo documento si no existía. */
    fun remove(document: Document, name: String): Document {
        var result = document
        for (index in 0 until document.blockCount) {
            val paragraph = document.block(index) as? Paragraph ?: continue
            if (paragraph.runs.none { it.annotations.bookmark == name }) continue
            val cleared = paragraph.copy(
                runs = paragraph.runs.map { run ->
                    if (run.annotations.bookmark != name) run else run.copy(annotations = run.annotations.copy(bookmark = null))
                },
            )
            result = result.replaceBlock(index, cleared)
        }
        return result
    }
}
