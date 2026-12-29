package com.zyvo.stylereply.data

import android.util.Log
import com.zyvo.stylereply.data.db.StyleProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class ReplyMode(val title: String, val subtitle: String) {
    QUICK("Быстрый секс", "игриво, прямо"),
    DATE("Свидание", "тепло, романтично")
}

data class GenerationResult(
    val moodScore: Int,
    val moodNote: String,
    val greenFlags: List<String>,
    val redFlags: List<String>,
    val variants: List<String>
)

object GeminiClient {
    private const val TAG = "StyleReply"
    const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"
    const val DEEPSEEK_CHAT_URL = "https://api.deepseek.com/chat/completions"
    const val OPENROUTER_CHAT_URL = "https://openrouter.ai/api/v1/chat/completions"
    private val FALLBACK_MODELS = listOf("gemini-2.5-flash", "gemini-2.0-flash", "gemini-2.5-flash-lite")
    // Актуальные модели DeepSeek (2026): deepseek-flash (V4.1-Flash) и deepseek-v4-pro;
    // deepseek-chat оставлен последним резервом на случай старого аккаунта.
    private val DEEPSEEK_MODELS = listOf("deepseek-flash", "deepseek-v4-pro", "deepseek-chat")
    // openrouter/free — авто-выбор доступной бесплатной модели, если основная недоступна.
    private val OPENROUTER_MODELS = listOf(
        "nvidia/nemotron-3-super-120b-a12b:free",
        "openrouter/free"
    )
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private fun safeUrl(url: String): String =
        if ("key=" in url) url.substringBefore("key=") + "key=***" else url

    private fun logResponse(provider: String, model: String, code: Int, raw: String) {
        val preview = raw.take(2000)
        Log.d(TAG, "$provider [$model] HTTP $code body=$preview")
    }

    private fun logError(provider: String, model: String, e: Exception) {
        Log.e(TAG, "$provider [$model] request failed", e)
    }

    /** Убирает пробелы/кавычки, добавляет https:// если схема не указана, убирает конечный /. */
    fun sanitizeBaseUrl(raw: String): String {
        var s = raw.trim().filterNot { it.isWhitespace() }.trim('"', '\'')
        if (s.isBlank()) return ""
        if (!s.contains("://")) s = "https://$s"
        return s.trimEnd('/')
    }

    /** Валидирует и нормализует базовый URL; пусто = официальный адрес Google. */
    fun resolveBaseUrl(raw: String): String {
        val s = sanitizeBaseUrl(raw)
        if (s.isBlank()) return DEFAULT_BASE_URL
        val parsed = s.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Некорректный Custom Gemini Base URL: «$raw». Нужен адрес вида https://host")
        return parsed.toString().trimEnd('/')
    }

    suspend fun generate(
        apiKey: String,
        model: String,
        mode: ReplyMode,
        context: String,
        profile: StyleProfile?,
        baseUrl: String = DEFAULT_BASE_URL
    ): GenerationResult = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Вставьте Gemini API key в настройках" }
        val root = resolveBaseUrl(baseUrl)
        val systemPrompt = buildSystemPrompt(mode, profile)
        val userPrompt = buildUserPrompt(context)

        val models = (listOf(model) + FALLBACK_MODELS).distinct()
        var lastError = "Не удалось получить ответ от Gemini"
        for (m in models) {
            val body = JSONObject().apply {
                put("systemInstruction", JSONObject().put(
                    "parts", JSONArray().put(JSONObject().put("text", systemPrompt))
                ))
                put("contents", JSONArray().put(JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                ))
                put("generationConfig", JSONObject()
                    .put("temperature", 0.9)
                    .put("topP", 0.95)
                    .put("maxOutputTokens", 1200)
                    .put("responseMimeType", "application/json")
                )
            }.toString()

            val url = "$root/v1beta/models/$m:generateContent?key=$apiKey"
            Log.d(TAG, "Gemini [$m] POST ${safeUrl(url)}")
            val request = Request.Builder()
                .url(url)
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    logResponse("Gemini", m, resp.code, raw)
                    if (!resp.isSuccessful) {
                        lastError = parseApiError(raw, resp.code)
                        if (resp.code == 404 || raw.contains("not found", true)) {
                            // try next model
                        } else {
                            throw IllegalStateException(lastError)
                        }
                    }
                    return@withContext parseResponse(raw)
                }
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: Exception) {
                logError("Gemini", m, e)
                lastError = "Ошибка сети: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }
        throw IllegalStateException(lastError)
    }

    /** OpenAI-совместимый Chat Completions запрос в DeepSeek, напрямую без прокси. */
    suspend fun generateDeepSeek(
        apiKey: String,
        mode: ReplyMode,
        context: String,
        profile: StyleProfile?
    ): GenerationResult = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Введите DeepSeek API Key в настройках" }
        val systemPrompt = buildSystemPrompt(mode, profile)
        val userPrompt = buildUserPrompt(context)
        var lastError = "Не удалось получить ответ от DeepSeek"

        for (m in DEEPSEEK_MODELS) {
            val body = JSONObject().apply {
                put("model", m)
                put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
                )
                put("temperature", 0.9)
                put("top_p", 0.95)
                put("max_tokens", 2000)
                put("response_format", JSONObject().put("type", "json_object"))
                put("thinking", JSONObject().put("type", "disabled"))
            }.toString()

            Log.d(TAG, "DeepSeek [$m] POST $DEEPSEEK_CHAT_URL Authorization=Bearer *** bodyBytes=${body.length}")
            val request = Request.Builder()
                .url(DEEPSEEK_CHAT_URL)
                .header("Authorization", "Bearer $apiKey")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    logResponse("DeepSeek", m, resp.code, raw)
                    if (!resp.isSuccessful) {
                        lastError = parseApiError(raw, resp.code)
                        val modelMissing = resp.code == 404 ||
                            (resp.code == 400 && raw.contains("model", true))
                        if (!modelMissing) throw IllegalStateException(lastError)
                    } else {
                        val content = extractChatContent(raw)
                        if (content.isBlank()) {
                            lastError = "DeepSeek не вернул текст ответа (choices[0].message.content пустое)"
                        } else {
                            return@withContext parseResponse(content)
                        }
                    }
                }
            } catch (e: IllegalStateException) {
                logError("DeepSeek", m, e)
                throw e
            } catch (e: Exception) {
                logError("DeepSeek", m, e)
                lastError = "Ошибка сети: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }
        throw IllegalStateException(lastError)
    }

    /** OpenAI-совместимый Chat Completions запрос в OpenRouter (бесплатные модели, без прокси). */
    suspend fun generateOpenRouter(
        apiKey: String,
        mode: ReplyMode,
        context: String,
        profile: StyleProfile?
    ): GenerationResult = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Введите OpenRouter API Key в настройках" }
        val systemPrompt = buildSystemPrompt(mode, profile)
        val userPrompt = buildUserPrompt(context)
        var lastError = "Не удалось получить ответ от OpenRouter"

        for (m in OPENROUTER_MODELS) {
            // response_format намеренно не задаём: часть бесплатных моделей его не поддерживает,
            // а промпт содержит слово "json" и образец — parseResponse вытащит JSON и из обычного текста.
            val body = JSONObject().apply {
                put("model", m)
                put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
                )
                put("temperature", 0.9)
                put("max_tokens", 2000)
            }.toString()

            Log.d(TAG, "OpenRouter [$m] POST $OPENROUTER_CHAT_URL Authorization=Bearer *** bodyBytes=${body.length}")
            val request = Request.Builder()
                .url(OPENROUTER_CHAT_URL)
                .header("Authorization", "Bearer $apiKey")
                .header("HTTP-Referer", "https://stylereply.app")
                .header("X-Title", "StyleReply")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    logResponse("OpenRouter", m, resp.code, raw)
                    if (!resp.isSuccessful) {
                        lastError = parseApiError(raw, resp.code)
                        val modelMissing = resp.code == 404 ||
                            (resp.code == 400 && raw.contains("model", true))
                        if (!modelMissing) throw IllegalStateException(lastError)
                    } else {
                        val content = extractChatContent(raw)
                        if (content.isBlank()) {
                            lastError = "OpenRouter не вернул текст ответа (choices[0].message.content пустое)"
                        } else {
                            return@withContext parseResponse(content)
                        }
                    }
                }
            } catch (e: IllegalStateException) {
                logError("OpenRouter", m, e)
                throw e
            } catch (e: Exception) {
                logError("OpenRouter", m, e)
                lastError = "Ошибка сети: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }
        throw IllegalStateException(lastError)
    }

    private fun extractChatContent(raw: String): String =
        JSONObject(raw).optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content", "")
            .orEmpty()

    private fun buildUserPrompt(context: String): String =
        "Последние сообщения от неё (текущий контекст):\n${context.trim()}\n\nВерни строго JSON."

    fun buildSystemPrompt(mode: ReplyMode, profile: StyleProfile?): String {
        val sb = StringBuilder()
        sb.append("Ты — личный помощник по переписке. Помоги пользователю ответить на последнее сообщение от девушки в ЕГО собственном стиле.\n\n")
        sb.append("РЕЖИМ: ").append(mode.title).append(". ")
        if (mode == ReplyMode.QUICK) {
            sb.append("Игриво, чувственно, прямо, с лёгким флиртом и уверенностью; без грубости и явных порнографических деталей.\n\n")
        } else {
            sb.append("Тепло, романтично, чуть игриво, с конкретным предложением плана свидания и лёгким юмором.\n\n")
        }

        if (profile != null && profile.pairCount > 0) {
            sb.append("ПРОФИЛЬ СТИЛЯ ПОЛЬЗОВАТЕЛЯ (посчитан локально, обезличен):\n")
            sb.append("- средняя длина его ответа: ${profile.avgMyLength.toInt()} символов (придерживайся этого ритма, без длинных простыней)\n")
            val emojis = StyleAnalyzer.parseEmojis(profile)
            if (emojis.isNotEmpty()) sb.append("- характерные эмодзи: ${emojis.joinToString(" ")}\n")
            sb.append("- доля вопросов в его ответах: ${(profile.myQuestionRatio * 100).toInt()}%\n")
            sb.append("- средняя длина её сообщений: ${profile.avgHerLength.toInt()} символов\n\n")

            val few = StyleAnalyzer.parseBestPairs(profile)
            if (few.isNotEmpty()) {
                sb.append("ОБЕЗЛИЧЕННЫЕ ПРИМЕРЫ ЕГО СТИЛЯ («она» -> «я»):\n")
                few.take(8).forEachIndexed { idx, p ->
                    sb.append("${idx + 1}. Она: ${p.her}\n   Я: ${p.my}\n")
                }
                sb.append("\n")
            }
        } else {
            sb.append("Профиль стиля ещё не собран — пиши естественно, живо, от первого лица, коротко.\n\n")
        }

        sb.append("ПРАВИЛА:\n")
        sb.append("1. Сгенерируй ровно 3 разных варианта ответа (допустимо 2), каждый — живая фраза от первого лица, в интонации и ритме примеров.\n")
        sb.append("2. Не упоминай профиль стиля, примеры или сам анализ внутри вариантов ответа.\n")
        sb.append("3. Оцени атмосферу последнего сообщения от неё по шкале 1..10 (1 = холод/конфликт, 10 = явный флирт/тепло) и дай короткую подпись.\n")
        sb.append("4. Укажи 1–3 зелёных флага (признаки интереса, открытости, игривости) и 0–2 красных флага (упрёк, пассивность, охлаждение, давление) — только на основе текущего контекста.\n")
        sb.append("5. Ответь СТРОГО валидным JSON без markdown-обёрток и пояснений:\n")
        sb.append("{\"mood_score\":8,\"mood_note\":\"коротко\",\"green_flags\":[\"...\"],\"red_flags\":[\"...\"],\"variants\":[\"...\",\"...\",\"...\"]}")
        return sb.toString()
    }

    private fun parseResponse(raw: String): GenerationResult {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.substringAfter("```").substringBeforeLast("```").trim()
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        val jsonText = if (start >= 0 && end > start) text.substring(start, end + 1) else text
        val o = JSONObject(jsonText)

        val variants = run {
            val arr = o.optJSONArray("variants") ?: JSONArray()
            (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
        }
        if (variants.isEmpty()) throw IllegalStateException("Модель не вернула варианты ответа")

        val flags = fun(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
        }
        return GenerationResult(
            moodScore = (o.optInt("mood_score", 5)).coerceIn(1, 10),
            moodNote = o.optString("mood_note", "").trim(),
            greenFlags = flags("green_flags"),
            redFlags = flags("red_flags"),
            variants = variants.take(3)
        )
    }

    private fun parseApiError(raw: String, code: Int): String {
        val msg = runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return "Gemini ($code): ${msg.ifBlank { raw.take(160) }}"
    }
}
