package ai.nexus.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class NexusResponseSanitizerTest {
    @Test
    fun removesCompleteThinkBlockAndKeepsFinalAnswer() {
        assertEquals("Привет! Чем помочь?", NexusResponseSanitizer.sanitize("<think>Служебное рассуждение</think>Привет! Чем помочь?"))
    }

    @Test
    fun removesUnclosedThinkBlockAfterInterruptedGeneration() {
        assertEquals("Ответ до блока", NexusResponseSanitizer.sanitize("Ответ до блока<think>незавершённое рассуждение"))
    }

    @Test
    fun matchesThinkTagsWithoutCaseSensitivity() {
        assertEquals("Готово", NexusResponseSanitizer.sanitize("<THINK>internal</THINK>Готово"))
    }

    @Test
    fun leavesOrdinaryTextAndBlankOutputAlone() {
        assertEquals("Обычный <текст> без служебного блока", NexusResponseSanitizer.sanitize("Обычный <текст> без служебного блока"))
        assertEquals("", NexusResponseSanitizer.sanitize("  "))
    }
}
