# aiYou

[![Build aiYou APK](https://github.com/felovdev/aiYou/actions/workflows/build-apk.yml/badge.svg?branch=main)](https://github.com/felovdev/aiYou/actions/workflows/build-apk.yml)
[![Latest APK](https://img.shields.io/github/v/release/felovdev/aiYou?include_prereleases&label=APK)](https://github.com/felovdev/aiYou/releases)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

**aiYou** — нативный Android-клиент для общения с нейросетями по вашему API-ключу.  
Kotlin · Jetpack Compose · Material You · MVVM + Clean Architecture · OpenAI-совместимый API.

Приложение вдохновлено чистотой интерфейсов ChatGPT и DeepSeek, но использует собственную
композицию в гайдлайнах Material Design 3 и не связано с этими компаниями.

## Скачать

Готовый APK собирается и публикуется автоматически на GitHub:

- **[GitHub Releases → aiYou.apk](https://github.com/felovdev/aiYou/releases)** — рекомендуется;
- [Artifacts последнего запуска](https://github.com/felovdev/aiYou/actions/workflows/build-apk.yml) —
  файл `aiYou.apk` хранится 30 дней.

Каждый пуш в `main` запускает сборку, unit-тесты и публикацию. Если секреты release-подписи не
заданы, собирается debug APK (пакет `dev.felov.aiyou.debug`). Если заданы — подписанный release APK
(пакет `dev.felov.aiyou`). Подробности — в разделе [«Сборка на GitHub»](#сборка-на-github).

APK **универсальный**: ABI-сплиты отключены, поэтому в один файл упакованы `arm64-v8a`,
`armeabi-v7a`, `x86` и `x86_64` — приложение устанавливается на телефоны, планшеты и эмуляторы
без выбора варианта под процессор.

## Возможности

### Чат

- Потоковый вывод ответа по **SSE** (`stream: true`): текст появляется по мере прихода чанков,
  без ожидания полного ответа.
- **Markdown**: абзацы, заголовки, жирный/курсивный/зачёркнутый текст, ссылки, цитаты, списки
  (включая вложенные), таблицы и горизонтальные разделители.
- **Блоки кода** с определением языка, подсветкой синтаксиса и кнопкой копирования.
- **Размышления reasoning-моделей** (DeepSeek Reasoner и совместимые) в сворачиваемой секции.
- Действия под ответом: **копировать**, **перегенерировать**, **остановить генерацию**.
- Остановка сохраняет уже полученную часть ответа; её можно перегенерировать.
- Если процесс приложения был убит во время генерации, при следующем запуске частичный ответ
  сохраняется, а пустые заготовки удаляются.

### История чатов

- На телефонах список чатов открывается в `ModalNavigationDrawer`; на планшетах и широких окнах
  он всегда виден как постоянная левая панель. Группировка по датам, поиск и удаление
  с подтверждением.
- Кнопка **«Новый чат»**, активный чат подсвечивается.
- Заголовок генерируется локально из первого сообщения (Markdown-разметка очищается,
  длинный текст аккуратно обрезается) — без лишнего сетевого запроса.
- История сообщений и чатов хранится локально в **Room** и доступна без сети.

### Провайдеры и настройки

- Пресеты **DeepSeek**, **OpenAI**, **OpenRouter** и **«Свой сервер»**.
- Ручной ввод `Base URL` и названия модели, подсказки популярных моделей для выбранного пресета.
- API-ключ с маскировкой и кнопкой показа/скрытия.
- Системный промпт и температура `0…2` с шагом `0.1`.
- Тема: **системная / светлая / тёмная**.
- **Динамические цвета Material You** на Android 12+ и фирменная индиго-палитра на более старых
  версиях или при выключенном переключателе.
- Автосохранение настроек.

### Интерфейс

- `ModalNavigationDrawer`, `TopAppBar`, `Scaffold`, `LazyColumn`, плавающее поле ввода
  со скруглением 28 dp, скруглённые карточки сообщений.
- Учёт `WindowInsets`: статус-бар, навигационная панель, IME и горизонтальные системные
  вырезы; объединение `navigationBars ∪ ime` не удваивает отступ, клавиатура не перекрывает
  поле ввода.
- **Адаптивность под планшеты и телефоны.** Двухпанельная компоновка включается на широких
  и достаточно высоких окнах (планшеты, складные устройства, ландшафт планшета), но не на
  телефонах в альбомной ориентации с малой высотой. Ширина панели чатов — 288/320/340 dp
  в зависимости от ширины экрана, контент диалога ограничен 840 dp, настроек — 760 dp
  и центрируется, поэтому на больших экранах строки не растягиваются на всю ширину.
- Светлая и тёмная темы, динамическая палитра, типографика и формы Material 3.
- Пустой экран нового чата — только фирменный знак, приветствие и короткий подзаголовок,
  без шаблонных промптов и лишних карточек.

## Быстрый старт

1. Скачайте `aiYou.apk` из [Releases](https://github.com/felovdev/aiYou/releases) и установите
   (разрешите установку из неизвестных источников, если Android попросит).
2. Откройте **Настройки** (шестерёнка в верхней панели или в боковом меню).
3. Выберите провайдера или заполните `Base URL` и `Модель` вручную.
4. Вставьте API-ключ. Нажмите «Назад» — настройки уже сохранены.
5. Напишите сообщение. Ответ начнёт появляться сразу по мере генерации.

### Пресеты

| Пресет | Base URL по умолчанию | Модель по умолчанию | Подсказки моделей |
|---|---|---|---|
| DeepSeek | `https://api.deepseek.com/v1` | `deepseek-chat` | `deepseek-chat`, `deepseek-reasoner` |
| OpenAI | `https://api.openai.com/v1` | `gpt-4o` | `gpt-4o`, `gpt-4o-mini`, `gpt-4.1`, `gpt-4.1-mini` |
| OpenRouter | `https://openrouter.ai/api/v1` | `deepseek/deepseek-chat` | `deepseek/deepseek-chat`, `openai/gpt-4o-mini`, `anthropic/claude-3.5-sonnet` |
| Свой сервер | — | — | любые модели вашего сервера |

Популярные модели — лишь подсказки: актуальный идентификатор всегда можно ввести вручную.

### Локальные серверы

Подойдёт любой сервер с OpenAI-совместимым `POST /chat/completions`, например LM Studio, Ollama
или vLLM. В приложении разрешён HTTP для локальных адресов:

- эмулятор Android → LM Studio/Ollama на компьютере: `http://10.0.2.2:1234/v1` или
  `http://10.0.2.2:11434/v1`;
- реальное устройство → компьютер в той же Wi-Fi сети: `http://192.168.x.x:1234/v1`.

Для локальных серверов API-ключ обычно можно оставить пустым. Если сервер требует ключ,
укажите его как обычно. Для удалённых провайдеров используйте только HTTPS.

### Как формируется адрес запроса

| Введённый Base URL | Итоговый URL |
|---|---|
| `https://api.openai.com/v1` | `https://api.openai.com/v1/chat/completions` |
| `https://api.openai.com` | `https://api.openai.com/v1/chat/completions` |
| `https://gateway.example.com/openai/v1` | `https://gateway.example.com/openai/v1/chat/completions` |
| `https://gateway.example.com/v1/chat/completions` | без изменений |
| `http://10.0.2.2:11434/v1` | `http://10.0.2.2:11434/v1/chat/completions` |

Запрос отправляется с заголовком `Authorization: Bearer <ключ>` (если ключ задан) и телом:

```json
{
  "model": "deepseek-chat",
  "messages": [
    { "role": "system", "content": "…" },
    { "role": "user", "content": "…" }
  ],
  "stream": true,
  "temperature": 0.7
}
```

Парсер потока понимает `choices[0].delta.content`, `reasoning_content` (DeepSeek),
альтернативное поле `reasoning`, `finish_reason`, маркер `[DONE]`, SSE-комментарии
и нестриминговый ответ `choices[0].message` на случай, если сервер проигнорировал `stream`.
Поле `reasoning_content` не отправляется обратно в API в следующих запросах.

## Архитектура

MVVM + Clean Architecture с однонаправленным потоком данных и ручным DI (`AppContainer`).

```text
┌──────────────────────────── ui (Compose + ViewModel) ─────────────────────────────┐
│  ChatScreen / ChatDrawer / SettingsScreen                                         │
│  ChatViewModel (StateFlow<ChatUiState>)   SettingsViewModel (StateFlow<AiSettings>)│
└───────────────────────────────────┬───────────────────────────────────────────────┘
                                    │ use cases
┌───────────────────────────────────▼───────────────────────────────────────────────┐
│ domain                                                                            │
│  Chat, ChatMessage, AiSettings, ProviderPreset, CompletionEvent                   │
│  ChatRepository, SettingsRepository (интерфейсы)                                  │
│  SendMessageUseCase, RegenerateResponseUseCase, StreamAssistantReplyUseCase …     │
│  ChatTitleGenerator, EndpointUrl                                                  │
└───────────────────────────────────▲───────────────────────────────────────────────┘
                                    │ реализации
┌───────────────────────────────────┴───────────────────────────────────────────────┐
│ data                                                                              │
│  Room: AppDatabase, ChatDao, ChatEntity, MessageEntity                            │
│  Retrofit + OkHttp: AiApiService (@Streaming), EndpointResolver, ChatStreamParser │
│  EncryptedSharedPreferences: EncryptedSettingsStore + SettingsRepositoryImpl      │
└───────────────────────────────────────────────────────────────────────────────────┘
```

### Структура проекта

```text
aiYou/
├── .github/workflows/build-apk.yml     # сборка, тесты, APK, Release
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/dev/felov/aiyou/
│       │   ├── AiYouApplication.kt
│       │   ├── MainActivity.kt
│       │   ├── core/di/AppContainer.kt
│       │   ├── data/
│       │   │   ├── local/               # Room: сущности, DAO, база
│       │   │   ├── prefs/               # EncryptedSharedPreferences + vault ключей
│       │   │   ├── remote/              # Retrofit/OkHttp, SSE-парсер, ошибки, URL
│       │   │   └── repository/          # реализации доменных репозиториев
│       │   ├── domain/
│       │   │   ├── model/               # модели и ошибки
│       │   │   ├── repository/          # контракты
│       │   │   ├── usecase/             # бизнес-сценарии
│       │   │   └── util/                # заголовки чатов, разбор URL
│       │   └── ui/
│       │       ├── chat/                # чат, Drawer, сообщения, ввод
│       │       ├── settings/            # настройки
│       │       ├── adaptive/            # выбор одно-/двухпанельной компоновки
│       │       ├── components/markdown/ # парсер MD, рендер, код, подсветка
│       │       ├── AiYouApp.kt          # NavHost и граф экранов
│       │       └── theme/               # Material You, палитра, типографика
│       └── test/                        # JUnit-тесты парсеров и утилит
├── gradle/libs.versions.toml            # version catalog
├── LICENSE                              # GPL-3.0
└── README.md
```

### Ключевые решения

- **Потоковый слой.** Retrofit-метод помечен `@Streaming`, возвращает `Response<ResponseBody>`;
  OkHttp читает тело построчно, `ChatStreamParser` превращает SSE-строки в `CompletionEvent`.
  `readTimeout` отключён, потому что reasoning-модели могут долго «думать» до первого токена.
  Отмена корутины отменяет HTTP-вызов и сохраняет уже полученный текст.
- **Сохранение во время стрима.** `ChatViewModel` буферизует дельты и записывает прогресс в Room
  не чаще чем раз в ~80 мс; финальный текст сохраняется атомарно. Это даёт плавный «печатный»
  эффект без записи в базу на каждый токен.
- **Состояние UI.** Единственный `StateFlow<ChatUiState>`; сообщения приходят из Room,
  поэтому UI не дублирует источник истины. Переключение чатов отменяет сбор старого потока.
- **Заголовок чата.** Локальный `ChatTitleGenerator`: убирает Markdown, берёт первую значимую
  строку, обрезает по границе слова до 44 символов и добавляет многоточие.
- **Пресет определяется по хосту `Base URL`**, а не хранится отдельно. Ручное изменение адреса
  сразу переводит интерфейс в режим «Свой сервер» и убирает подсказки чужого провайдера.
- **Адаптивная компоновка.** `adaptiveChatSpec()` выбирает одно- или двухпанельный режим по
  ширине и высоте окна; выбор реагирует на поворот, разделённый экран и смену ориентации
  складного устройства. Для телефонов сохраняется привычный Drawer и полноширинный чат.

## Безопасность и приватность

- API-ключи и настройки хранятся в **`EncryptedSharedPreferences`**: мастер-ключ создаётся
  через **Android Keystore** (AES-256-GCM для значений, AES-256-SIV для ключей хранилища).
- Каждый API-ключ привязан к origin (`scheme://host:port`) своего `Base URL` и лежит в vault
  под SHA-256-хешем origin. Ключ DeepSeek не уйдёт на OpenAI или сторонний сервер при смене
  адреса; при возврате к прежнему провайдеру ключ подставляется автоматически.
- Ключ не пишется в логи и не включается в APK. Резервное копирование приложения отключено
  (`android:allowBackup="false"`).
- История чатов хранится только на устройстве, в локальной базе Room. В приложении нет
  аналитики, рекламы и собственного сервера; сообщения отправляются только на выбранный Base URL.
- `usesCleartextTraffic="true"` включён намеренно — для локальных HTTP-серверов (LM Studio,
  Ollama). Для удалённых провайдеров используйте HTTPS: трафик по HTTP не шифруется.
- В настройках есть раздел «О приложении» со ссылкой на исходный код и лицензию.

## Сборка на GitHub

Workflow: [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml)

**Триггеры:** push в `main` и ручной запуск `workflow_dispatch`.

**Что делает job:**

1. Ставит JDK 17 (Temurin), Android platform 35 и build-tools 35.0.0.
2. Если заданы все четыре секрета подписи — декодирует keystore и запускает
   `testDebugUnitTest assembleRelease`.
3. Иначе запускает `testDebugUnitTest assembleDebug` (APK подписывается debug-ключом runner'а).
4. Копирует итог в `dist/aiYou.apk`, считает SHA-256, пишет сводку.
5. Загружает артефакт **`aiYou-apk`** (файл `aiYou.apk`, хранение 30 дней).
6. Создаёт/обновляет **prerelease** с тегом `build-<номер запуска>` и прикрепляет `aiYou.apk`.

Если сборка упала, Release не создаётся. Повторный запуск workflow с тем же номером
перезаписывает APK в существующем релизе.

### Подписанный release APK

Добавьте в **Settings → Secrets and variables → Actions** репозитория:

| Секрет | Что содержит |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | keystore (JKS/PKCS12), закодированный в base64 без переносов строк |
| `ANDROID_KEYSTORE_PASSWORD` | пароль keystore |
| `ANDROID_KEY_ALIAS` | alias ключа |
| `ANDROID_KEY_PASSWORD` | пароль ключа |

Пример создания keystore и секретов (Linux/macOS):

```bash
keytool -genkeypair -v -keystore aiyou-release.jks -alias aiyou \
  -keyalg RSA -keysize 2048 -validity 10000

base64 -w0 aiyou-release.jks > aiyou-release.b64   # на macOS: base64 -i aiyou-release.jks
gh secret set ANDROID_KEYSTORE_BASE64 --repo felovdev/aiYou < aiyou-release.b64
gh secret set ANDROID_KEYSTORE_PASSWORD --repo felovdev/aiYou
gh secret set ANDROID_KEY_ALIAS --repo felovdev/aiYou
gh secret set ANDROID_KEY_PASSWORD --repo felovdev/aiYou
```

Не коммитьте keystore и пароли: `.gitignore` исключает `*.jks`, `*.keystore`, `*.b64` и
`keystore.properties`. Без секретов APK собирается и устанавливается как debug-сборка;
для стабильных обновлений «поверх» предыдущей версии настройте постоянный release-ключ.

### Локальная сборка для разработки

Нужны JDK 17 и Android SDK с platform 35. Команды выполняются из корня репозитория:

```bash
./gradlew testDebugUnitTest          # unit-тесты
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease            # без env-переменных будет unsigned APK
```

Для подписанного release локально задайте те же переменные, что использует workflow:
`AIYOU_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
`ANDROID_KEY_PASSWORD`.

## Тесты

Unit-тесты на JVM (JUnit 4) запускаются в CI перед сборкой APK:

- `ChatStreamParserTest` — дельты текста, `reasoning_content`/`reasoning`, `finish_reason`,
  `[DONE]`, нестриминговый ответ, ошибки SSE и повреждённый JSON;
- `EndpointResolverTest` — нормализация Base URL, версии пути, query, локальные адреса, ошибки;
- `AiErrorMapperTest` — понятные сообщения для 400/401/404/429/5xx и сетевых сбоев;
- `ChatTitleGeneratorTest` — очистка Markdown, границы слов, пустые и слишком длинные сообщения;
- `EndpointUrlTest` и `ProviderPresetTest` — origin для vault ключей, локальные хосты, пресеты;
- `MarkdownParserTest` — заголовки, абзацы, списки, таблицы, цитаты, незакрытые блоки кода;
- `ChatRepositoryImplStreamingTest` — реальный HTTP-обмен через MockWebServer: `@Streaming`/SSE,
  URL `/chat/completions`, заголовки, JSON-тело, reasoning, отсутствие ключа и HTTP-ошибки;
- `SettingsRepositoryImplTest` — изоляция ключей по origin, возврат ключа при смене провайдера,
  пресет «Свой сервер», ограничение температуры и сохранение настроек;
- `AdaptiveLayoutTest` — выбор одно-/двухпанельного режима для телефонов, планшетов и широких окон.

## Ограничения

- Поддерживаются текстовые модели с OpenAI-совместимым `POST /chat/completions`. Вложения,
  генерация изображений, tool/function calling, файлы и голосовой ввод не реализованы.
- Авторизация — `Authorization: Bearer`. Провайдеры с другой схемой (например, Azure API
  Management с `api-key` и обязательным `api-version`) потребуют отдельного адаптера.
- Облачной синхронизации нет: история живёт на устройстве и удаляется вместе с данными приложения.
- Заголовок чата создаётся локально из первого сообщения; это не LLM-пересказ.
- Пока идёт генерация, новое сообщение отправить нельзя — сначала остановите текущий ответ.
- Интерфейс приложения на русском языке.

## Лицензия

Проект распространяется по лицензии **GNU General Public License v3.0 (GPL-3.0)**.
Полный текст — в файле [LICENSE](LICENSE). Вы можете использовать, изучать, изменять и
распространять приложение на условиях GPL-3.0; производные работы должны распространяться
под той же лицензией с предоставлением исходного кода.

Исходный код: [github.com/felovdev/aiYou](https://github.com/felovdev/aiYou)

ChatGPT, OpenAI, DeepSeek, OpenRouter, Android и другие названия являются товарными знаками
их владельцев. aiYou — независимый проект и не аффилирован с ними.
