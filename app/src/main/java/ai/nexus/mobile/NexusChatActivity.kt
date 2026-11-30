package ai.nexus.mobile

import android.os.Bundle
import android.net.Uri
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.launch
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class NexusChatMessage(val id: Long, val fromUser: Boolean, val text: String, val time: String)
private data class NexusKnowledge(val id: Long, val title: String, val body: String, val createdAt: String)

class NexusChatActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(17, 20, 27)
        window.navigationBarColor = android.graphics.Color.rgb(17, 20, 27)
        setContent { NexusChatApp() }
    }
}

@Composable
private fun NexusChatApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nexus_personal_ai", android.content.Context.MODE_PRIVATE) }
    val messages = remember { mutableStateListOf<NexusChatMessage>().apply { addAll(readMessages(prefs.getString("chat", "[]") ?: "[]")) } }
    val knowledge = remember { mutableStateListOf<NexusKnowledge>().apply { addAll(readKnowledge(prefs.getString("knowledge", "[]") ?: "[]")) } }
    var draft by remember { mutableStateOf("") }
    var showTeach by remember { mutableStateOf(false) }
    var showKnowledge by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var diagnosticReport by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var modelStatus by remember { mutableStateOf("Локальная модель проверяется при отправке сообщения") }
    var modelProgress by remember { mutableStateOf(0f) }
    var isBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val engine = remember { NativeLlamaEngine.getInstance(context) }
    val modelPrefs = remember { prefsForModel(context) }
    val focus = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current

    // A model is copied into app-private storage once, then restored automatically.
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                try {
                    modelStatus = "Сохраняю модель на телефоне…"
                    modelProgress = 0f
                    val previousModelPath = modelPrefs.getString("model_file", null)
                    val imported = ModelStorage.importModel(context, uri) { copied, total ->
                        modelProgress = if (total > 0L) (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                        modelStatus = if (total > 0L) {
                            "Сохраняю модель… ${(copied * 100L / total).toInt()}%"
                        } else {
                            "Сохранено ${copied / (1024L * 1024L)} МБ…"
                        }
                    }
                    try {
                        if (engine.isModelLoaded()) engine.cancelAndUnload()
                        modelStatus = "Загружаю модель в память… 0%"
                        modelProgress = 0f
                        val info = engine.loadModel(imported) { progress ->
                            modelProgress = progress
                            modelStatus = "Загружаю модель в память… ${(progress * 100).toInt()}%"
                        }
                        // Commit the new selection only after native loading succeeds.
                        modelPrefs.edit()
                            .putString("model_file", imported.absolutePath)
                            .putString("model_name", imported.name)
                            .apply()
                        // Keep previous GGUF files on-device so the user can retain a tested fallback model.
                        modelStatus = "Модель активна • ${info.take(48)}"
                        NexusDiagnostics.record(context, "MODEL", "Модель импортирована и загружена из внутреннего хранилища: ${imported.name}")
                    } catch (loadError: Exception) {
                        imported.delete()
                        val previous = previousModelPath?.let(::File)?.takeIf { it.isFile && it.canRead() }
                        if (previous != null) {
                            try {
                                engine.loadModel(previous)
                                modelStatus = "Новая модель не загрузилась; восстановлена предыдущая"
                            } catch (restoreError: Exception) {
                                NexusDiagnostics.record(context, "MODEL_ERROR", "Не удалось восстановить предыдущую модель: ${restoreError.javaClass.simpleName}")
                            }
                        }
                        throw loadError
                    }
                } catch (error: Exception) {
                    modelStatus = "Не удалось подготовить модель: ${error.message ?: error.javaClass.simpleName}"
                    NexusDiagnostics.record(context, "MODEL_ERROR", "Импорт/загрузка модели не удались: ${error.javaClass.simpleName}")
                } finally {
                    isBusy = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!engine.isModelLoaded()) {
            val saved = modelPrefs.getString("model_file", null)?.let(::File)
                ?.takeIf { it.isFile && it.canRead() }
            val discovered = saved ?: ModelStorage.listModels(context).firstOrNull()
            if (discovered != null) {
                if (saved == null) modelPrefs.edit().putString("model_file", discovered.absolutePath).apply()
                isBusy = true
                try {
                    modelStatus = "Автоматически загружаю модель… 0%"
                    modelProgress = 0f
                    NexusDiagnostics.record(context, "MODEL", "Автозагрузка модели при открытии чата: ${discovered.name}")
                    val info = engine.loadModel(discovered) { progress ->
                        modelProgress = progress
                        modelStatus = "Автоматически загружаю модель… ${(progress * 100).toInt()}%"
                    }
                    modelStatus = "Модель активна • ${info.take(48)}"
                    NexusDiagnostics.record(context, "MODEL", "Автозагрузка модели завершена")
                } catch (error: Exception) {
                    modelStatus = "Ошибка автозагрузки: ${error.message ?: error.javaClass.simpleName}"
                    NexusDiagnostics.record(context, "MODEL_ERROR", "Автозагрузка модели не удалась: ${error.javaClass.simpleName}")
                } finally {
                    isBusy = false
                }
            } else {
                modelStatus = "Модель не добавлена • нажми значок папки"
            }
        } else {
            modelStatus = "Модель уже активна"
        }
    }
    val bg = Color(0xFF11141B)
    val panel = Color(0xFF1B202A)
    val accent = Color(0xFF8B9CFF)
    val muted = Color(0xFF9AA4B5)

    fun persistChat() {
        val array = JSONArray()
        messages.forEach { m -> array.put(JSONObject().put("id", m.id).put("user", m.fromUser).put("text", m.text).put("time", m.time)) }
        prefs.edit().putString("chat", array.toString()).apply()
    }
    fun persistKnowledge() {
        val array = JSONArray()
        knowledge.forEach { k -> array.put(JSONObject().put("id", k.id).put("title", k.title).put("body", k.body).put("created", k.createdAt)) }
        prefs.edit().putString("knowledge", array.toString()).apply()
    }
    fun send() {
        val value = draft.trim()
        if (value.isEmpty() || isBusy) return
        val now = clockNow()
        messages.add(NexusChatMessage(System.currentTimeMillis(), true, value, now))
        draft = ""
        persistChat()
        focus.clearFocus()
        isBusy = true
        modelStatus = "Подготавливаю локальную модель…"
        scope.launch {
            var loadAttempted = false
            var inferenceStartedAt = 0L
            try {
                if (!engine.isModelLoaded()) {
                    val savedModel = prefsForModel(context).getString("model_file", null)?.let(::File)
                    if (savedModel == null || !savedModel.isFile || !savedModel.canRead()) {
                        val failure = NexusFailureExplainer.explain(
                            kind = NexusFailureKind.MODEL_NOT_LOADED,
                            technicalCode = "MODEL_NOT_LOADED"
                        )
                        NexusDiagnostics.record(context, "MODEL", "Chat response unavailable: MODEL_NOT_LOADED")
                        messages.add(NexusChatMessage(
                            System.currentTimeMillis(), false,
                            buildString {
                                appendLine(failure.title)
                                appendLine(failure.whatHappened)
                                appendLine()
                                appendLine("Что можно сделать:")
                                failure.suggestedFixes.forEach { appendLine("• $it") }
                                append("Переписка сохранена на этом устройстве. Сообщение не отправлялось во внешние сервисы.")
                            }, clockNow()
                        ))
                        modelStatus = "Модель не выбрана"
                        persistChat()
                        return@launch
                    }
                    loadAttempted = true
                    modelStatus = "Загружаю локальную модель… 0%"
                    modelProgress = 0f
                    NexusDiagnostics.record(context, "MODEL", "Chat requested local model load: ${savedModel.name}")
                    engine.loadModel(savedModel) { progress ->
                        modelProgress = progress
                        modelStatus = "Загружаю локальную модель… ${(progress * 100).toInt()}%"
                    }
                    NexusDiagnostics.record(context, "MODEL", "Chat local model load completed")
                }
                modelStatus = "Модель активна • отвечаю локально"
                val conversationContext = NexusConversationContext.build(
                    messages.dropLast(1).takeLast(8).map { it.fromUser to it.text }
                )
                val knowledgeContext = NexusKnowledgeRetriever.buildContext(value, knowledge.map { it.title to it.body })
                val prompt = buildString {
                    append("Ты NEXUS — личный автономный помощник. Отвечай по-русски, честно и понятно. Если не знаешь ответа, прямо скажи об этом. Не утверждай, что выполнил действие на устройстве, если оно не было выполнено. Не выводи служебные рассуждения, теги <think> или внутренние заметки; показывай только готовый ответ пользователю.\n\n")
                    if (conversationContext.isNotBlank()) {
                        append(conversationContext)
                        append("\n\nПродолжай разговор с учётом предыдущих реплик. Не повторяй их без необходимости.\n\n")
                    }
                    if (knowledgeContext.isNotBlank()) {
                        append(knowledgeContext)
                        append("\n\nИспользуй эти заметки только если они относятся к вопросу. Если заметки не дают ответа, не выдумывай факты.\n\n")
                    }
                    append("Пользователь: $value\nNEXUS:")
                }
                inferenceStartedAt = android.os.SystemClock.elapsedRealtime()
                NexusDiagnostics.record(context, "INFERENCE", "Локальная генерация началась; promptChars=${prompt.length}; maxTokens=160; timeoutSeconds=60")
                modelStatus = "Генерирую ответ локально…"
                val rawAnswer = engine.generate(prompt, 160, structuredOutput = false)
                val answer = NexusResponseSanitizer.sanitize(rawAnswer)
                val durationMs = android.os.SystemClock.elapsedRealtime() - inferenceStartedAt
                NexusDiagnostics.record(
                    context,
                    "INFERENCE",
                    "Локальная генерация завершена; durationMs=$durationMs; rawChars=${rawAnswer.length}; visibleChars=${answer.length}; thinkFiltered=${rawAnswer.length != answer.length}"
                )
                val visibleAnswer = answer.ifBlank {
                    NexusDiagnostics.record(context, "MODEL_OUTPUT_FILTERED", "Модель вернула только пустой или служебный блок; содержимое ответа не сохранялось")
                    "Модель не сформировала видимый ответ. Служебный текст скрыт. Попробуй повторить запрос или использовать более компактную модель."
                }
                messages.add(NexusChatMessage(System.currentTimeMillis(), false, visibleAnswer, clockNow()))
                NexusDiagnostics.record(context, "MODEL", "Chat inference completed")
                persistChat()
            } catch (error: Exception) {
                val kind = if (loadAttempted) NexusFailureKind.MODEL_LOAD_FAILED else NexusFailureKind.UNKNOWN
                val failure = NexusFailureExplainer.explain(
                    kind = kind,
                    technicalCode = if (loadAttempted) "MODEL_LOAD_FAILED" else "MODEL_INFERENCE_FAILED",
                    verifiedDetail = error.message ?: error.javaClass.simpleName
                )
                NexusDiagnostics.record(
                    context,
                    if (loadAttempted) "MODEL_ERROR" else "INFERENCE_ERROR",
                    if (loadAttempted) "Local model load failed: ${error.javaClass.simpleName}; detail=${error.message.orEmpty().take(240)}" else "Local inference failed: ${error.javaClass.simpleName}; durationMs=${if (inferenceStartedAt > 0L) android.os.SystemClock.elapsedRealtime() - inferenceStartedAt else 0L}; detail=${error.message.orEmpty().take(240)}"
                )
                messages.add(NexusChatMessage(
                    System.currentTimeMillis(), false,
                    buildString {
                        appendLine(failure.title)
                        appendLine(failure.whatHappened)
                        appendLine()
                        appendLine("Что можно сделать:")
                        failure.suggestedFixes.forEach { appendLine("• $it") }
                        append("Подробности записаны в локальный журнал. Текст сообщения не записывался в журнал и не отправлялся во внешние сервисы.")
                    }, clockNow()
                ))
                modelStatus = if (loadAttempted) "Не удалось загрузить модель" else "Ошибка локальной генерации"
                persistChat()
            } finally {
                isBusy = false
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = accent, onPrimary = Color(0xFF10131A), background = bg, surface = panel,
        onBackground = Color(0xFFE9EDF5), onSurface = Color(0xFFE9EDF5)
    )) {
        Scaffold(containerColor = bg, topBar = {
            Row(
                Modifier.fillMaxWidth().background(panel).statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).background(Color(0xFF303A59), CircleShape), contentAlignment = Alignment.Center) {
                    Text("N", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("NEXUS", fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.5.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(Color(0xFF67D6A3), CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(modelStatus, color = muted, fontSize = 11.sp)
                    }
                }
                IconButton(onClick = { modelPicker.launch(arrayOf("*/*")) }, enabled = !isBusy) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Добавить модель с телефона", tint = accent)
                }
                TextButton(onClick = {
                    diagnosticReport = NexusDiagnosticReport.build(
                        appVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "неизвестно" }.getOrDefault("неизвестно"),
                        androidVersion = "Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})",
                        device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".take(100),
                        modelLoaded = engine.isModelLoaded(),
                        operationBusy = isBusy,
                        journal = NexusDiagnostics.read(context)
                    )
                    showDiagnostics = true
                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(4.dp))
                    Text("Логи", color = accent, fontSize = 12.sp)
                }
                IconButton(onClick = { showKnowledge = true }) {
                    BadgedBox(badge = { if (knowledge.isNotEmpty()) Badge { Text(knowledge.size.toString()) } }) {
                        Icon(Icons.Default.Bookmark, contentDescription = "Знания", tint = accent)
                    }
                }
                IconButton(onClick = { showTeach = true }) { Icon(Icons.Default.Add, contentDescription = "Обучить", tint = accent) }
            }
        }, bottomBar = {
            Column(Modifier.fillMaxWidth().background(bg).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    Modifier.fillMaxWidth().background(panel, RoundedCornerShape(26.dp)).padding(start = 16.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = draft, onValueChange = { draft = it },
                        modifier = Modifier.weight(1f).padding(vertical = 9.dp),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        decorationBox = { inner ->
                            Box {
                                if (draft.isEmpty()) Text("Сообщение NEXUS…", color = muted)
                                inner()
                            }
                        }
                    )
                    IconButton(onClick = { send() }, enabled = draft.isNotBlank() && !isBusy, modifier = Modifier.size(44.dp).background(accent, CircleShape)) {
                        Icon(Icons.Default.Send, contentDescription = "Отправить", tint = Color(0xFF11141B))
                    }
                }
                Text("Личные данные остаются на устройстве", color = muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 7.dp))
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (messages.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(76.dp).background(Color(0xFF252D43), CircleShape), contentAlignment = Alignment.Center) {
                            Text("N", color = accent, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("Привет. Я NEXUS.", fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text("Пока я только начинаю. Рассказывай, чему мне научиться, сохраняй заметки и постепенно собирай мою личную базу знаний.", color = muted, fontSize = 14.sp, lineHeight = 21.sp)
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = { showTeach = true }, shape = RoundedCornerShape(18.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Обучить NEXUS")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), reverseLayout = false, contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Text("СЕГОДНЯ", color = muted, fontSize = 10.sp, letterSpacing = 1.5.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
                        }
                        items(messages, key = { it.id }) { message ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                                Column(
                                    Modifier.widthIn(max = 320.dp).background(
                                        if (message.fromUser) Color(0xFF34456F) else panel,
                                        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (message.fromUser) 18.dp else 5.dp, bottomEnd = if (message.fromUser) 5.dp else 18.dp)
                                    ).padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(message.text, color = Color(0xFFF0F2F8), fontSize = 14.sp, lineHeight = 20.sp)
                                    Text(message.time, color = Color(0xFFB4BED0), fontSize = 10.sp, modifier = Modifier.align(Alignment.End).padding(top = 5.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiagnostics) {
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            containerColor = panel,
            title = { Text("Диагностика NEXUS") },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Отчёт содержит состояние приложения и технический журнал. Переписка, сохранённые знания, пароли и сама модель в него не включаются.",
                        color = muted,
                        fontSize = 13.sp
                    )
                    Text(
                        "Размер отчёта: ${diagnosticReport.length} символов. Перед отправкой можешь просмотреть содержимое ниже.",
                        color = muted,
                        fontSize = 11.sp
                    )
                    SelectionContainer {
                        Text(
                            diagnosticReport,
                            color = Color(0xFFE9EDF5),
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Диагностика NEXUS")
                        putExtra(Intent.EXTRA_TEXT, diagnosticReport)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Отправить отчёт NEXUS"))
                    showDiagnostics = false
                }) { Text("Поделиться") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        clipboardManager.setText(AnnotatedString(diagnosticReport))
                        showDiagnostics = false
                    }) { Text("Скопировать") }
                    TextButton(onClick = { showDiagnostics = false }) { Text("Закрыть") }
                }
            }
        )
    }

    if (showTeach) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTeach = false },
            containerColor = panel,
            title = { Text("Научи NEXUS") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Добавь факт, правило, инструкцию или заметку. Она сохранится локально и будет доступна для будущего поиска.", color = muted, fontSize = 13.sp)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Короткое название") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Чему меня научить?") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && body.isNotBlank(), onClick = {
                    knowledge.add(NexusKnowledge(System.currentTimeMillis(), title.trim(), body.trim(), clockNow()))
                    persistKnowledge()
                    showTeach = false
                }) { Text("Сохранить знание") }
            },
            dismissButton = { TextButton(onClick = { showTeach = false }) { Text("Отмена") } }
        )
    }

    if (showKnowledge) {
        AlertDialog(
            onDismissRequest = { showKnowledge = false },
            containerColor = panel,
            title = { Text("Мои знания · ${knowledge.size}") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                    OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Поиск по памяти") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                    Spacer(Modifier.height(10.dp))
                    val filtered = knowledge.filter { it.title.contains(search, true) || it.body.contains(search, true) }
                    if (filtered.isEmpty()) {
                        Text(if (knowledge.isEmpty()) "Пока нет сохранённых знаний. Нажми «Обучить» и добавь первое." else "Ничего не найдено.", color = muted, fontSize = 13.sp)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered, key = { it.id }) { item ->
                                Column(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(12.dp)).padding(12.dp)) {
                                    Text(item.title, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.body, color = muted, fontSize = 13.sp)
                                    Text(item.createdAt, color = muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.End).padding(top = 5.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showKnowledge = false; search = "" }) { Text("Закрыть") } }
        )
    }
}

private fun prefsForModel(context: android.content.Context) = context.getSharedPreferences("nexus_settings", android.content.Context.MODE_PRIVATE)

private fun clockNow(): String = SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(Date())

private fun readMessages(raw: String): List<NexusChatMessage> = runCatching {
    val a = JSONArray(raw)
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        NexusChatMessage(o.optLong("id", i.toLong()), o.optBoolean("user"), o.optString("text"), o.optString("time"))
    }
}.getOrDefault(emptyList())

private fun readKnowledge(raw: String): List<NexusKnowledge> = runCatching {
    val a = JSONArray(raw)
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        NexusKnowledge(o.optLong("id", i.toLong()), o.optString("title"), o.optString("body"), o.optString("created"))
    }
}.getOrDefault(emptyList())
