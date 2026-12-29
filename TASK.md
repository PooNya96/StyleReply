# GOAL
StyleReply — личное Android-приложение (Kotlin + Jetpack Compose) для анализа переписки и генерации вариантов ответа в стиле пользователя через прямой Gemini API key.

## Plan
1. [x] Запросить ТЗ, токен GitHub, выбрать вариант Gemini (выбран вариант 2: прямой API key)
2. [x] UI preview gate: 3 дизайна сделаны и открыты в Chrome (`ui-preview.html`), ждём выбор
3. [x] Scaffold: Gradle Kotlin + Compose + GitHub Actions build.yml
4. [x] Room (MessagePair, StyleProfile), парсер Telegram result.json (jackson streaming), ML Kit OCR, расчёт профиля стиля + обезличивание few-shot
5. [x] Gemini REST клиент, ViewModel, Compose-экраны (Import, Generate, Style, Settings), 3 палитры
6. [x] Получить рабочий GitHub токен, запушить, дождаться зелёного билда, выдать ссылку на APK
7. [x] Cloudflare Worker-прокси для Gemini: https://gemini-proxy.poonya969.workers.dev
8. [x] Настройка «Custom Gemini Base URL» в SettingsDialog + передача в GeminiClient, v1.2
9. [x] Пересобрать APK v1.2 в CI (run 52594427584 success) и выдать ссылку
10. [x] v1.3: нормализация Custom Gemini Base URL (пробелы, авто-https://, валидация OkHttp), CI run 52597513796 success
11. [x] v1.4: поддержка DeepSeek API (переключатель модели, поле ключа, Chat Completions без прокси), CI run 52598814537 success
12. [x] v1.5: фикс модели DeepSeek (`deepseek-flash`, резерв `deepseek-v4-pro`), `thinking=disabled`, Logcat-диагностика, CI run 52603685994 success
13. [x] v1.6: OpenRouter (бесплатные модели, по умолчанию для новых установок), CI run 52609284324 success

## Done
- Репозиторий: https://github.com/PooNya96/StyleReply
- Релиз v1.6 (актуальный): https://github.com/PooNya96/StyleReply/releases/download/v1.6/StyleReply-v1.6.apk
- Релиз v1.2: https://github.com/PooNya96/StyleReply/releases/download/v1.2/StyleReply-v1.2.apk
- Релиз v1.1: https://github.com/PooNya96/StyleReply/releases/download/v1.1/StyleReply-v1.1.apk
- v1.0: https://github.com/PooNya96/StyleReply/releases/download/v1.0/StyleReply-v1.0.apk
- Fix v1.1: `GeminiClient.generate` обёрнут в `withContext(Dispatchers.IO)` (OkHttp blocking execute ушёл с главного потока), `_result`/`_error` обновляются в Main через `viewModelScope.launch`. CI success.

## Decisions
- Package: `com.zyvo.stylereply`
- Дизайн выбран: `2 · Midnight Velvet`
- Gemini: прямой REST `https://generativelanguage.googleapis.com/v1beta/models/<model>:generateContent?key=<key>` по умолчанию; при заполнении «Custom Gemini Base URL» (например `https://gemini-proxy.poonya969.workers.dev`) запросы идут через `<root>/v1beta/models/...`. Ключ хранится локально в DataStore.
- В облако уходит только текущий контекст + обезличенные few-shot пары (без имён/дат/ID)
- minSdk 26, compileSdk 35, Kotlin 2.0.21, Compose BOM 2024.12.01, AGP 8.7.3
- GitHub токен от пользователя пока placeholder `ghp_ваш_токен` — нужен реальный для пуша

## NOW
v1.6 собран, CI зелёный, APK загружен в релиз v1.6. Ждём проверки OpenRouter с бесплатным ключом.
