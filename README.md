# NEXUS AI — Android

Локальный AI-агент для Android 16. Целевое устройство: POCO F6 (ARM64).

## Принцип NEXUS: честность и объяснение ошибок

NEXUS должен говорить, когда он чего-то не знает, не понял команду или не смог выполнить действие. Вместо одного технического кода он объясняет, что пытался сделать, что не получилось, что известно достоверно, какие причины лишь возможны и как попробовать исправить проблему.

Основа человеко-понятной диагностики находится в `NexusFailureExplainer.kt`; существующий локальный технический журнал — в `NexusDiagnostics.kt`. Архитектурные правила описаны в [NEXUS Self-Diagnostics](docs/NEXUS_SELF_DIAGNOSTICS.md).

В чате есть кнопка **«Логи»** с иконкой диагностики. Она собирает диагностический отчёт с версией приложения, Android/устройством, состоянием локальной модели и последними техническими событиями. Отчёт можно скопировать или передать через системное меню Android (например, в ChatGPT). Переписка, сохранённые знания и GGUF не экспортируются; перед отправкой скрываются похожие на секреты значения, email, URL и личные пути. Передача происходит только после нажатия пользователя.

Важно: запись ошибки в память не означает обучение весов нейросети. Инцидент становится обучающим примером только после подтверждения успешного исправления. Обучение собственных весов проводится отдельно, с оценкой качества, версиями checkpoints и возможностью отката.

## Personal AI messenger — first implementation

The app launcher now opens the Telegram-inspired NEXUS chat screen:
- Russian-first dark messenger layout with original NEXUS identity.
- Chat history persisted locally in app-private SharedPreferences.
- “Teach NEXUS” dialog for explicitly saving facts, rules, and notes.
- Local knowledge list with text search and timestamps.
- The chat is connected to the on-device llama.cpp runtime and uses free-form natural-language generation.
- Chat history and explicitly taught notes are stored locally. Before each reply, a bounded local keyword retriever adds only notes relevant to the current question to the on-device prompt; unrelated notes are excluded. This is retrieval from local storage, not automatic training of model weights.
- The last eight non-empty chat turns are added as a bounded conversation transcript, preserving user/assistant roles and prioritizing the newest turns when the character budget is reached.
- GGUF import reports streamed copy progress, then native loader progress in the chat status line; copying does not load the multi-GB model into Java heap memory.
- If the model is missing or fails, NEXUS reports the failure instead of inventing an answer.
- Existing voice/agent screen remains in the project as an internal activity while the messenger is the default home.

This is an early local-chat implementation, not yet a finished autonomous assistant. Device-side performance and model compatibility still require validation on the POCO F6.

## Реализовано в текущей ветке

- Jetpack Compose launcher UI.
- Однократный выбор GGUF с телефона через Android Storage Access Framework.
- Потоковое копирование GGUF во внутреннее хранилище приложения (`files/models`) с проверкой заголовка и свободного места.
- Во время потокового импорта свободное место проверяется относительно уже прочитанного блока данных (без ложного отказа на EOF); при известном размере источника проверяется полнота копии.
- Автоматическое восстановление пути и загрузка сохранённой модели при запуске чата; повторный импорт после обычного обновления APK не требуется.
- Модель хранится на телефоне в приватных данных приложения, не в Git-репозитории. После удаления приложения Android удалит и эту копию.
- Нативная сборка llama.cpp через CMake/NDK; исходник llama.cpp зафиксирован на commit `ad9d9e8f50e6ff9a6bfbbdd3aef6d74a8428cf4e`.
- JNI bridge для инициализации llama.cpp, загрузки GGUF, локальной генерации токенов, применения GGUF chat template и выгрузки модели из RAM.
- Раздельные режимы генерации: свободный естественный язык для чата и JSON grammar-constrained decoding только для планировщика действий агента.
- Ограниченный профиль чат-инференса для мобильного устройства: до 160 новых токенов на ответ и watchdog на 60 секунд; по тайм-ауту отдельная coroutine выставляет native cancellation flag, не ожидая возврата блокирующего JNI-вызова.
- `VoiceAliasResolver`: нормализация разговорных названий и падежных форм приложений (например, «телега», «телегу», «телеграмм» → `Telegram`; «ватсап» → `WhatsApp`; «ютуб» → `YouTube`).
- `AppCommandParser`: разбор ограниченных команд открытия приложений на русском языке.
- `InstalledAppLauncher`: поиск установленных приложений по отображаемому имени и запуск через Android launcher intent.
- В интерфейсе добавлена текстовая консоль проверки команд: «Открой телегу», «Запусти ватсап», «Перейди в ютуб».
- Первоначальный импорт GGUF выполняется один раз через системный выбор файла; далее чат автоматически находит и загружает приватную копию при запуске.
- Замена модели транзакционная: NEXUS сохраняет предыдущую копию, пока новая не загрузилась; при ошибке пытается восстановить прежнюю модель. После успешной замены предыдущая GGUF-копия также сохраняется как резервная: автоматическая очистка старых моделей отключена, чтобы не потерять рабочую модель.
- В основном экране сохранены ручные элементы управления загрузкой и выгрузкой GGUF.
- Сборка ограничена ABI `arm64-v8a`.
- AccessibilityService зарегистрирован; чтение окон по умолчанию не выполняется.
- Типизированная модель действий и fail-closed policy. Ввод и нажатия требуют подтверждения; отправка сообщений, звонки, удаление и покупки заблокированы до появления проверенных исполнителей.

## Пока не реализовано

- Wake-word detector «NEXUS».
- Локальное распознавание речи (ASR) и синтез речи (TTS).
- Подключение текстового парсера и словаря к ASR → разбор намерения → выбор приложения; сейчас парсер можно проверить вручную через поле команды.
- Диспетчер голосовых подтверждений и полноценное выполнение действий.
- Microphone foreground service.

Это промежуточная инженерная сборка, а не готовый автономный голосовой агент. Нативную загрузку модели необходимо проверить на реальном POCO F6; расход RAM зависит от размера, квантования и контекста модели.

## Рекомендуемый стартовый профиль

Текущая проверенная пользователем модель: **Qwen3.5-4B-Q4_K_M.gguf**; её производительность на POCO F6 пока не подтверждена. Кандидат для ускоренного режима: **Qwen3-1.7B Q4_K_M GGUF**. Предыдущие GGUF сохраняются на устройстве после замены, чтобы можно было вернуться к прежней модели. Целевая архитектура — гибридная: компактная модель для быстрых повседневных задач и 4B для сложных запросов; автоматическая маршрутизация пока не реализована. Подробности: [NEXUS Model Strategy](docs/NEXUS_MODEL_STRATEGY.md).

## Установка обновлений APK — важно

Для обновления поверх установленного NEXUS Android требует одновременно:
- неизменный `applicationId = ai.nexus.mobile`;
- подпись тем же сертификатом, которым подписана установленная версия;
- `versionCode` новой сборки строго выше установленного.

Не меняй `applicationId` и не генерируй новый release keystore для каждого релиза. Храни один постоянный keystore в защищённом месте и передавай его CI только через GitHub Actions Secrets:
`NEXUS_KEYSTORE_BASE64`, `NEXUS_STORE_PASSWORD`, `NEXUS_KEY_ALIAS`, `NEXUS_KEY_PASSWORD`.

Release-сборка теперь должна завершаться ошибкой, если постоянная подпись не настроена. Это предотвращает публикацию APK, который Android не сможет установить как обновление поверх текущей версии. Артефакт `nexus-ai-debug-ci-only` предназначен только для CI-проверок: его подпись не является постоянной и не гарантирует обновление предыдущего APK.

Если на телефоне уже установлена сборка, подписанная другим ключом, Android всё равно отклонит обновление. Потребуется один раз перейти на APK, подписанный тем же ключом, либо удалить старую версию (это может удалить её данные). Само приложение не может обойти проверку подписи Android.

## Сборка

CI использует JDK 17, Android SDK 36, NDK 27.2.12479018, CMake 3.22.1 и Gradle 8.11.1.

Выходной файл: `app/build/outputs/apk/debug/app-debug.apk`.

## Безопасность

LLM не получает доступ к произвольному shell-коду. Любое действие должно проходить через типизированную модель и policy gate. Внешние, финансовые и потенциально необратимые действия должны требовать явного подтверждения пользователя.

## Offline unknown-command agent loop

When the deterministic command parser cannot resolve a request, NEXUS can pass it to the locally loaded GGUF model through llama.cpp. The model's own GGUF chat template is applied when available. Agent requests use structured mode with constrained JSON decoding; ordinary chat explicitly disables the action grammar and generates natural-language replies.

The agent uses a bounded observe-plan-act loop (up to ten executed actions per task):
1. Include the current visible accessibility labels as initial context.
2. Ask the local model for one immediate typed action.
3. Validate the JSON response and reject unknown action types or invalid parameters.
4. Execute only allow-listed Android operations.
5. Capture a bounded snapshot of the visible screen and feed the result back to the model.
6. Re-plan after failures or intermediate steps, with duplicate-action detection and a ten-step ceiling.
7. Stop on completion, unsupported requests, invalid output after bounded repair attempts, or a required user confirmation.

Supported model actions are opening an installed app, tapping an exact visible label, entering text into the focused editable field, going back, scrolling, waiting briefly for a screen transition, answering, and reporting completion/unsupported. Taps and text entry require explicit confirmation. Arbitrary shell commands, scripts, and unrestricted intents are never executable model actions. There are no dedicated send/call/delete/purchase tools; any UI sequence that could trigger an external or destructive effect can only proceed through visible, individually confirmed interactions.

Inference runs on-device. No cloud inference endpoint is configured or required. The first GGUF import is a deliberate one-time user action because the model can consume several gigabytes of storage and RAM. After that, the chat restores the app-private copy automatically on launch. Replacing a model preserves the previous copy until the new one loads successfully; device-side model loading and memory use still need validation on the target phone. Device-side performance and actual model compatibility still require testing on the target phone.


## NEXUS CONTROL — PC dashboard

A separate cross-platform PC dashboard project is available in [`nexus-control/`](nexus-control/README.md). It provides a local Windows 10 / Ubuntu agent, authenticated system telemetry, confirmed power controls, and an Android USB connection using ADB reverse. The GRUB dual-boot menu is supplied as a hardware-specific template and must be adapted to the PC's EFI layout before installation.


## Обновление NEXUS AI из приложения

В настройках главного экрана доступна кнопка **«Обновить NEXUS»**. Она обращается к GitHub Releases этого репозитория, загружает APK последнего стабильного релиза и его файл `.sha256`, проверяет контрольную сумму, package name, versionCode и сертификат подписи относительно установленного приложения. После успешной проверки APK передаётся системному установщику Android. Финальное подтверждение установки выполняется в Android; данные приложения при штатном обновлении сохраняются.

### Публикация релиза

Workflow `.github/workflows/publish-release.yml` запускается при push тега вида `v0.5.0`. Он выполняет unit-тесты, собирает подписанный release APK и публикует APK вместе с SHA-256 в GitHub Releases.

Перед первой публикацией владелец репозитория должен включить **Settings → Actions → General → Workflow permissions → Read and write permissions** (иначе GitHub вернёт 403 при создании Release), а также добавить в **Settings → Secrets and variables → Actions** четыре secrets:
- `NEXUS_KEYSTORE_BASE64` — содержимое постоянного keystore в Base64;
- `NEXUS_STORE_PASSWORD`;
- `NEXUS_KEY_ALIAS`;
- `NEXUS_KEY_PASSWORD`.

Используй тот же keystore, которым подписана установленная версия. Не создавай новый ключ для каждого релиза и не загружай keystore или пароли в репозиторий/чат. Если исходного ключа установленной версии нет, обновление поверх неё может быть невозможно из-за проверки подписи Android.

Перед созданием тега обнови `versionCode` (строго больше предыдущего) и `versionName` в `app/build.gradle.kts`, затем создай и отправь тег, например: `git tag v0.5.0 && git push origin v0.5.0`. Тег и versionName должны соответствовать друг другу. Пока secrets не настроены, публикация релиза намеренно не состоится.
