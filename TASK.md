# GOAL
StyleReply — личное Android-приложение (Kotlin + Jetpack Compose) для анализа переписки и генерации вариантов ответа в стиле пользователя через прямой Gemini API key.

## Plan
1. [x] Запросить ТЗ, токен GitHub, выбрать вариант Gemini (выбран вариант 2: прямой API key)
2. [x] UI preview gate: 3 дизайна сделаны и открыты в Chrome (`ui-preview.html`), ждём выбор
3. [x] Scaffold: Gradle Kotlin + Compose + GitHub Actions build.yml
4. [x] Room (MessagePair, StyleProfile), парсер Telegram result.json (jackson streaming), ML Kit OCR, расчёт профиля стиля + обезличивание few-shot
5. [x] Gemini REST клиент, ViewModel, Compose-экраны (Import, Generate, Style, Settings), 3 палитры
6. [x] Получить рабочий GitHub токен, запушить, дождаться зелёного билда, выдать ссылку на APK

## Done
- Репозиторий: https://github.com/PooNya96/StyleReply
- Релиз v1.0 (дизайн 2 · Midnight Velvet): https://github.com/PooNya96/StyleReply/releases/download/v1.0/StyleReply-v1.0.apk
- CI финального коммита: success

## Decisions
- Package: `com.zyvo.stylereply`
- Gemini: прямой REST `generativelanguage.googleapis.com/v1beta/models/gemini-2.1-flash-lite-preview:generateContent` (fallback `gemini-2.0-flash`), ключ вводится в приложении и хранится локально в DataStore
- В облако уходит только текущий контекст + обезличенные few-shot пары (без имён/дат/ID)
- minSdk 26, compileSdk 35, Kotlin 2.0.21, Compose BOM 2024.12.01, AGP 8.7.3
- GitHub токен от пользователя пока placeholder `ghp_ваш_токен` — нужен реальный для пуша

## NOW
Весь код проекта готов локально (~/StyleReply). Preview открыт на http://127.0.0.1:8484/ui-preview.html. Ждём от пользователя: номер дизайна (1/2/3) и РЕАЛЬНЫЙ GitHub токен (`ghp_ваш_токен` был заглушкой, GitHub выдаёт 401).
