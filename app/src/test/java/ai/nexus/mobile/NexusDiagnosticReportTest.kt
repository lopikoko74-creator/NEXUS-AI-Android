package ai.nexus.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusDiagnosticReportTest {
    @Test
    fun reportContainsUsefulRuntimeContextAndJournalButNoChatContent() {
        val report = NexusDiagnosticReport.build(
            appVersion = "0.5.0",
            androidVersion = "Android 16 (SDK 36)",
            device = "POCO F6",
            modelLoaded = true,
            operationBusy = false,
            journal = "2026-11-30 [MODEL] Model loaded\n2026-11-30 [INFERENCE_ERROR] Local inference failed: IllegalStateException"
        )

        assertTrue(report.contains("POCO F6"))
        assertTrue(report.contains("Локальная модель загружена: да"))
        assertTrue(report.contains("INFERENCE_ERROR"))
        assertFalse(report.contains("Переписка:"))
        assertTrue(report.contains("не экспортировались"))
    }

    @Test
    fun reportRedactsCredentialsEmailsPathsAndUrls() {
        val report = NexusDiagnosticReport.build(
            appVersion = "1",
            androidVersion = "Android",
            device = "Device",
            modelLoaded = false,
            operationBusy = false,
            journal = "token=abc123 user@mail.example /storage/emulated/0/private/file.gguf https://example.com/?token=secret"
        )

        assertFalse(report.contains("abc123"))
        assertFalse(report.contains("user@mail.example"))
        assertFalse(report.contains("/storage/emulated/0"))
        assertFalse(report.contains("https://example.com"))
        assertTrue(report.contains("[СКРЫТО]"))
        assertTrue(report.contains("[ЛИЧНЫЙ ПУТЬ СКРЫТ]"))
        assertTrue(report.contains("[URL СКРЫТ]"))
    }

    @Test
    fun reportIsBoundedEvenWhenJournalIsHuge() {
        val report = NexusDiagnosticReport.build(
            appVersion = "1",
            androidVersion = "Android",
            device = "Device",
            modelLoaded = false,
            operationBusy = false,
            journal = (1..2_000).joinToString("\n") { "entry-$it" }
        )

        assertTrue(report.length <= 32_000)
    }
}
