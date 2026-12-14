package com.apps.kinety_mobile.platform

/**
 * Búsqueda tolerante: sin distinguir mayúsculas ni tildes («accion» encuentra «Acción»).
 */
private val Accents = mapOf(
    'á' to 'a', 'à' to 'a', 'ä' to 'a', 'â' to 'a', 'ã' to 'a',
    'é' to 'e', 'è' to 'e', 'ë' to 'e', 'ê' to 'e',
    'í' to 'i', 'ì' to 'i', 'ï' to 'i', 'î' to 'i',
    'ó' to 'o', 'ò' to 'o', 'ö' to 'o', 'ô' to 'o', 'õ' to 'o',
    'ú' to 'u', 'ù' to 'u', 'ü' to 'u', 'û' to 'u',
    'ñ' to 'n', 'ç' to 'c'
)

/** Minúsculas y sin tildes. Conserva la longitud, así los índices sirven para resaltar el texto original. */
fun normalizeForSearch(text: String): String {
    val lower = text.lowercase()
    if (lower.length != text.length) return text.map { c -> c.lowercaseChar().let { Accents[it] ?: it } }.joinToString("")
    return buildString(lower.length) { lower.forEach { append(Accents[it] ?: it) } }
}

/** true si [text] contiene [query], sin importar mayúsculas ni tildes. Una consulta vacía coincide siempre. */
fun matchesSearch(text: String, query: String): Boolean {
    val q = normalizeForSearch(query.trim())
    if (q.isEmpty()) return true
    return normalizeForSearch(text).contains(q)
}

/** Rangos donde aparece [query] dentro de [text], para resaltarlos. */
fun searchMatchRanges(text: String, query: String): List<IntRange> {
    val q = normalizeForSearch(query.trim())
    if (q.isEmpty()) return emptyList()
    val t = normalizeForSearch(text)
    val ranges = mutableListOf<IntRange>()
    var from = 0
    while (true) {
        val idx = t.indexOf(q, from)
        if (idx < 0) break
        ranges += idx until idx + q.length
        from = idx + q.length
    }
    return ranges
}
