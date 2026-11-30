package ai.nexus.mobile

/**
 * Converts known runtime failures into honest, actionable Russian explanations.
 * Suspected causes are presented as possibilities, never as established facts.
 */
enum class NexusFailureKind {
    MODEL_NOT_LOADED, MODEL_LOAD_FAILED, PERMISSION_REQUIRED,
    COMMAND_NOT_UNDERSTOOD, ACTION_NOT_SUPPORTED, NETWORK_UNAVAILABLE,
    STORAGE_UNAVAILABLE, UNKNOWN
}

data class NexusFailureExplanation(
    val title: String,
    val whatHappened: String,
    val possibleCauses: List<String>,
    val suggestedFixes: List<String>,
    val canRetry: Boolean,
    val technicalCode: String? = null
)

object NexusFailureExplainer {
    fun explain(
        kind: NexusFailureKind,
        technicalCode: String? = null,
        verifiedDetail: String? = null
    ): NexusFailureExplanation {
        val detail = verifiedDetail?.trim()?.takeIf(String::isNotEmpty)?.take(240)
        val content = when (kind) {
            NexusFailureKind.MODEL_NOT_LOADED -> Content(
                "Модель ещё не загружена",
                "Я пока не могу отвечать с помощью языковой модели: она не загружена в память устройства.",
                listOf("Модель ещё не выбрана или загрузка не запускалась."),
                listOf("Открой раздел моделей.", "Выбери файл модели и нажми «Загрузить»."),
                true
            )
            NexusFailureKind.MODEL_LOAD_FAILED -> Content(
                "Не получилось загрузить модель",
                "Я попытался открыть файл модели, но загрузка завершилась неудачно." +
                    (detail?.let { " Подробности: $it" } ?: ""),
                listOf("Файл может быть повреждён или скопирован не полностью.", "Модели может не хватать свободной памяти."),
                listOf("Проверь, что файл полностью скопирован.", "Освободи память и попробуй снова.", "Если ошибка повторится, сохрани технический отчёт."),
                true
            )
            NexusFailureKind.PERMISSION_REQUIRED -> Content(
                "Мне не хватает разрешения",
                "Для этого действия Android должен предоставить приложению дополнительный доступ.",
                listOf("Разрешение ещё не выдано или было отозвано в настройках Android."),
                listOf("Открой настройки приложения NEXUS.", "Выдай необходимое разрешение.", "Вернись в NEXUS и повтори действие."),
                true
            )
            NexusFailureKind.COMMAND_NOT_UNDERSTOOD -> Content(
                "Я не совсем понял команду",
                "Я получил твоё сообщение, но пока не смог надёжно определить, что именно нужно сделать.",
                listOf("Фраза может иметь несколько значений.", "Мне может не хватать примера такой команды."),
                listOf("Скажи ту же команду другими словами.", "Добавь название приложения или ожидаемый результат.", "Покажи правильный пример — я смогу сохранить его после подтверждения."),
                true
            )
            NexusFailureKind.ACTION_NOT_SUPPORTED -> Content(
                "Я пока не умею это делать",
                "В моей текущей версии нет проверенного способа выполнить это действие. Я не буду делать вид, что задача выполнена.",
                listOf("Для этой функции ещё не реализован исполнитель или безопасный сценарий."),
                listOf("Опиши, какого результата ты ожидаешь.", "Эту возможность нужно реализовать и проверить в обновлении."),
                false
            )
            NexusFailureKind.NETWORK_UNAVAILABLE -> Content(
                "Не удалось связаться с сетью",
                "Сейчас мне не удалось связаться с нужным сетевым ресурсом. Локальные функции могут продолжать работать.",
                listOf("На устройстве может отсутствовать интернет.", "Удалённый ресурс может быть временно недоступен."),
                listOf("Проверь подключение к интернету.", "Попробуй ещё раз немного позже."),
                true
            )
            NexusFailureKind.STORAGE_UNAVAILABLE -> Content(
                "Не удалось получить доступ к файлу",
                "Я не смог прочитать или сохранить нужный файл.",
                listOf("Файл мог быть перемещён или удалён.", "У приложения может не быть доступа к расположению.", "В хранилище может не хватать места."),
                listOf("Проверь, существует ли файл.", "Выбери его заново через системное окно Android.", "Проверь свободное место."),
                true
            )
            NexusFailureKind.UNKNOWN -> Content(
                "Я столкнулся с непонятной проблемой",
                "Я знаю, что действие не удалось, но пока не могу достоверно определить причину. Я не стану придумывать объяснение.",
                listOf("Причина пока не определена."),
                listOf("Повтори действие один раз.", "Если проблема останется, сохрани технический отчёт для разбора."),
                true
            )
        }
        return NexusFailureExplanation(
            title = content.title,
            whatHappened = content.whatHappened,
            possibleCauses = content.causes,
            suggestedFixes = content.fixes,
            canRetry = content.canRetry,
            technicalCode = technicalCode?.take(100)
        )
    }

    private data class Content(
        val title: String, val whatHappened: String,
        val causes: List<String>, val fixes: List<String>, val canRetry: Boolean
    )
}

/** A failure is eligible for training only after its fix has been verified. */
enum class NexusIncidentStatus { DETECTED, EXPLAINED, RESOLVED, UNRESOLVED }

data class NexusVerifiedLearningExample(
    val failureKind: NexusFailureKind,
    val userCorrection: String,
    val verifiedResolution: String,
    val verifiedAtEpochMs: Long
)

object NexusLearningGate {
    fun createExample(
        status: NexusIncidentStatus,
        failureKind: NexusFailureKind,
        userCorrection: String,
        verifiedResolution: String,
        verifiedAtEpochMs: Long
    ): NexusVerifiedLearningExample? {
        if (status != NexusIncidentStatus.RESOLVED) return null
        if (userCorrection.isBlank() || verifiedResolution.isBlank()) return null
        return NexusVerifiedLearningExample(
            failureKind, userCorrection.trim(), verifiedResolution.trim(), verifiedAtEpochMs
        )
    }
}
