package ai.nexus.mobile

/**
 * Builds a shareable support report without exporting chat messages, saved knowledge,
 * model files, private storage paths, credentials, or account identifiers.
 */
object NexusDiagnosticReport {
    private const val MAX_LOG_LINES = 250
    private const val MAX_REPORT_CHARS = 32_000

    fun build(
        appVersion: String,
        androidVersion: String,
        device: String,
        modelLoaded: Boolean,
        operationBusy: Boolean,
        journal: String
    ): String {
        val safeLines = journal.lineSequence()
            .filter { it.isNotBlank() }
            .takeLast(MAX_LOG_LINES)
            .map(::redactLine)
            .toList()
        val errors = safeLines.count {
            it.contains("[ERROR]", true) ||
                it.contains("MODEL_ERROR", true) ||
                it.contains("INFERENCE_ERROR", true) ||
                it.contains("FAILED", true) ||
                it.contains("не удалось", true)
        }
        val safeJournal = safeLines.joinToString("\n").takeLast(MAX_REPORT_CHARS / 2)
            .ifBlank { "Журнал пока пуст." }

        return buildString {
            appendLine("NEXUS — диагностический отчёт")
            appendLine("Формат: 1")
            appendLine("Версия приложения: ${redactLine(appVersion).take(80)}")
            appendLine("Система: ${redactLine(androidVersion).take(100)}")
            appendLine("Устройство: ${redactLine(device).take(100)}")
            appendLine("Локальная модель загружена: ${if (modelLoaded) "да" else "нет"}")
            appendLine("Приложение выполняет операцию: ${if (operationBusy) "да" else "нет"}")
            appendLine("Записей в отчёте: ${safeLines.size}")
            appendLine("Возможных ошибок по журналу: $errors")
            appendLine()
            appendLine("=== ТЕХНИЧЕСКИЙ ЖУРНАЛ ===")
            append(safeJournal)
            appendLine()
            appendLine()
            appendLine("=== ПРИВАТНОСТЬ ===")
            appendLine("Переписка и сохранённые знания не экспортировались. Файл модели и содержимое модели не экспортировались.")
            appendLine("Личные пути, email-адреса, URL и похожие на секреты значения скрыты автоматически.")
            appendLine("Отчёт сформирован локально. Ничего не отправлялось автоматически.")
        }.take(MAX_REPORT_CHARS)
    }

    internal fun redactLine(value: String): String {
        var safe = value.replace(Regex("[\\r\\n\\t]+"), " ").take(1_000)
        safe = safe.replace(Regex("""(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+"""), "$1[СКРЫТО]")
        safe = safe.replace(
            Regex("""(?i)((?:api[_-]?key|access[_-]?token|refresh[_-]?token|password|passwd|secret)\\s*[:=]\\s*)[^\\s,;]+"""),
            "$1[СКРЫТО]"
        )
        safe = safe.replace(Regex("""[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}""", RegexOption.IGNORE_CASE), "[EMAIL СКРЫТ]")
        safe = safe.replace(
            Regex("""(?i)(/data/(?:user|user_de|data)/[^\\s]+|/storage/emulated/\\d+/[^\\s]+|/sdcard/[^\\s]+|[A-Z]:\\\\Users\\\\[^\\\\\\s]+(?:\\\\[^\\s]*)?)"""),
            "[ЛИЧНЫЙ ПУТЬ СКРЫТ]"
        )
        safe = safe.replace(Regex("""https?://[^\\s]+""", RegexOption.IGNORE_CASE), "[URL СКРЫТ]")
        return safe
    }
}
