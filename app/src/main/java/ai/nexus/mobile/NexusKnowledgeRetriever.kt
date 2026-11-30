package ai.nexus.mobile

/**
 * Selects only locally taught notes that are relevant to the current request.
 * This is retrieval from app storage, not model training.
 */
object NexusKnowledgeRetriever {
    private val tokenPattern = Regex("[a-zа-яё0-9]{3,}")

    fun buildContext(
        query: String,
        notes: List<Pair<String, String>>,
        maxItems: Int = 5,
        maxChars: Int = 2_400
    ): String {
        if (query.isBlank() || notes.isEmpty() || maxItems <= 0 || maxChars <= 0) return ""
        val queryTokens = tokenPattern.findAll(query.lowercase())
            .map { it.value }
            .toSet()
        if (queryTokens.isEmpty()) return ""

        val ranked = notes.mapIndexedNotNull { index, note ->
            val titleTokens = tokenPattern.findAll(note.first.lowercase()).map { it.value }.toSet()
            val bodyTokens = tokenPattern.findAll(note.second.lowercase()).map { it.value }.toSet()
            val score = queryTokens.count { it in titleTokens } * 3 +
                queryTokens.count { it in bodyTokens }
            if (score == 0) null else Triple(score, index, note)
        }.sortedWith(compareByDescending<Triple<Int, Int, Pair<String, String>>> { it.first }
            .thenBy { it.second })
            .take(maxItems)

        if (ranked.isEmpty()) return ""
        val output = StringBuilder("Релевантные заметки, сохранённые пользователем локально:\n")
        for ((_, _, note) in ranked) {
            val entry = "- ${note.first.trim()}: ${note.second.trim()}\n"
            if (output.length + entry.length > maxChars) break
            output.append(entry)
        }
        return if (output.length == "Релевантные заметки, сохранённые пользователем локально:\n".length) "" else output.toString().trim()
    }
}
