package com.zyvo.stylereply.data

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.zyvo.stylereply.data.db.AppDatabase
import com.zyvo.stylereply.data.db.MessagePair
import com.zyvo.stylereply.data.db.StyleProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, AppDatabase::class.java, "stylereply.db").build()
    private val settingsStore = SettingsStore(app)

    val pairs = db.pairDao().allPairs().stateInViewModel(emptyList())
    val profile = db.profileDao().profile().stateInViewModel(null)
    val settings = settingsStore.settings.stateInViewModel(AppSettings())

    private val _pendingParticipants = MutableStateFlow<List<String>?>(null)
    val pendingParticipants: StateFlow<List<String>?> = _pendingParticipants.asStateFlow()

    private val _pendingOcr = MutableStateFlow<OcrResult?>(null)
    val pendingOcr: StateFlow<OcrResult?> = _pendingOcr.asStateFlow()

    private var pendingRaw: List<RawMessage> = emptyList()

    private val _isWorking = MutableStateFlow(false)
    val isWorking: StateFlow<Boolean> = _isWorking.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _result = MutableStateFlow<GenerationResult?>(null)
    val result: StateFlow<GenerationResult?> = _result.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun consumeMessage() { _message.value = null }
    fun consumeError() { _error.value = null }
    fun clearResult() { _result.value = null }

    fun importJson(uri: Uri) = viewModelScope.launch {
        _isWorking.value = true
        _error.value = null
        try {
            val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Не удалось открыть файл")
            val raw = stream.use { TelegramParser.parse(it) }
            if (raw.isEmpty()) throw IllegalStateException("В файле не найдено текстовых сообщений")
            val participants = TelegramParser.detectParticipants(raw)
            if (participants.size < 2) throw IllegalStateException("Нужны минимум два участника переписки")
            pendingRaw = raw
            _pendingParticipants.value = participants
        } catch (e: Exception) {
            _error.value = "Импорт JSON: ${e.localizedMessage ?: e.javaClass.simpleName}"
        } finally {
            _isWorking.value = false
        }
    }

    fun confirmHerName(herName: String) = viewModelScope.launch {
        val pairs = TelegramParser.extractPairs(pendingRaw, herName, "telegram_json")
        _pendingParticipants.value = null
        savePairs(pairs, setOf(herName))
    }

    fun cancelParticipantChoice() {
        _pendingParticipants.value = null
        pendingRaw = emptyList()
    }

    fun importScreenshot(uri: Uri, myOnRight: Boolean = true) = viewModelScope.launch {
        _isWorking.value = true
        _error.value = null
        try {
            val ocr = OcrParser.recognize(getApplication(), uri)
            if (ocr.lines.isEmpty()) throw IllegalStateException("Текст не распознан — попробуйте более чёткий скриншот")
            _pendingOcr.value = ocr
            val pairs = OcrParser.extractPairs(ocr, myOnRight)
            savePairs(pairs, emptySet())
        } catch (e: Exception) {
            _error.value = "OCR: ${e.localizedMessage ?: e.javaClass.simpleName}"
        } finally {
            _isWorking.value = false
        }
    }

    fun reparseOcr(myOnRight: Boolean) = viewModelScope.launch {
        val ocr = _pendingOcr.value ?: return@launch
        val extracted = OcrParser.extractPairs(ocr, myOnRight)
        if (extracted.isEmpty()) {
            _message.value = "По границам пузырей пары не найдены — попробуйте другую сторону или JSON-экспорт"
            return@launch
        }
        savePairs(extracted, emptySet())
    }

    private suspend fun savePairs(newPairs: List<MessagePair>, names: Set<String>) {
        if (newPairs.isEmpty()) {
            _message.value = "Пары «она → я» не найдены. Проверьте, кто именно «она» (для JSON) или сторону пузырей (для OCR)."
            return
        }
        db.pairDao().insertAll(newPairs)
        val all = db.pairDao().getAll()
        val prof = StyleAnalyzer.analyze(all, names)
        db.profileDao().save(prof)
        _result.value = null
        _message.value = "Добавлено пар: ${newPairs.size}. Всего: ${all.size}. Профиль стиля обновлён."
    }

    fun deletePair(pair: MessagePair) = viewModelScope.launch {
        db.pairDao().delete(pair)
        recomputeProfile()
    }

    fun clearAll() = viewModelScope.launch {
        db.pairDao().clear()
        db.profileDao().clear()
        _result.value = null
        _pendingOcr.value = null
        _message.value = "Локальные данные удалены"
    }

    private suspend fun recomputeProfile() {
        val all = db.pairDao().getAll()
        if (all.isEmpty()) db.profileDao().clear()
        else db.profileDao().save(StyleAnalyzer.analyze(all))
    }

    fun generate(context: String, mode: ReplyMode) = viewModelScope.launch {
        if (context.isBlank()) {
            _error.value = "Вставьте последние сообщения от неё"
            return@launch
        }
        val s = settings.value
        when (s.provider) {
            "deepseek" -> if (s.deepSeekApiKey.isBlank()) {
                _error.value = "Введите DeepSeek API Key в настройках"
                return@launch
            }
            "openrouter" -> if (s.openRouterApiKey.isBlank()) {
                _error.value = "Введите OpenRouter API Key в настройках"
                return@launch
            }
            else -> if (s.apiKey.isBlank()) {
                _error.value = "Сначала вставьте Gemini API key в настройках (⚙)"
                return@launch
            }
        }
        _isGenerating.value = true
        _error.value = null
        try {
            _result.value = when (s.provider) {
                "deepseek" -> GeminiClient.generateDeepSeek(
                    apiKey = s.deepSeekApiKey,
                    mode = mode,
                    context = context,
                    profile = profile.value
                )
                "openrouter" -> GeminiClient.generateOpenRouter(
                    apiKey = s.openRouterApiKey,
                    mode = mode,
                    context = context,
                    profile = profile.value
                )
                else -> GeminiClient.generate(
                    apiKey = s.apiKey,
                    model = s.model,
                    mode = mode,
                    context = context,
                    profile = profile.value,
                    baseUrl = s.customBaseUrl
                )
            }
        } catch (e: Exception) {
            _error.value = e.localizedMessage ?: "Ошибка генерации"
        } finally {
            _isGenerating.value = false
        }
    }

    fun setApiKey(value: String) = viewModelScope.launch { settingsStore.setApiKey(value) }
    fun setModel(value: String) = viewModelScope.launch { settingsStore.setModel(value) }
    fun setDesign(value: String) = viewModelScope.launch { settingsStore.setDesign(value) }
    fun setCustomBaseUrl(value: String) = viewModelScope.launch { settingsStore.setCustomBaseUrl(value) }
    fun setProvider(value: String) = viewModelScope.launch { settingsStore.setProvider(value) }
    fun setDeepSeekApiKey(value: String) = viewModelScope.launch { settingsStore.setDeepSeekApiKey(value) }
    fun setOpenRouterApiKey(value: String) = viewModelScope.launch { settingsStore.setOpenRouterApiKey(value) }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.stateInViewModel(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)
}
