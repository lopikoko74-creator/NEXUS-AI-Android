package ai.nexus.mobile

/**
 * Builds a bounded transcript from recent chat turns.
 * The current user message is intentionally supplied separately by the caller.
 */
object NexusConversationContext {
    fun build(
        history: List<Pair<Boolean, String>>,
        maxMessages: Int = 8,
        maxChars: Int = 2_800
    ): String {
        if (maxMessages <= 0 || maxChars <= 0 || history.isEmpty()) return ""
        val selected = history.asReversed()
            .asSequence()
            .filter { it.second.isNotBlank() }
            .take(maxMessages)
            .toList()
            .asReversed()
        if (selected.isEmpty()) return ""

        val output = StringBuilder("Недавняя переписка (сначала старые сообщения):\n")
        val kept = mutableListOf<String>()
        for ((fromUser, rawText) in selected) {
            val role = if (fromUser) "Пользователь" else "NEXUS"
            val clean = rawText.trim().replace(Regex("\\s+"), " ")
            val entry = "$role: $clean"
            kept.add(entry)
        }

        // Preserve the newest turns when the transcript exceeds the character budget.
        val bounded = mutableListOf<String>()
        var remaining = maxChars - output.length
        for (entry in kept.asReversed()) {
            if (remaining <= 0) break
            val clipped = if (entry.length <= remaining) entry else {
                if (remaining < 24) break
                entry.take(remaining - 1) + "…"
            }
            bounded.add(clipped)
            remaining -= clipped.length + 1
        }
        if (bounded.isEmpty()) return ""
        output.append(bounded.asReversed().joinToString("\n"))
        return output.toString().trim()
    }
}
