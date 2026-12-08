package com.amaranto.data.update

/** Una versión nueva lista para instalar. */
data class UpdateOffer(
    /** Número de versión sin la «v», por ejemplo «0.9.0». */
    val version: String,
    val apkUrl: String,
    /** Lo nuevo de esa versión, en pocas líneas. */
    val changes: List<String>,
)

/** Una versión publicada y lo que trajo, para la pantalla de novedades. */
data class ReleaseNote(
    val version: String,
    /** Título corto de la versión, por ejemplo «Plantillas y texto». */
    val title: String,
    /** Fecha de publicación (AAAA-MM-DD); vacía si GitHub no la dio. */
    val date: String,
    val changes: List<String>,
)

/**
 * Lee la respuesta de la API de GitHub Releases («releases/latest») y compara versiones.
 * No usa librerías de JSON: solo necesita tres campos de texto.
 */
object ReleaseParser {

    private const val OfferChanges = 8
    private const val NoteChanges = 40
    private const val MaxChangeLength = 140

    /** La oferta que describe [json], o null si no es una versión instalable. */
    fun parse(json: String): UpdateOffer? {
        if (stringAt(json, "draft")?.isNotEmpty() == true) return null
        val tag = stringAt(json, "tag_name") ?: return null
        val version = tag.trim().removePrefix("v").removePrefix("V")
        if (versionParts(version) == null) return null
        val apk = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+)\"")
            .findAll(json).map { it.groupValues[1] }
            .firstOrNull { it.endsWith(".apk", ignoreCase = true) && it.startsWith("https://") }
            ?: return null
        return UpdateOffer(version, apk, changesIn(stringAt(json, "body").orEmpty(), OfferChanges))
    }

    /** Las versiones de la lista de releases de GitHub (la más nueva primero); lo ilegible se omite. */
    fun parseList(json: String): List<ReleaseNote> = objects(json).mapNotNull { item ->
        if (stringAt(item, "draft") == "true") return@mapNotNull null
        val tag = stringAt(item, "tag_name") ?: return@mapNotNull null
        val version = tag.trim().removePrefix("v").removePrefix("V")
        if (versionParts(version) == null) return@mapNotNull null
        val body = stringAt(item, "body").orEmpty()
        val title = Regex("<!--\\s*titulo:\\s*(.*?)\\s*-->").find(body)?.groupValues?.get(1)
            ?.removePrefix("Amaranto $version")?.trimStart(' ', '·', '-', '—')?.trim()
            .orEmpty()
        val date = stringAt(item, "published_at").orEmpty().take(10)
        ReleaseNote(version, title, date, changesIn(body, NoteChanges, complete = true))
    }

    /** Los objetos `{…}` de primer nivel de un arreglo JSON, respetando textos y anidación. */
    private fun objects(json: String): List<String> {
        val result = mutableListOf<String>()
        var depth = 0
        var start = -1
        var inString = false
        var i = 0
        while (i < json.length) {
            val c = json[i]
            when {
                inString -> if (c == '\\') i++ else if (c == '"') inString = false
                c == '"' -> inString = true
                c == '{' -> {
                    if (depth == 0) start = i
                    depth++
                }
                c == '}' && depth > 0 -> {
                    depth--
                    if (depth == 0 && start >= 0) result += json.substring(start, i + 1)
                }
            }
            i++
        }
        return result
    }

    /** Si [remote] es una versión más nueva que [local]. Lo que no se entiende no ofrece nada. */
    fun isNewer(remote: String, local: String): Boolean {
        val a = versionParts(remote.removePrefix("v")) ?: return false
        val b = versionParts(local.removePrefix("v")) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun versionParts(version: String): List<Int>? {
        // «0.9.0-beta» se compara por sus números.
        val parts = version.substringBefore('-').substringBefore('+').split('.')
        val numbers = parts.map { it.toIntOrNull() ?: return null }
        return numbers.takeIf { it.isNotEmpty() }
    }

    /** Las viñetas de las secciones de novedades; las de «Todavía no» se dejan fuera. */
    private fun changesIn(body: String, limit: Int, complete: Boolean = false): List<String> {
        val changes = mutableListOf<String>()
        var pending = true
        for (raw in body.lines()) {
            val line = raw.trim()
            if (line.startsWith("#")) {
                pending = !line.contains("Todavía no", ignoreCase = true) && !line.contains("🚧")
                continue
            }
            if (!pending || !(line.startsWith("- ") || line.startsWith("• ") || line.startsWith("* "))) continue
            val text = clean(line.drop(2), complete)
            if (text.isNotEmpty()) changes += text
            if (changes.size == limit) break
        }
        return changes
    }

    /**
     * Quita las marcas de Markdown. Con [complete] deja la viñeta entera (para leerla en Novedades);
     * si no, solo la primera frase y de largo razonable (para el aviso de actualización).
     */
    private fun clean(text: String, complete: Boolean): String {
        val plain = text.replace("**", "").replace("`", "").replace("__", "").trim()
        if (complete) return plain
        val sentence = plain.substringBefore(". ").trimEnd('.')
        return if (sentence.length <= MaxChangeLength) sentence else sentence.take(MaxChangeLength - 1).trimEnd() + "…"
    }

    /** El texto del primer campo [key] con valor de texto (o «true»/«false» como texto). */
    private fun stringAt(json: String, key: String): String? {
        val match = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(\"|true|false)").find(json) ?: return null
        if (match.groupValues[1] != "\"") return if (match.groupValues[1] == "true") "true" else ""
        val out = StringBuilder()
        var i = match.range.last + 1
        while (i < json.length) {
            val c = json[i]
            when {
                c == '"' -> return out.toString()
                c == '\\' && i + 1 < json.length -> {
                    i++
                    when (val e = json[i]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> Unit
                        'u' -> {
                            val code = json.substring(i + 1, minOf(i + 5, json.length)).toIntOrNull(16)
                            if (code != null) {
                                out.append(code.toChar())
                                i += 4
                            }
                        }
                        else -> out.append(e)
                    }
                }
                else -> out.append(c)
            }
            i++
        }
        return null
    }
}
