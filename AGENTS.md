# StyleReply

Личное Android-приложение (Kotlin + Jetpack Compose) для анализа переписки
и генерации ответов в стиле пользователя через прямой Gemini API key.
Package: `com.zyvo.stylereply`, repo: https://github.com/PooNya96/StyleReply

## Architecture
- `app/src/main/java/com/zyvo/stylereply/MainActivity.kt` — навигация, тема, Snackbar.
- `data/SettingsStore.kt` — DataStore `stylereply_settings`: `api_key`, `model`, `design`, `custom_base_url`, `provider` (`openrouter` по умолчанию / `deepseek` / `gemini`), `deepseek_api_key`, `openrouter_api_key`.
- `data/GeminiClient.kt` — `generate` (Gemini), `generateDeepSeek`, `generateOpenRouter`; `DEFAULT_BASE_URL`, `DEEPSEEK_CHAT_URL`, `OPENROUTER_CHAT_URL`; общие `buildSystemPrompt`/`buildUserPrompt`/`extractChatContent`/`parseResponse`/`parseApiError`; blocking OkHttp в `withContext(Dispatchers.IO)`.
- `data/MainViewModel.kt` — импорт, OCR, Room, генерация; выбирает провайдера по `settings.provider`, передаёт `customBaseUrl` для Gemini.
- `data/TelegramParser.kt`, `data/OcrParser.kt`, `data/StyleAnalyzer.kt`, `data/db/Entities.kt`.
- `ui/Screens.kt`, `ui/Theme.kt` — экраны и палитры; выбран дизайн `2 · Midnight Velvet`.
- `.github/workflows/build.yml` — GitHub Actions: `gradle assembleDebug --no-daemon --stacktrace`, release step `continue-on-error`.

## Build / verify
- Нет локальной Java/Gradle в Termux: пуш в `main` → CI `Build APK` → артефакт `app-debug.apk` → загрузка в GitHub Release через PAT.
- Стек: Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.27, Room 2.7.2, Compose BOM 2024.12.01, compileSdk 35, minSdk 26, JDK 17.

## Decisions
- Gemini: прямой API key (не Firebase); ключ и настройки локальны. В облако — только текущий контекст + обезличенные few-shot пары.
- v1.1: `withContext(Dispatchers.IO)` в `GeminiClient.generate` (fix `NetworkOnMainThreadException`).
- v1.2: поле «Custom Gemini Base URL»; пусто = Google, заполнено = `<root>/v1beta/models/<model>:generateContent?key=<key>`, например `https://gemini-proxy.poonya969.workers.dev`.
- v1.3: `GeminiClient.sanitizeBaseUrl` (убирает пробелы/кавычки, добавляет `https://` без схемы, убирает конечный `/`) и `resolveBaseUrl` (валидация через OkHttp `toHttpUrlOrNull`, понятная ошибка). Нормализация применяется и при сохранении, и при чтении DataStore — старые значения без схемы чинятся автоматически. Причина бага v1.2: OkHttp «Invalid URL host» из-за `:` в `:generateContent` при строке без схемы.

- v1.4: DeepSeek как альтернативная модель (переключатель «Модель: Gemini / DeepSeek», поле «DeepSeek API Key», по умолчанию Gemini). DeepSeek: `POST https://api.deepseek.com/chat/completions` без прокси, `Authorization: Bearer <key>`, `response_format: {"type":"json_object"}`, парсер общий с Gemini; пустой ключ → «Введите DeepSeek API Key в настройках».
- v1.5: по официальным документам (api-docs.deepseek.com, дек. 2026) `deepseek-chat` выведен; актуальные модели `deepseek-flash` (V4.1-Flash) и `deepseek-v4-pro`, `deepseek-chat` оставлен последним резервом. Добавлено `thinking: {"type":"disabled"}`, `max_tokens: 2000` и Logcat-логирование (тег `StyleReply`): URL (ключ маскируется), модель, HTTP-код, тело ответа при ошибке и stacktrace исключений.

- v1.6: OpenRouter как провайдер по умолчанию для новых установок (поле «OpenRouter API Key», переключатель Gemini / DeepSeek / OpenRouter). `POST https://openrouter.ai/api/v1/chat/completions`, `Authorization: Bearer <key>`, `HTTP-Referer`/`X-Title`, модели `nvidia/nemotron-3-super-120b-a12b:free` → `openrouter/free`, без `response_format` (совместимость с бесплатными моделями), общий `extractChatContent`/`parseResponse`. Кнопка генерации проверяет ключ активного провайдера, диалог настроек прокручивается.

## Current state
- Актуальный релиз: v1.6 https://github.com/PooNya96/StyleReply/releases/download/v1.6/StyleReply-v1.6.apk (CI run 52609284324 success).
