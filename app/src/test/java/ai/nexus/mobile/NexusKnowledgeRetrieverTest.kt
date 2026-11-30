package ai.nexus.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusKnowledgeRetrieverTest {
    @Test
    fun returnsMatchingLocallyTaughtNote() {
        val context = NexusKnowledgeRetriever.buildContext(
            "Какой у меня основной телефон?",
            listOf("Основной телефон" to "POCO F6, Android 16")
        )
        assertTrue(context.contains("POCO F6"))
    }

    @Test
    fun ranksTitleMatchesAboveBodyOnlyMatches() {
        val context = NexusKnowledgeRetriever.buildContext(
            "мой основной телефон",
            listOf(
                "Заметка" to "Основной телефон пользователя POCO F6",
                "Основной телефон" to "POCO F6"
            )
        )
        assertTrue(context.indexOf("Основной телефон:") < context.indexOf("Заметка:"))
    }

    @Test
    fun excludesUnrelatedNotes() {
        val context = NexusKnowledgeRetriever.buildContext(
            "основной телефон",
            listOf("Рецепт" to "Тесто и мука", "Основной телефон" to "POCO F6")
        )
        assertTrue(context.contains("POCO F6"))
        assertTrue(!context.contains("Рецепт"))
    }

    @Test
    fun matchesRussianWordInflections() {
        val context = NexusKnowledgeRetriever.buildContext(
            "что находится в телефоне?",
            listOf("Основной телефон" to "POCO F6")
        )
        assertTrue(context.contains("POCO F6"))
    }

    @Test
    fun oversizedTopMatchDoesNotHideShorterRelevantNote() {
        val context = NexusKnowledgeRetriever.buildContext(
            "основной телефон",
            listOf(
                "Основной телефон" to "Очень длинное описание ".repeat(20),
                "Телефон" to "POCO F6"
            ),
            maxChars = 140
        )
        assertTrue(context.length <= 140)
        assertTrue(context.contains("POCO F6"))
    }

    @Test
    fun returnsEmptyWhenNothingMatches() {
        assertEquals(
            "",
            NexusKnowledgeRetriever.buildContext("погода", listOf("Телефон" to "POCO F6"))
        )
    }

    @Test
    fun respectsMaximumNumberOfEntries() {
        val notes = (1..8).map { "Телефон $it" to "Модель POCO F$it" }
        val context = NexusKnowledgeRetriever.buildContext("телефон модель", notes, maxItems = 3)
        assertEquals(3, context.lines().count { it.startsWith("- ") })
    }
}
