package ai.nexus.mobile

/**
 * Removes model-internal reasoning markers before assistant text is shown or persisted.
 * This is a presentation safeguard, not a guarantee for every model-specific format.
 */
object NexusResponseSanitizer {
    private val completeThinkBlock = Regex("<think(?:\\s[^>]*)?>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE)
    private val openingThinkTag = Regex("<think(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE)
    private val closingThinkTag = Regex("</think>", RegexOption.IGNORE_CASE)

    fun sanitize(raw: String): String {
        if (raw.isBlank()) return ""
        var result = completeThinkBlock.replace(raw, "")
        // If generation was cut off before </think>, never expose the unfinished block.
        val unfinished = openingThinkTag.find(result)
        if (unfinished != null) result = result.substring(0, unfinished.range.first)
        result = closingThinkTag.replace(result, "")
        return result.trim()
    }
}
