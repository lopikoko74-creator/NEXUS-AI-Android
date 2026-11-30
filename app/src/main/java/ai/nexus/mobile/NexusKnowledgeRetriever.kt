package ai.nexus.mobile

/**
 * Selects only locally taught notes that are relevant to the current request.
 * This is retrieval from app storage, not model training.
 */
object NexusKnowledgeRetriever {
    private val tokenPattern = Regex("[a-zа-яё0-9]{3,}")
    private val suffixes = listOf(
        "иями", "ями", "ами", "ого", "ему", "ому", "ыми", "ими",
        "его", "ее", "ие", "ые", "ая", "яя", "ую", "юю",
        "ых", "их", "ам", "ям", "ом", "ем", "ах", "ях",
        "ов", "ев", "ей", "ой", "ый", "ий", "ая", "яя",
        "а", "я", "ы", "и", "у", "ю", "е"
    ).distinct().sortedByDescending { it.length }

    private fun tokens(value: String): Set<String> =
        tokenPattern.findAll(value.lowercase())
            .map { match ->
                val token = match.value
                val suffix = suffixes.firstOrNull { token.endsWith(it) && token.length - it.length >= 4 }
                if (suffix == null) token else token.dropLast(suffix.length)
            }
            .toSet()

    fun buildContext(
        query: String,
        notes: List<Pair<String, String>>,
        maxItems: Int = 5,
        maxChars: Int = 2_400
    ): String {
        if (query.isBlank() || notes.isEmpty() || maxItems <= 0 || maxChars <= 0) return ""
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return ""

        val ranked = notes.mapIndexedNotNull { index, note ->
            val titleTokens = tokens(note.first)
            val bodyTokens = tokens(note.second)
            val score = queryTokens.count { it in titleTokens } * 3 +
                queryTokens.count { it in bodyTokens }
            if (score == 0) null else Triple(score, index, note)
        }.sortedWith(compareByDescending<Triple<Int, Int, Pair<String, String>>> { it.first }
            .thenBy { it.second })
            .take(maxItems)

        if (ranked.isEmpty()) return ""
        val output = StringBuilder("Релевантные заметки, сохранённые пользователем локально:\n")
        for ((rankIndex, rankedNote) in ranked.withIndex()) {
            val note = rankedNote.third
            val entry = "- ${note.first.trim()}: ${note.second.trim()}\n"
            val remaining = maxChars - output.length
            if (entry.length <= remaining) {
                output.append(entry)
            } else if (rankIndex == ranked.lastIndex && remaining >= 48) {
                // Clip only the final match; earlier oversized notes must not hide shorter matches.
                output.append(entry.take(remaining - 1)).append("…")
            }
        }
        return if (output.length == "Релевантные заметки, сохранённые пользователем локально:\n".length) "" else output.toString().trim()
    }
}
