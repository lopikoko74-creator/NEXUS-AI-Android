package ai.nexus.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusConversationContextTest {
    @Test
    fun formatsUserAndAssistantRolesInChronologicalOrder() {
        val result = NexusConversationContext.build(
            listOf(true to "Привет", false to "Здравствуй", true to "Как дела?")
        )
        assertTrue(result.indexOf("Пользователь: Привет") < result.indexOf("NEXUS: Здравствуй"))
        assertTrue(result.contains("Пользователь: Как дела?"))
    }

    @Test
    fun keepsOnlyNewestMessagesWhenCountIsLimited() {
        val result = NexusConversationContext.build(
            (1..6).map { true to "Сообщение $it" },
            maxMessages = 2
        )
        assertFalse(result.contains("Сообщение 1"))
        assertTrue(result.contains("Сообщение 5"))
        assertTrue(result.contains("Сообщение 6"))
    }

    @Test
    fun keepsNewestContentWithinCharacterBudget() {
        val result = NexusConversationContext.build(
            listOf(true to "Старое ".repeat(30), false to "Самое новое сообщение"),
            maxChars = 90
        )
        assertTrue(result.length <= 90)
        assertTrue(result.contains("Самое новое сообщение"))
    }

    @Test
    fun returnsEmptyForEmptyOrInvalidLimits() {
        assertEquals("", NexusConversationContext.build(emptyList()))
        assertEquals("", NexusConversationContext.build(listOf(true to "Текст"), maxMessages = 0))
        assertEquals("", NexusConversationContext.build(listOf(true to "Текст"), maxChars = 0))
    }
}
