# StyleReply

Личное Android-приложение (Kotlin + Jetpack Compose) для анализа переписки
и генерации ответов в стиле пользователя через прямой Gemini API key.
Package: `com.zyvo.stylereply`, repo: https://github.com/PooNya96/StyleReply

## Architecture
- `app/src/main/java/com/zyvo/stylereply/MainActivity.kt` — навигация, тема, Snackbar.
- `data/SettingsStore.kt` — DataStore `stylereply_settings`: `api_key`, `model`, `design`, `custom_base_url`.
- `data/GeminiClient.kt` — REST `generateContent`; `DEFAULT_BASE_URL = https://generativelanguage.googleapis.com`; blocking OkHttp выполняется в `withContext(Dispatchers.IO)`.
- `data/MainViewModel.kt` — импорт, OCR, Room, генерация; передаёт `customBaseUrl` в `GeminiClient.generate`.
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

## Current state
- Актуальный релиз: v1.3 https://github.com/PooNya96/StyleReply/releases/download/v1.3/StyleReply-v1.3.apk (CI run 52597513796 success).
