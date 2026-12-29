package com.zyvo.stylereply.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zyvo.stylereply.data.GeminiClient
import com.zyvo.stylereply.data.MainViewModel
import com.zyvo.stylereply.data.ReplyMode
import com.zyvo.stylereply.data.StyleAnalyzer
import com.zyvo.stylereply.data.db.MessagePair

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenerateScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
    val c = LocalDesign.current
    val profile by vm.profile.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val generating by vm.isGenerating.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var context by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(ReplyMode.QUICK) }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("StyleReply", color = c.text1, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки", tint = c.text2)
                }
            }
        }

        if (profile == null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.variantBg)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Профиль стиля не собран — импортируйте переписку во вкладке «Импорт»",
                        color = c.text2, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
            }
        }

        item {
            Overline("Последнее сообщение от неё")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = context,
                onValueChange = { context = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp),
                placeholder = {
                    Text("«Так и не написал, куда мы идём вечером? У меня уже настроение есть 😉»",
                        color = c.text2.copy(alpha = 0.7f), fontSize = 13.sp, lineHeight = 18.sp)
                },
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = c.text1, unfocusedTextColor = c.text1,
                    focusedContainerColor = c.card, unfocusedContainerColor = c.card,
                    focusedIndicatorColor = c.accent, unfocusedIndicatorColor = c.border,
                    focusedPlaceholderColor = c.text2, unfocusedPlaceholderColor = c.text2,
                    cursorColor = c.accent
                ),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeCard(
                    title = "⚡ Быстрый секс", subtitle = "игриво, прямо",
                    selected = mode == ReplyMode.QUICK,
                    onClick = { mode = ReplyMode.QUICK },
                    modifier = Modifier.weight(1f)
                )
                ModeCard(
                    title = "🥂 Свидание", subtitle = "тепло, романтично",
                    selected = mode == ReplyMode.DATE,
                    onClick = { mode = ReplyMode.DATE },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            val activeKey = when (settings.provider) {
                "deepseek" -> settings.deepSeekApiKey
                "openrouter" -> settings.openRouterApiKey
                else -> settings.apiKey
            }
            val keyHint = when (settings.provider) {
                "deepseek" -> "Вставьте DeepSeek API Key в ⚙"
                "openrouter" -> "Вставьте OpenRouter API Key в ⚙"
                else -> "Вставьте Gemini API key в ⚙"
            }
            PrimaryButton(
                text = "Сгенерировать ответы",
                loading = generating,
                enabled = context.isNotBlank() && activeKey.isNotBlank(),
                onClick = { vm.generate(context, mode) }
            )
            if (activeKey.isBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(keyHint, color = c.text2, fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }

        if (result != null) {
            val r = result!!
            item {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Overline("Атмосфера")
                            Spacer(Modifier.height(5.dp))
                            Text(r.moodNote.ifBlank { "Оценка по текущему контексту" },
                                color = c.text2, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("${r.moodScore}", color = c.accent, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                        Text("/10", color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                    }
                    if (r.greenFlags.isNotEmpty() || r.redFlags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            r.greenFlags.forEach { FlagChip(it, true) }
                            r.redFlags.forEach { FlagChip(it, false) }
                        }
                    }
                }
            }

            item { Overline("Варианты ответа") }
            items(r.variants) { variant ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.variantBg)
                        .border(1.dp, c.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(variant, color = c.text1, fontSize = 13.5.sp, lineHeight = 20.sp,
                        modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(variant)) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать",
                            tint = c.text2, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeCard(
    title: String, subtitle: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalDesign.current
    Column(
        modifier = modifier
            .height(76.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) c.accent else c.card)
            .border(1.5.dp, if (selected) c.accent else c.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = if (selected) c.onAccent else c.text1,
            fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = if (selected) c.onAccent.copy(alpha = 0.82f) else c.text2,
            fontSize = 11.sp)
    }
}

@Composable
fun ImportScreen(vm: MainViewModel) {
    val c = LocalDesign.current
    val pairs by vm.pairs.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val working by vm.isWorking.collectAsStateWithLifecycle()
    val pendingParticipants by vm.pendingParticipants.collectAsStateWithLifecycle()
    val pendingOcr by vm.pendingOcr.collectAsStateWithLifecycle()
    var myOnRight by remember { mutableStateOf(true) }
    var confirmClear by remember { mutableStateOf(false) }

    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importJson(uri)
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importScreenshot(uri, myOnRight)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Импорт переписки", color = c.text1, fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 10.dp))
        }

        item {
            CardBox {
                Overline("Источник")
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Выбрать result.json (экспорт Telegram)",
                    loading = working,
                    onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) })
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Выбрать скриншот (ML Kit OCR)") {
                    imagePicker.launch(arrayOf("image/*"))
                }
                Spacer(Modifier.height(8.dp))
                Text("Файлы обрабатываются только на устройстве.",
                    color = c.text2, fontSize = 11.5.sp)
            }
        }

        if (pendingOcr != null) {
            item {
                CardBox {
                    Overline("Распознанный текст")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Мои сообщения справа", color = c.text1,
                            fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = myOnRight, onCheckedChange = {
                            myOnRight = it
                            vm.reparseOcr(it)
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(pendingOcr!!.rawText.take(600), color = c.text2, fontSize = 11.5.sp, lineHeight = 17.sp)
                }
            }
        }

        if (profile != null) {
            val p = profile!!
            item {
                CardBox {
                    Overline("Профиль стиля")
                    Spacer(Modifier.height(10.dp))
                    StatLine("Пар «она → я»", "${p.pairCount}")
                    StatLine("Средняя длина ваших ответов", "${p.avgMyLength.toInt()} симв.")
                    StatLine("Доля вопросов в ваших ответах", "${(p.myQuestionRatio * 100).toInt()}%")
                    val emojis = StyleAnalyzer.parseEmojis(p)
                    if (emojis.isNotEmpty()) StatLine("Топ эмодзи", emojis.joinToString(" "))
                }
            }
        } else {
            item { InfoState("Пока нет импортированных пар.\nВыберите result.json или скриншот выше.", "⇪") }
        }

        if (pairs.isNotEmpty()) {
            item { Overline("Сохранённые пары (последние 25)") }
            items(pairs.take(25)) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Она: ${pair.herMessage.take(140)}", color = c.text2,
                            fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Я: ${pair.myReply.take(140)}", color = c.text1,
                            fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(if (pair.source == "ocr") "OCR" else "JSON",
                            color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { vm.deletePair(pair) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Удалить",
                            tint = c.text2, modifier = Modifier.size(20.dp))
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                SecondaryButton("Очистить все локальные данные") { confirmClear = true }
            }
        }
    }

    if (pendingParticipants != null) {
        val options = pendingParticipants!!
        var selected by remember(options) { mutableStateOf(options.firstOrNull().orEmpty()) }
        AlertDialog(
            onDismissRequest = { vm.cancelParticipantChoice() },
            title = { Text("Кто из участников «она»?") },
            text = {
                Column {
                    Text("Остальные сообщения будут считаться вашими («я»).",
                        fontSize = 12.sp, color = c.text2)
                    Spacer(Modifier.height(8.dp))
                    options.forEach { name ->
                        Row(Modifier.fillMaxWidth().clickable { selected = name }
                            .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selected == name, onClick = { selected = name })
                            Spacer(Modifier.width(6.dp))
                            Text(name.ifBlank { "(без имени — ваши сообщения)" }, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.confirmHerName(selected) }) { Text("Импортировать") }
            },
            dismissButton = {
                TextButton(onClick = { vm.cancelParticipantChoice() }) { Text("Отмена") }
            },
            containerColor = c.card,
            titleContentColor = c.text1,
            textContentColor = c.text1
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Удалить все данные?") },
            text = { Text("Все пары и профиль стиля будут удалены с устройства.", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { vm.clearAll(); confirmClear = false }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            },
            containerColor = c.card,
            titleContentColor = c.text1,
            textContentColor = c.text1
        )
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    val c = LocalDesign.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.text2, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Text(value, color = c.text1, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StyleScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
    val c = LocalDesign.current
    val profile by vm.profile.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Профиль стиля", color = c.text1, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки", tint = c.text2)
                }
            }
        }

        if (profile == null) {
            item { InfoState("Импортируйте переписку, чтобы построить профиль стиля", "◉") }
        } else {
            val p = profile!!
            item {
                CardBox {
                    Overline("Метрики")
                    Spacer(Modifier.height(8.dp))
                    StatLine("Пар в выборке", "${p.pairCount}")
                    StatLine("Средняя длина ваших ответов", "${p.avgMyLength.toInt()} симв.")
                    StatLine("Средняя длина её сообщений", "${p.avgHerLength.toInt()} симв.")
                    StatLine("Доля вопросов (вы)", "${(p.myQuestionRatio * 100).toInt()}%")
                    StatLine("Доля вопросов (она)", "${(p.herQuestionRatio * 100).toInt()}%")
                    val emojis = StyleAnalyzer.parseEmojis(p)
                    if (emojis.isNotEmpty()) StatLine("Топ эмодзи", emojis.joinToString(" "))
                }
            }
            val few = StyleAnalyzer.parseBestPairs(p)
            item { Overline("Лучшие пары для few-shot (обезличены)") }
            items(few) { pair ->
                CardBox {
                    Text("Она: ${pair.her}", color = c.text2, fontSize = 12.5.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Я: ${pair.my}", color = c.text1, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
                }
            }
        }

        item {
            CardBox {
                Overline("Приватность")
                Spacer(Modifier.height(8.dp))
                Text("Всё хранится только на телефоне. В выбранную модель отправляются только текущий контекст и обезличенные few-shot пары — без имён, дат, номеров и ссылок.",
                    color = c.text2, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        item {
            CardBox {
                Overline("Оформление")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1" to "Rose", "2" to "Velvet", "3" to "Coral").forEach { (id, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (settings.design == id) c.accent else c.variantBg)
                                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .clickable { vm.setDesign(id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (settings.design == id) c.onAccent else c.text1,
                                fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val c = LocalDesign.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var key by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var model by remember(settings.model) { mutableStateOf(settings.model) }
    var baseUrl by remember(settings.customBaseUrl) { mutableStateOf(settings.customBaseUrl) }
    var provider by remember(settings.provider) { mutableStateOf(settings.provider) }
    var deepSeekKey by remember(settings.deepSeekApiKey) { mutableStateOf(settings.deepSeekApiKey) }
    var openRouterKey by remember(settings.openRouterApiKey) { mutableStateOf(settings.openRouterApiKey) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройки моделей", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Ключи и настройки хранятся локально на устройстве.",
                    color = c.text2, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))
                Text("Модель", color = c.text1, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "gemini" to "Gemini",
                        "deepseek" to "DeepSeek",
                        "openrouter" to "OpenRouter"
                    ).forEach { (id, label) ->
                        Box(
                            Modifier.weight(1f).height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (provider == id) c.accent else c.variantBg)
                                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .clickable { provider = id },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (provider == id) c.onAccent else c.text1,
                                fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                if (provider == "openrouter") {
                    OutlinedTextField(
                        value = openRouterKey, onValueChange = { openRouterKey = it },
                        label = { Text("OpenRouter API Key", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) {
                                Text(if (showKey) "Скрыть" else "Показать", fontSize = 11.sp)
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Бесплатные модели через https://openrouter.ai/api/v1/chat/completions (без прокси): nvidia/nemotron-3-super-120b-a12b:free, резерв openrouter/free. Ключ: openrouter.ai/keys",
                        color = c.text2, fontSize = 11.sp, lineHeight = 15.sp)
                } else if (provider == "deepseek") {
                    OutlinedTextField(
                        value = deepSeekKey, onValueChange = { deepSeekKey = it },
                        label = { Text("DeepSeek API Key", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) {
                                Text(if (showKey) "Скрыть" else "Показать", fontSize = 11.sp)
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Напрямую на https://api.deepseek.com/chat/completions (без прокси), модель deepseek-flash (резерв deepseek-v4-pro).",
                        color = c.text2, fontSize = 11.sp, lineHeight = 15.sp)
                } else {
                    OutlinedTextField(
                        value = key, onValueChange = { key = it },
                        label = { Text("Gemini API key", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) {
                                Text(if (showKey) "Скрыть" else "Показать", fontSize = 11.sp)
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = model, onValueChange = { model = it },
                        label = { Text("Модель", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = baseUrl, onValueChange = { baseUrl = it },
                        label = { Text("Custom Gemini Base URL", fontSize = 12.sp) },
                        placeholder = { Text(GeminiClient.DEFAULT_BASE_URL, fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Пусто = ${GeminiClient.DEFAULT_BASE_URL}. Без https:// добавим автоматически.\nПрокси: https://gemini-proxy.poonya969.workers.dev",
                        color = c.text2, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.setProvider(provider)
                vm.setApiKey(key)
                vm.setModel(model.ifBlank { "gemini-2.5-flash" })
                vm.setCustomBaseUrl(baseUrl)
                vm.setDeepSeekApiKey(deepSeekKey)
                vm.setOpenRouterApiKey(openRouterKey)
                onDismiss()
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        containerColor = c.card, titleContentColor = c.text1, textContentColor = c.text1
    )
}
