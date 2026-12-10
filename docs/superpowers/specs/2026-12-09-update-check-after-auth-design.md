# Проверка обновлений после авторизации и индикатор в настройках

**Дата:** 2026-12-09
**Уточнено:** 2026-12-10 (учтены замечания по выбору канала, показу ошибок,
сохранению прогресса этапов и отображению актуального канала)
**Ветка:** `fix/update-check-after-auth` (создана от `develop`)
**Статус:** черновик на согласование
**Область:** `jvmApp`, `core:update`, `features:authorization`, `features:settings`, `webShell`, `webResources`

---

## 1. Контекст

На сервере опубликована версия `1.5.0-alpha.0` (техническая `1.5.1000`), на устройстве
запущена `1.4.0-alpha.1` (техническая `1.4.1001`). Обновление не устанавливается.

Проверка показала две независимые причины для двух разных точек входа:

1. **JVM-приложение не запускает проверку обновлений.** `checkUpdate()` вызывается только
   в тестах. В production-коде `jvmApp/main.kt` читает `checkUpdateState`, но никогда не
   переводит его из `Idle`, поэтому `startUpdate()` сразу выходит.
2. **Web-гейт (webShell) может уводить пользователя на старую сборку.** Для канала,
   у которого нет опубликованного таргета (сейчас это `prod` и `dev.rc`), гейт делает
   fallback на `localStorage.lastUrl`. Если там лежит старая или уже удалённая версия,
   пользователь остаётся на ней или получает 404.

По решению владельца продукта:

- проверка выполняется **после успешной авторизации**;
- при наличии обновления приложение **само скачивает и устанавливает** его;
- на странице настроек показывается карточка обновления с **бесконечным круговым
  индикатором** и текстом текущего этапа; при ошибке в той же карточке раскрывается
  блок «Ошибка обновления» с подробным текстом, который можно скопировать;
- политику выбора канала **упрощаем**: `selected` → все `allowed` по порядку →
  `DEFAULT_CHANNEL`. Последний известный канал в выборе не участвует, добавляем
  диагностические логи;
- если ни один канал, включая `DEFAULT_CHANNEL`, не опубликован: web показывает
  ошибку, JVM разлогинивает пользователя и оставляет его на экране авторизации
  с сообщением «Нет доступной версии»;
- Service Worker **перестаёт кэшировать сборки приложения** и обслуживает только гейт.

---

## 2. Подтверждённые факты (проверено 2026-12-09)

### 2.1. Серверный манифест

URL: `https://helpdesk.lpmti.ru/helpdesk-app/v2/update-manifest-v4.json`

| Канал | Windows | macOS | web | Комментарий |
|-------|---------|-------|-----|-------------|
| `dev.canary` | `1.5.1000`, hash/size заполнены | `1.5.1000` | `1.5.1000` | Опубликован |
| `dev.rc` | hash/size `null` | `null` | `null` | Не опубликован |
| `prod` | hash/size `null` | `null` | `null` | Не опубликован |

`UpdateManifestV4Mapper` считает таргет неопубликованным при пустом `hash` или
неположительном `size` и возвращает `null`, поэтому `targetFor(prod)` и `targetFor(dev.rc)`
дают `null`.

### 2.2. Файл каналов

URL: `https://helpdesk.lpmti.ru/helpdesk-app/v2/users-settings/channels.json`

- `default`: `allowed = ["dev.canary", "prod"]`, `selected = "prod"`.
- Всего 3 пользовательские записи: 2 с `selected = "dev.canary"`, 1 без `selected`
  с `allowed = ["dev.rc"]`.

Следствие: новый или неизвестный пользователь получает канал `prod` через поле
`selected`, у которого сейчас нет публикации. Это отдельная серверная настройка,
не дефект кода. Если `channels.json` недоступен или записи для пользователя нет,
выбор после перебора `allowed` завершается на клиентском `DEFAULT_CHANNEL` =
`prod`; последний известный канал больше не используется. Поэтому тестировщиков
alpha/beta нужно прописывать в `channels.json`: для них публикуется `dev.canary`,
а `prod` до релиза не опубликован.

### 2.3. Web-гейт

- Для `dev.canary` ссылка `https://helpdesk.lpmti.ru/helpdesk-app/v2/channels/dev/canary/web/1.5.1000/`
  отдаёт `200 text/html`; `webApp.js` (56.9 МБ) и `styles.css` доступны по относительным
  путям. Редирект на актуальную canary-сборку работает.
- Для `prod` таргет не опубликован. Сейчас `GateApp` выбирает канал
  `ChannelSelection.select(...)` → `prod`, получает `null` из `manifest.targetFor(prod)`
  и делает редирект на `storage.lastUrl`. По данному решению фолбэк убирается, и гейт
  показывает ошибку «Нет доступной версии». Так как клиентский `DEFAULT_CHANNEL` —
  `prod`, этот путь основной для пользователей без записи в `channels.json`.
- Старая сборка `.../channels/dev/canary/web/1.4.1001/` сейчас отдаёт **404**.
  После устранения `lastUrl`-фолбэка такой ответ больше не приводит к редиректу на
  удалённую версию — пользователь сразу видит ошибку.

### 2.4. Service Worker

- `update-sw.js` лежит рядом с гейтом: `/helpdesk-app/pwa/update-sw.js`.
- `GateServiceWorker.ensureServiceWorker()` регистрирует его без `scope`, поэтому
  область действия — `/helpdesk-app/pwa/`.
- Сборки приложения лежат в `/helpdesk-app/v2/channels/...`, то есть **вне scope**.
  Ветка `cacheFirst` для `/channels/` в `update-sw.js` фактически недостижима:
  SW не перехватывает эти запросы.
- Заголовок `Service-Worker-Allowed` сервер не отдаёт, расширить scope одним
  изменением кода нельзя.

### 2.5. Причина отсутствия проверки на JVM

- `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/main.kt:30-33`:

  ```kotlin
  LaunchedEffect(Unit) {
      if (updateManager.checkUpdateState.value is CheckUpdateState.Available) {
          updateManager.startUpdate()
      }
  }
  ```

- `AppUpdateManagerImpl.startUpdate()` (`AppUpdateManagerImpl.kt:75-77`) выходит, если
  состояние не `Available`.
- `AppUpdateManagerImpl.checkUpdate()` никогда не вызывается из приложения.
- Сам расчёт обновления корректен: при `installed = 1.4.1001` и `available = 1.5.1000`
  `availableVersion > installedVersion` истинно.

---

## 3. Цели и границы

### 3.1. Цели

1. После успешной авторизации (вход по паролю или восстановление сессии) запускать
   проверку обновления с email авторизованного пользователя.
2. При наличии более новой версии автоматически запускать существующий пайплайн
   установки: загрузка → проверка размера и SHA-256 → целостность zip → распаковка →
   замена файлов → перезапуск.
3. Показывать на странице настроек карточку обновления с текущим этапом,
   бесконечным круговым индикатором и процентом выполнения этапа (как только UI
   будет готов его отображать), пока процесс не завершён.
4. Не показывать карточку, если обновлений нет или платформа не поддерживает
   обновления. Если проверка/установка завершилась ошибкой, карточка остаётся и
   показывает раскрывающийся блок с подробным текстом ошибки.
5. Убрать мёртвую ветку кэширования сборок из Service Worker и явно зафиксировать,
   что SW обслуживает только гейт.
6. Добавить в гейт диагностические логи выбора канала и результата резолва таргета
   без персональных данных.
7. Проверить и описать корректность редиректа гейта на актуальную сборку выбранного
   канала.
8. Если ни один канал, включая `DEFAULT_CHANNEL`, не имеет опубликованной сборки:
   на web показать ошибку, на JVM не запускать пайплайн установки, разлогинить
   пользователя и оставить его на экране авторизации с сообщением
   «Нет доступной версии».
9. Показывать в настройках актуальный канал, определённый серверными настройками
   пользователя, а не константу `prod`.

### 3.2. Не-цели

- Не использовать последний известный канал при выборе: политика для всех таргетов —
  `selected → все allowed по порядку → DEFAULT_CHANNEL`. Ветка с `lastChannel` в
  web-гейте не достижима (резолвом версии занимается бутстрап-оболочка) и удаляется.
- Не добавлять кнопку ручного запуска обновления и не менять пайплайн установки.
- Не менять формат манифеста, DTO и мапперы.
- Не добавлять индикатор обновления вне страницы настроек (никаких глобальных баннеров).
- Не переносить JVM-модели `UpdateState`, `CheckUpdateState`, `AvailableUpdate` и
  `CurrentStageState` в `commonMain`; данные, нужные UI (этап, процент, текст ошибки),
  проходят через общий статус `AppUpdateStatus`.
- Не исправлять удаление старых версий с сервера и не менять деплой в этой задаче.
- Не трогать неиспользуемый модуль `features:update` (см. раздел 12).

### 3.3. Анти-цели

- Блокировать навигацию на время загрузки/установки. Короткое ожидание результата
  проверки версии перед переходом допустимо: без него нельзя реализовать разлогин
  при отсутствии доступной версии.
- Показывать в UI или логах email и URL с токенами. Подробный текст ошибки в карточке
  очищается от чувствительных данных до показа и копирования.
- Дублировать экран настроек через `expect/actual`.
- Запускать повторные проверки/загрузки в цикле после ошибки.
- Оставлять два независимых триггера проверки (в `main.kt` и после авторизации).

---

## 4. Принятые решения

| Вопрос | Решение |
|--------|---------|
| Когда проверять | После успешной авторизации: вход по паролю и восстановление сессии |
| Что делать при наличии обновления | Скачать и установить автоматически, затем перезапуск |
| Что показывать в настройках | Карточка: заголовок, версия, текст этапа, бесконечный `CircularProgressIndicator`, процент этапа (для будущего UI) |
| Выбор канала | `selected` → все `allowed` по порядку → `DEFAULT_CHANNEL` (клиентская константа, сейчас `prod`) для всех таргетов; последний известный канал не используется |
| Нет доступной версии | web — ошибка на гейте; JVM — установка не запускается, разлогин и экран авторизации с «Нет доступной версии» |
| Канал в настройках | Берётся из результата проверки (`channelAccessState.current.alias`), а не из клиентской константы |
| Service Worker | Убрать `cacheFirst` для сборок, оставить SW для гейта |
| Связь JVM-менеджера с общими экранами | Тонкий общий контракт `AppUpdateService` + JVM-адаптер |
| Повторный запуск проверки | Один раз за процесс; повтор — при следующем запуске приложения |
| Показ ошибки обновления | Та же карточка: «Ошибка обновления» и раскрывающийся блок с подробным текстом, который можно скопировать; в лог не пишем |
| Сохранение прогресса | `AppUpdateStatus.InProgress.progress` несёт процент из `CurrentStageState.Progress`; JVM-модели в `commonMain` не переносятся |

---

## 5. Рассмотренные подходы

### Подход A — тонкий общий контракт + JVM-адаптер (**выбран**)

В `core:update:api/commonMain` добавляется `AppUpdateService` с
`StateFlow<AppUpdateStatus>`, `StateFlow<String?>` для эффективного канала и
`suspend fun onAuthorized(email)`, возвращающей исход проверки. JVM-адаптер в
`core:update:impl/jvmMain` переводит существующие `checkUpdateState`/`updateState`/
`channelAccessState` в общий статус. Для web регистрируется реализация, которая
ничего не проверяет и берёт канал из `CurrentChannelProvider`.

Плюсы:

- общие ViewModel зависят от стабильного контракта, а не от внутренностей установщика;
- JVM-пайплайн не меняется;
- web-сборка не тянет JVM-код;
- легко тестируется фейками;
- общий статус сохраняет процент этапа и текст ошибки, поэтому глубокие JVM-модели
  не протекают в UI, но данные для будущего UI не теряются.

Минусы: один тонкий слой маппинга `UpdateState → AppUpdateStatus`, который к тому же
служит границей архитектуры (см. §5.1).

### Подход B — перенести JVM-модели в `commonMain`

`UpdateState`, `CheckUpdateState`, `AvailableUpdate`, типизированный `UpdateChannel`
переезжают в общий source set, настройки подписываются на `AppUpdateManager` напрямую.

Плюсы: меньше классов. Минусы: внутренние этапы установщика протекают в общий UI,
затрагивается больше файлов и тестов, web получает лишние типы. Отклонён.

### Подход C — `expect/actual` для экрана настроек

Общий экран получает платформенную реализацию карточки. Плюсы: изоляция. Минусы:
дублирование UI и логики, расхождение текстов. Отклонён.

### 5.1. Решение по сохранению прогресса этапа

`CurrentStageState.Progress.value` (0..100) живёт в `core/update/api/jvmMain`, то есть
недоступен общему UI. Три варианта:

1. **Дополнить `UpdateState` новыми состояниями, переиспользовав `CurrentStageState`.**
   Отклонён: это утолщает JVM-модель, не решает задачу доставки данных в `commonMain`
   и дублирует уже существующий `AppUpdateStatus`.
2. **Перенести `CurrentStageState`/`UpdateState` в `commonMain`.** Отклонён по тем же
   причинам, что и подход B: внутренние этапы установщика протекают в общий UI,
   web получает лишние JVM-типы, затрагиваются чужие тесты.
3. **Обогатить общий `AppUpdateStatus` (**выбрано**).** `InProgress` получает поле
   `progress: Float?`, `Failed` — `details: String?`. JVM-адаптер остаётся единственным
   местом перевода `UpdateState`/`CheckUpdateState` в общий статус.

Обоснование: это и есть граница чистой архитектуры — common-слой зависит только от своего
контракта, а JVM-специфичные модели остаются в JVM-source-set. Маппинг — чистая
функция без сайд-эффектов, её легко покрыть табличными тестами на всех вариантах
`UpdateState` и `CurrentStageState`. Прогресс и текст ошибки не потеряются: когда UI
настроек научится их показывать, менять контракт и адаптер не придётся.

Отдельный маппер `AppUpdatePhase → StringResource` в настройках остаётся: он
преобразует этап в ресурс, а не дублирует JVM-модель.

---

## 6. Архитектура

### 6.1. Общий контракт

Новый файл: `core/update/api/src/commonMain/kotlin/domain/AppUpdateService.kt`,
пакет `domain`.

```kotlin
package domain

import kotlinx.coroutines.flow.StateFlow

/**
 * Проверка и установка обновлений, доступные общему UI.
 *
 * Реализация на JVM запускает существующий AppUpdateManager,
 * на web используется [NoOpAppUpdateService].
 */
interface AppUpdateService {
    /** Текущее состояние обновления для UI. */
    val state: StateFlow<AppUpdateStatus>

    /** Эффективный канал проверки; null, если проверка ещё не запускалась. */
    val channel: StateFlow<String?>

    /**
     * Вызывается после успешной авторизации. suspend нужен, чтобы вызывающий
     * дождался результата проверки перед переходом на главный экран.
     *
     * @param email email авторизованного пользователя; null, если он неизвестен.
     */
    suspend fun onAuthorized(email: String?): UpdateCheckOutcome
}

/** Исход проверки, который нужен экрану авторизации до перехода. */
sealed interface UpdateCheckOutcome {
    /** Продолжить вход: обновления нет или установка запущена в фоне. */
    data object Continue : UpdateCheckOutcome

    /** Нет доступной версии: сбросить сессию и остаться на экране входа. */
    data object NoVersionAvailable : UpdateCheckOutcome
}

/** Состояние обновления, которое умеет отображать общий UI. */
sealed interface AppUpdateStatus {
    /** Карточку показывать не нужно: обновлений нет или платформа их не поддерживает. */
    data object Hidden : AppUpdateStatus

    /** Проверка или установка идёт. */
    data class InProgress(
        val phase: AppUpdatePhase,
        val version: String? = null,
        /** Процент текущего этапа 0..100 из CurrentStageState.Progress; null, если неизвестен. */
        val progress: Float? = null,
        val secondsToRestart: Int? = null,
    ) : AppUpdateStatus

    /** Ошибка проверки или установки: карточка остаётся и показывает детали. */
    data class Failed(
        val phase: AppUpdatePhase? = null,
        val details: String? = null,
    ) : AppUpdateStatus
}

/** Этапы, которые видит пользователь. */
enum class AppUpdatePhase {
    CHECKING,
    DOWNLOADING,
    VERIFYING,
    UNPACKING,
    INSTALLING,
    CLEANING,
    RESTARTING,
}

/** Реализация для платформ без обновлений (web). */
class NoOpAppUpdateService(
    initialChannel: String? = null,
) : AppUpdateService {
    override val state: StateFlow<AppUpdateStatus> =
        MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Hidden)
    override val channel: StateFlow<String?> = MutableStateFlow(initialChannel)

    override suspend fun onAuthorized(email: String?): UpdateCheckOutcome =
        UpdateCheckOutcome.Continue
}
```

Требования:

- файл не импортирует JVM-классы;
- `NoOpAppUpdateService` не пишет логов и не меняет состояние;
- `Failed.details` — уже очищенный от чувствительных данных текст; само исключение
  в общий статус не попадает;
- `progress` — процент текущего этапа 0..100; текущий UI может его не показывать,
  но контракт должен его нести для будущего отображения.

### 6.2. JVM-адаптер

Новый файл:
`core/update/impl/src/jvmMain/kotlin/domain/AppUpdateServiceJvm.kt`.

```kotlin
class AppUpdateServiceJvm(
    private val manager: AppUpdateManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : AppUpdateService {

    private val _state = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Hidden)
    override val state: StateFlow<AppUpdateStatus> = _state

    private val _channel = MutableStateFlow<String?>(null)
    override val channel: StateFlow<String?> = _channel

    private val started = AtomicBoolean(false)
}
```

Алгоритм `onAuthorized(email)` (suspend, результат нужен экрану авторизации):

1. `AtomicBoolean.compareAndSet(false, true)` — один запуск на процесс; повторные
   вызовы сразу возвращают `UpdateCheckOutcome.Continue`.
2. `_state.value = InProgress(CHECKING)`; запустить сбор `manager.channelAccessState`
   и маппить `current.alias` в `_channel` (актуальный канал виден в настройках даже
   до завершения проверки).
3. `manager.checkUpdate(email)` — дожидаемся терминального состояния.
4. Разбор `manager.checkUpdateState.value`:

| `checkUpdateState` | `_state` | Результат |
|--------------------|----------|-----------|
| `Available` | `InProgress(DOWNLOADING, version)` | `Continue` |
| `IsUpToDate` | `Hidden` | `Continue` |
| `Unavailable(NO_PUBLISHED_BUILD)` | `Hidden` | `NoVersionAvailable` |
| `Unavailable(UNSUPPORTED_PLATFORM)` | `Hidden` | `Continue` (обновления на этой ОС невозможны, но вход разрешён) |
| `Error(error)` | `Failed(CHECKING, details = renderCheckErrorDetails(error))` | `Continue` |

5. Для `Available`: запустить сбор `manager.updateState` **до** `manager.startUpdate()`,
   затем вызвать `startUpdate()`; установка идёт в фоне, navigation не блокируется.

Маппинг `UpdateState` → `AppUpdateStatus` (чистая функция, табличный тест):

| `UpdateState` | `AppUpdateStatus` | `progress` |
|---------------|-------------------|------------|
| `Idle` | не публиковать (пропустить) | — |
| `Loading(stage)` | `InProgress(DOWNLOADING, version)` | из `stage` |
| `Verification(stage)` | `InProgress(VERIFYING, version)` | из `stage` |
| `IntegrityChecking(stage)` | `InProgress(VERIFYING, version)` | из `stage` |
| `Unpacking(stage)` | `InProgress(UNPACKING, version)` | из `stage` |
| `Installation(stage)` | `InProgress(INSTALLING, version)` | из `stage` |
| `CleaningTemporaryFiles(stage)` | `InProgress(CLEANING, version)` | из `stage` |
| `Restarting(remaining)` | `InProgress(RESTARTING, version, secondsToRestart = remaining)` | `null` |

- `progress` из `stage`: `CurrentStageState.Progress(value)` → `value`, остальные
  состояния этапа → `null`. Процент доставляется в общий статус и пока не рисуется UI.
- `CurrentStageState.Error(message)` на любом этапе → `Failed(phase,
  details = message ?: "Неизвестная ошибка этапа")`; карточка остаётся видимой.
- `CurrentStageState.Idle` / `Success` → `InProgress(phase, version, progress = null)`.

`renderCheckErrorDetails(error: AppException.UpdateError): String` — чистая функция
в `jvmMain`: собирает текст из `error.message` и причины `error.cause` (класс +
сообщение), затем вырезает email и токеноподобные параметры. Ни original exception,
ни чувствительные данные в общий статус не попадают. Покрывается юнит-тестом.

Особенности:

- `version` берётся из `AvailableUpdate.version.toString()` (например, `1.5.0-Alpha.1`).
- Канал берётся из `manager.channelAccessState.value.current.alias` (серверная
  настройка пользователя или `DEFAULT_CHANNEL`), а не подставляется в UI.
- Коллектор `updateState` запускается **до** `manager.startUpdate()`, чтобы не потерять
  первые эмиссии. `Idle` пропускается, иначе `DOWNLOADING` на мгновение сменится на
  `CHECKING`.
- Scope — время жизни процесса; отменять его не нужно.
- В логах только `[AppUpdateService]` + этап + версия без персональных данных.
  Причина ошибки пишется в карточку, **в лог не пишется**.

#### Выбор канала на JVM

Политика `selected → все allowed → DEFAULT_CHANNEL` применяется ко всем таргетам,
включая JVM. Менеджер работает с типизированным `UpdateChannel`, поэтому использует
ту же константу через `UpdateChannel.fromAlias(ChannelSelection.DEFAULT_CHANNEL)`:

- `DEFAULT_CHANNEL` — единственный источник значения для всех таргетов; сейчас это
  `prod`, то есть без серверных настроек проверяется стабильный канал;
- `AppUpdateManagerImpl.snapshotFrom`: при отсутствии валидного `selected` и `allowed`
  эффективный канал — `DEFAULT_CHANNEL`;
- `AppUpdateManagerImpl.resolveSnapshot`: при ошибке `channels.json` или отсутствии
  email эффективный канал тоже `DEFAULT_CHANNEL`;
- `ChannelAccessSnapshot.current` по умолчанию — тот же канал (`prod`);
- KDoc `AppUpdateManager.checkUpdate` обновляется: «channels.json по email → selected /
  первый allowed → DEFAULT_CHANNEL; без email — DEFAULT_CHANNEL»;
- `CurrentChannelProviderImpl.jvm` (`prod`) больше не является источником канала
  для JVM-настроек: канал приходит через `AppUpdateService.channel`.

Ожидаемый канал по умолчанию в тестах берётся из `ChannelSelection.DEFAULT_CHANNEL`,
поэтому смена значения не требует их правок; само значение зафиксировано отдельной
проверкой в `ChannelSelectionTest`.

### 6.3. Точка запуска после авторизации

`features/authorization/impl/src/commonMain/kotlin/presentation/viewmodel/AuthorizationScreenViewModel.kt`:

- добавить зависимость `appUpdateService: AppUpdateService`;
- после успешного входа, когда сохранены auth data, autoLogin и userData, и до
  `delay(1_000.milliseconds)`/`openHomeScreen()`, дождаться
  `appUpdateService.onAuthorized(email)`;
- в ветке восстановления сессии после `dataRestored == true` получить email из
  `authorizer.getUserData().email` (через `runCatching`) и так же дождаться
  `appUpdateService.onAuthorized(restoredEmail)`;
- при ошибке входа/восстановления не вызывать.

Обработка результата `UpdateCheckOutcome`:

- `Continue` → обычный переход `openHomeScreen()`. Обновление (если есть) продолжается
  в фоне адаптера и навигацию не задерживает.
- `NoVersionAvailable` → **новое поведение**: очистить сохранённую сессию и autoLogin
  (`authorizer.clearAuthState()`), снять `inProgress`, показать ошибку
  `auth_error_no_version` («Нет доступной версии») через существующий
  `showAuthorizationError(...)` и **не** вызывать `openHomeScreen()`. Пользователь
  остаётся на экране авторизации с полем ввода и сообщением об ошибке.

Вызов `onAuthorized` теперь `suspend` и выполняется внутри уже существующего
`scope.launch` ViewModel: ожидается только проверка версии (один сетевой запрос),
установка по-прежнему fire-and-forget. Это необходимо, чтобы успеть разлогинить
пользователя до перехода.

`features/authorization/impl/src/commonMain/kotlin/navigation/AuthorizationScreenModule.kt`:
добавить `appUpdateService = koinInject()`.

`features/authorization/impl/build.gradle.kts`: добавить
`implementation(projects.core.update.api)` в `commonMain`.

### 6.4. Состояние и карточка в настройках

`features/settings/impl/src/commonMain/kotlin/presentation/state/SettingsUiState.kt`:

```kotlin
data class SettingsUiState(
    val projectUiVersion: String? = null,
    val currentChannel: String? = null,
    val exitButtonAvailable: Boolean = false,
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Hidden,
)
```

`SettingsScreenViewModel`:

- новая зависимость `appUpdateService: AppUpdateService` вместо `CurrentChannelProvider`;
- в `init` подписаться на два потока:
  `scope.launch { appUpdateService.state.collect { status -> updateState { copy(updateStatus = status) } } }`
  и `scope.launch { appUpdateService.channel.collect { channel -> updateState { copy(currentChannel = channel) } } }`;
- версию заполнять как сейчас; канал брать **только** из `appUpdateService.channel`,
  чтобы в карточке отображался канал, полученный при проверке (серверные настройки
  пользователя или `DEFAULT_CHANNEL`), а не подставленный в UI.
- web-реализация сервиса передаёт в `channel` значение `CurrentChannelProvider.provide()`,
  поэтому поведение web-настроек сохраняется.

`SettingsModule` передаёт `appUpdateService = koinInject()` и больше не передаёт
`currentChannelProvider`.

Новый composable:
`features/settings/impl/src/commonMain/kotlin/presentation/screen/shared/version/UpdateCard.kt`.

Требования к карточке:

- `Card`, тот же стиль, что `VersionCard` (`surfaceContainerLow`);
- для `InProgress`: строка «волновой» (indeterminate) `CircularProgressIndicator` +
  колонка с заголовком и текстом текущего этапа; индикатор без аргумента `progress`,
  размер `24.dp`, `strokeWidth = 3.dp`, `Modifier.testTag("settings_update_progress")`;
- заголовок в процессе: «Обновление»; вторая строка — текст этапа; при известной
  версии — «Версия 1.5.0-Alpha.1»; для `RESTARTING` с `secondsToRestart` —
  «Перезапуск через N с»;
- `status.progress` (процент этапа) пока не рисуется, но сохраняется в состоянии
  карточки для будущего UI;
- для `Failed`: индикатор убирается, карточка **остаётся видимой**. Заголовок —
  «Ошибка обновления», подзаголовок — «Не удалось установить обновление. Повторим
  при следующем запуске» (для ошибки проверки — отдельный текст из ресурса);
- в карточке `Failed` показывается раскрывающийся блок: строка-кнопка с подписью
  «Подробности ошибки» и иконкой `ExpandMore`/`ExpandLess`
  (`Modifier.testTag("settings_update_error_toggle")`); при раскрытии — текст
  `details` (`Modifier.testTag("settings_update_error_details")`) и кнопка
  «Копировать» (`Modifier.testTag("settings_update_error_copy")`), пишущая `details`
  в буфер через `LocalClipboardManager.current`;
- подробный текст ошибки уже очищен адаптером и не содержит email, токенов и
  содержимого трассировки стека;
- карточка не создаётся для `Hidden`.

В `SettingsScreenCompact` после `VersionCard`:

```kotlin
if (state.updateStatus !is AppUpdateStatus.Hidden) {
    UpdateCard(
        modifier = Modifier.fillMaxWidth(),
        status = state.updateStatus,
    )
}
```

### 6.5. Тексты (compose resources)

`features/settings/impl/src/commonMain/composeResources/values/strings.xml`:

```xml
<string name="settings_update_title">Обновление</string>
<string name="settings_update_checking">Проверка обновлений…</string>
<string name="settings_update_downloading">Загрузка обновления…</string>
<string name="settings_update_verifying">Проверка файла обновления…</string>
<string name="settings_update_unpacking">Распаковка…</string>
<string name="settings_update_installing">Установка…</string>
<string name="settings_update_cleaning">Очистка временных файлов…</string>
<string name="settings_update_restarting">Перезапуск приложения…</string>
<string name="settings_update_restarting_in">Перезапуск через %1$d с</string>
<string name="settings_update_version">Версия %1$s</string>
<string name="settings_update_failed">Не удалось установить обновление. Повторим при следующем запуске</string>
<string name="settings_update_error_title">Ошибка обновления</string>
<string name="settings_update_check_failed">Не удалось проверить наличие обновлений</string>
<string name="settings_update_error_details">Подробности ошибки</string>
<string name="settings_update_error_copy">Копировать</string>
<string name="settings_update_error_unknown">Неизвестная ошибка этапа</string>
```

В `features/authorization/impl/src/commonMain/composeResources/values/strings.xml`:

```xml
<string name="auth_error_no_version">Нет доступной версии</string>
```

Сопоставление этап → ресурс вынести в чистую функцию
`presentation/utils/UpdateStatusMapper.kt`:

```kotlin
internal fun AppUpdatePhase.titleResource(): StringResource
```

Функция должна возвращать ресурс, а не строку, чтобы её можно было проверить
юнит-тестом без Compose-рантайма.

### 6.6. DI

`jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/JvmAppDefinition.kt`,
модуль `jvmUpdaterModule`:

```kotlin
single<AppUpdateService> { AppUpdateServiceJvm(manager = get()) }
```

`webApp/src/webMain/kotlin/org/lpmti/helpdeskplatform/WebAppDefinition.kt`:

```kotlin
private val updateModule = module {
    single<AppUpdateService> {
        NoOpAppUpdateService(initialChannel = get<CurrentChannelProvider>().provide())
    }
}
```

и добавить `updateModule` в `koinModules`. Канал для web-настроек берётся из уже
зарегистрированного в `DiProvider` `CurrentChannelProvider`, чтобы сохранить текущее
поведение (`localStorage`).

`webApp/build.gradle.kts`: добавить `implementation(projects.core.update.api)`.

`webShell` не использует экраны авторизации и настроек, поэтому контракт там не
регистрируется.

### 6.7. Удаление мёртвого триггера

`jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/main.kt`:

- удалить `val updateManager = koinApplication.koin.get<AppUpdateManager>()`;
- удалить весь блок `LaunchedEffect(Unit) { ... }` вместе с импортами
  `LaunchedEffect`, `CheckUpdateState`, `AppUpdateManager`;
- оставить запуск приложения, `Window` и shutdown hook очистки сессии.

После этого единственная точка проверки — `AuthorizationScreenViewModel`.

### 6.8. webShell: логи и Service Worker

#### Логи

`webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt`:

- выбор канала — `ChannelSelection.select(access)` без параметра `lastChannel`;
- при успешном резолве таргета:
  `[gate] Сборка: channel=<channel>, version=<version>`;
- если таргета нет ни для одного канала, включая `DEFAULT_CHANNEL`:
  `ui.showError("Нет доступной версии")` и лог
  `[gate] Нет доступной версии: channel=<channel>`. Редирект на `lastUrl` больше не
  выполняется, функция `lastUrlFallback` и `GateStorage.lastUrl`/`KEY_LAST_URL`
  удаляются как мёртвые;
- `storage.lastChannel = channel` оставляем только как кэш для отображения канала
  в web-настройках через `CurrentChannelProvider`; в выборе канала он не участвует;
- email, `allowed`, `users` в лог не попадают.

Добавить чистые функции `renderTargetResolvedLog` и `renderNoVersionLog`, чтобы покрыть
их тестами (`GateAppLogTest`). Уже существующая `renderChannelSelectionLog` остаётся.

Политика `ChannelSelection` фиксирована для всех таргетов: `selected` → все `allowed`
по порядку → `DEFAULT_CHANNEL`. Пользователи с `selected = prod` (и `allowed = dev.rc`)
не получат canary автоматически, пока сервер не опубликует их канал или не изменит
`channels.json`; при отсутствии публикации они видят ошибку «Нет доступной версии».

#### Service Worker

`webResources/update-sw.js`:

- `SW_VERSION = 5`;
- имя кэша `gate-v5` (вместо `builds-v4`);
- удалить `BUILD_PATH_SEGMENT`, ветку `cacheFirst` и функцию `cacheFirst`;
- для `navigate` оставить `networkFirst` (кэш страницы гейта для офлайна);
- остальные GET-запросы не перехватывать;
- `activate` удаляет все кэши, кроме `gate-v5`, включая старый `builds-v4`;
- удаление IndexedDB `app-updates` оставить;
- обновить комментарии: SW обслуживает только гейт, сборки приложения не кэшируются.

Проверка вручную: DevTools → Application → Service Workers (scope
`/helpdesk-app/pwa/`), Cache Storage содержит только `gate-v5`; запрос к
`/helpdesk-app/v2/channels/...` идёт из сети, а не из SW.

---

## 7. Изменяемые файлы

### Новые

| Файл | Назначение |
|------|------------|
| `core/update/api/src/commonMain/kotlin/domain/AppUpdateService.kt` | Контракт, статусы, no-op |
| `core/update/impl/src/jvmMain/kotlin/domain/AppUpdateServiceJvm.kt` | JVM-адаптер |
| `core/update/impl/src/jvmTest/kotlin/domain/AppUpdateServiceJvmTest.kt` | Тесты адаптера |
| `core/update/impl/src/jvmMain/kotlin/domain/UpdateErrorTextMapper.kt` | Очищенный текст ошибки |
| `core/update/impl/src/jvmTest/kotlin/domain/UpdateErrorTextMapperTest.kt` | Тест очистки текста |
| `core/update/api/src/commonTest/kotlin/domain/NoOpAppUpdateServiceTest.kt` | Тест no-op |
| `features/settings/impl/src/commonMain/kotlin/presentation/screen/shared/version/UpdateCard.kt` | Карточка и блок ошибки |
| `features/settings/impl/src/commonMain/kotlin/presentation/utils/UpdateStatusMapper.kt` | Этап → ресурс |
| `features/settings/impl/src/commonTest/kotlin/presentation/utils/UpdateStatusMapperTest.kt` | Тест маппинга |

### Изменяемые

| Файл | Изменение |
|------|-----------|
| `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/main.kt` | Удалить мёртвый `LaunchedEffect` и `updateManager` |
| `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/JvmAppDefinition.kt` | Биндинг `AppUpdateService` |
| `webApp/src/webMain/kotlin/org/lpmti/helpdeskplatform/WebAppDefinition.kt` | No-op биндинг с каналом |
| `webApp/build.gradle.kts` | Зависимость `core:update:api` |
| `core/update/impl/src/commonMain/kotlin/domain/ChannelSelection.kt` | Выбор без `lastChannel` |
| `core/update/impl/src/commonTest/kotlin/domain/ChannelSelectionTest.kt` | Обновлённые случаи |
| `core/update/impl/src/jvmMain/kotlin/domain/AppUpdateManagerImpl.kt` | Fallback на `DEFAULT_CHANNEL` |
| `core/update/impl/src/jvmTest/kotlin/domain/AppUpdateManagerCheckTest.kt` | Новые ожидания канала |
| `core/update/api/src/jvmMain/kotlin/domain/AppUpdateManager.kt` | Обновлённый KDoc |
| `core/update/api/src/jvmMain/kotlin/domain/model/ChannelAccessSnapshot.kt` | Канал по умолчанию |
| `features/authorization/impl/build.gradle.kts` | Зависимость `core:update:api` |
| `features/authorization/impl/src/commonMain/kotlin/presentation/viewmodel/AuthorizationScreenViewModel.kt` | Вызов `onAuthorized`, разлогин при `NoVersionAvailable` |
| `features/authorization/impl/src/commonMain/kotlin/navigation/AuthorizationScreenModule.kt` | `koinInject()` |
| `features/authorization/impl/src/commonMain/composeResources/values/strings.xml` | `auth_error_no_version` |
| `features/authorization/impl/src/commonTest/kotlin/presentation/viewmodel/AuthorizationScreenViewModelTest.kt` | Новые проверки |
| `features/settings/impl/src/commonMain/kotlin/presentation/state/SettingsUiState.kt` | Поле `updateStatus` |
| `features/settings/impl/src/commonMain/kotlin/presentation/viewmodel/SettingsScreenViewModel.kt` | Подписка на статус и канал |
| `features/settings/impl/src/commonMain/kotlin/navigation/SettingsModule.kt` | `koinInject()`, без `CurrentChannelProvider` |
| `features/settings/impl/src/commonMain/kotlin/presentation/screen/compact/SettingsScreenCompact.kt` | Вставка `UpdateCard` |
| `features/settings/impl/src/commonMain/composeResources/values/strings.xml` | Новые строки |
| `features/settings/impl/src/commonTest/kotlin/presentation/viewmodel/SettingsScreenViewModelTest.kt` | Фейк и проверки |
| `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt` | Логи, ошибка без `lastUrl` |
| `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateStorage.kt` | Удаление `lastUrl` |
| `webShell/src/jsTest/kotlin/org/lpmti/helpdeskplatform/gate/GateAppLogTest.kt` | Тесты логов |
| `webResources/update-sw.js` | Удаление `cacheFirst`, версия 5 |
| `build.gradle.kts` | Версия `1.5.0-alpha.1` для web и jvm |
| `coverage-badge.svg` | Перегенерация перед PR |

---

## 8. План реализации

Порядок задач обязателен: каждая следующая опирается на предыдущую. Внутри задачи
сначала пишется падающий тест, затем реализация.

### T1. Общий контракт и no-op

**SP:** 2, **размер:** S

Файлы:

- `core/update/api/src/commonMain/kotlin/domain/AppUpdateService.kt`;
- `core/update/api/src/commonTest/kotlin/domain/NoOpAppUpdateServiceTest.kt`.

Тесты:

- `` `no-op update service keeps hidden state`() ``;
- `` `no-op update service ignores authorization`() ``;
- `` `no-op update service keeps provided channel`() ``.

Критерии приёмки:

- модуль компилируется для js и jvm;
- `AppUpdateStatus`, `AppUpdatePhase` и `UpdateCheckOutcome` не зависят от JVM;
- `InProgress.progress` и `Failed.details` доступны общему UI;
- no-op не бросает исключений, не меняет состояние и возвращает `Continue`.

### T2. JVM-адаптер

**SP:** 3, **размер:** M

Файлы:

- `core/update/impl/src/jvmMain/kotlin/domain/AppUpdateServiceJvm.kt`;
- `core/update/impl/src/jvmTest/kotlin/domain/AppUpdateServiceJvmTest.kt`.

Тесты:

- `` `passes the authorized email to the channel check`() ``;
- `` `starts installation when a newer version is available`() ``;
- `` `hides the card when the installed version is current`() ``;
- `` `returns no version available when no channel has a published build`() ``;
- `` `shows sanitized check error details in failed status`() ``;
- `` `maps every installation stage to a user facing phase`() ``;
- `` `maps a stage error to a failed status`() ``;
- `` `keeps stage progress in the in progress status`() ``;
- `` `keeps restart countdown in the restarting phase`() ``;
- `` `exposes the effective channel from channel access snapshot`() ``;
- `` `ignores repeated authorization calls`() ``.

Отдельно (`UpdateErrorTextMapperTest`):

- `` `removes emails and tokens from error details`() ``;

В `AppUpdateManagerCheckTest` обновляются ожидания канала:

- `` `falls back to default channel when channels file is unavailable`() ``;

Фейк `AppUpdateManager` хранит `MutableStateFlow` для `checkUpdateState`,
`updateState` и `channelAccessState`, записывает email и количество вызовов
`checkUpdate`/`startUpdate`. Scope теста передаётся в конструктор
(`TestScope.backgroundScope`).

Критерии приёмки:

- `startUpdate()` вызывается только при `Available`;
- `Unavailable(NO_PUBLISHED_BUILD)` даёт `NoVersionAvailable` и не запускает установку;
  `Unavailable(UNSUPPORTED_PLATFORM)` — `Continue` и скрытую карточку;
- `Error` даёт `Failed` с очищенным текстом, а не пустую карточку;
- `updateState.Idle` не затирает текущий этап;
- `CurrentStageState.Progress` доезжает до `InProgress.progress`;
- ошибка этапа даёт `Failed` с деталями;
- канал в `_channel` совпадает с `channelAccessState.current.alias`;
- повторный `onAuthorized` не запускает вторую проверку.

### T3. DI для web и JVM

**SP:** 1, **размер:** XS

Файлы: `JvmAppDefinition.kt`, `WebAppDefinition.kt`, `webApp/build.gradle.kts`.

Критерии приёмки:

- `koin.get<AppUpdateService>()` доступен в обоих приложениях;
- web получает no-op, JVM — `AppUpdateServiceJvm`;
- сборки `webApp` и `jvmApp` компилируются.

### T4. Запуск после авторизации

**SP:** 2, **размер:** S

Файлы: `AuthorizationScreenViewModel.kt`, `AuthorizationScreenModule.kt`,
`features/authorization/impl/build.gradle.kts`, тест ViewModel.

Тесты:

- `` `starts update check after successful login`() ``;
- `` `does not start update check when login fails`() ``;
- `` `starts update check after session restore`() ``;
- `` `does not start update check when session restore fails`() ``;
- `` `logs out and stays on auth screen when no version is available`() ``;
- `` `keeps navigation when the update check succeeds`() ``.

Критерии приёмки:

- вход по паролю вызывает `onAuthorized(email)` ровно один раз;
- восстановление сессии вызывает `onAuthorized(email из getUserData())`;
- ошибки и отмена не вызывают;
- при `Continue` переход на задачи выполняется после результата проверки, но не ждёт
  загрузки/установки;
- при `NoVersionAvailable` сессия очищается, показывается `auth_error_no_version`,
  перехода на задачи нет.

### T5. Карточка в настройках

**SP:** 3, **размер:** M

Файлы: `SettingsUiState.kt`, `SettingsScreenViewModel.kt`, `SettingsModule.kt`,
`UpdateCard.kt`, `UpdateStatusMapper.kt`, `SettingsScreenCompact.kt`,
`strings.xml`, тесты ViewModel, маппера и `UpdateCardTest.kt` (`jvmTest`).

Тесты:

- `` `exposes update status from the update service`() ``;
- `` `exposes effective channel from the update service`() ``;
- `` `keeps update card hidden by default`() ``;
- `` `keeps stage progress in the exposed status`() ``;
- `` `maps every phase to its own text resource`() ``;
- `` `uses restart countdown text when seconds are known`() ``;
- `` `shows expandable error details in the update card`() ``;
- `` `copies error details to the clipboard`() ``.

Критерии приёмки:

- `Hidden` не создаёт карточку;
- `InProgress` показывает бесконечный «волновой» индикатор и текст этапа;
- `progress` сохранён в состоянии карточки для будущего UI;
- `Failed` показывает заголовок «Ошибка обновления», раскрывающийся блок с деталями
  и кнопку копирования, индикатор убран;
- канал в `VersionCard` берётся из сервиса и показывает актуальное значение
  (`dev.canary` для пользователя с серверной настройкой), а не подставляется в UI;
- версия отображается, если известна;
- все тексты на русском, вынесены в ресурсы;
- detekt не ругается на длину функций/строк.

### T6. Удаление мёртвого триггера

**SP:** 0.5, **размер:** XS

Файл: `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/main.kt`.

Критерии приёмки:

- `checkUpdate`/`startUpdate` в `main.kt` отсутствуют;
- неиспользуемые импорты удалены;
- shutdown hook очистки сессии сохранён;
- проверка запускается только после авторизации.

### T7. webShell: логи и Service Worker

**SP:** 2, **размер:** S

Файлы: `GateApp.kt`, `GateStorage.kt`, `GateAppLogTest.kt`,
`ChannelSelection.kt`, `ChannelSelectionTest.kt`, `webResources/update-sw.js`.

Тесты:

- `` `target resolved log contains channel and version without personal data`() ``;
- `` `no version log contains channel without personal data`() ``;

Отдельно в `ChannelSelectionTest`:

- `` `falls back to default channel when nothing is allowed`() ``;

Критерии приёмки:

- логи не содержат email, `allowed`, `users`;
- `ChannelSelection.select` не принимает и не использует последний известный канал;
- при отсутствии таргета гейт показывает ошибку и не редиректит на `lastUrl`;
- SW версии 5, кэш `gate-v5`;
- сборки приложения не кэшируются;
- `activate` удаляет `builds-v4` и другие старые кэши;
- гейт по-прежнему работает офлайн для своей страницы.

### T8. Версия, покрытие, проверки

**SP:** 2, **размер:** S

Файлы: `build.gradle.kts`, `coverage-badge.svg`.

Критерии приёмки:

- `webVersion` и `jvmVersion` = `1.5.0-alpha.1`;
- `./gradlew generateCoverageBadge` обновляет бейдж;
- `./gradlew allTests` и `./gradlew detekt` зелёные;
- `./gradlew --warning-mode=fail help` зелёный.

---

## 9. Тестовые сценарии

### 9.1. JVM

1. Устройство: установленная `1.4.0-alpha.0` (тег `jvm-v1.4.0-alpha.0`) или
   `1.4.0-alpha.1`.
2. Сервер: canary `1.5.0-alpha.1`, таргет для ОС опубликован (`hash` и `size`
   заполнены).
3. `channels.json`: у тестового пользователя `selected = "dev.canary"` или
   `allowed = ["dev.canary"]` и канал canary опубликован.
4. Запустить приложение и войти.
5. Ожидаемо:
   - в логе `[AppUpdateService]` есть проверка с переданным email (без значения);
   - найдена версия `1.5.0-Alpha.1`;
   - началась загрузка;
   - в настройках видна карточка с индикатором и этапами;
   - в карточке версии показан актуальный канал `dev.canary`, а не `prod`;
   - после установки приложение перезапускается;
   - в настройках версия `1.5.0-Alpha.1`.
6. Негативные проверки:
   - нет обновления → карточки нет, приложение работает;
   - манифест недоступен → карточка «Ошибка обновления» с раскрывающимся блоком,
     текст можно скопировать; в лог причина не пишется;
   - ошибка на этапе загрузки/распаковки → та же карточка с деталями ошибки;
   - `channels.json` недоступен или email неизвестен → канал `DEFAULT_CHANNEL`
     (`prod`) и обновление проверяется по нему;
   - `prod` не опубликован и пользователь на `prod` → приложение разлогинивает,
     остаётся экран авторизации с «Нет доступной версии».

### 9.2. Web-гейт

| Условие | Ожидаемое поведение |
|---------|---------------------|
| `selected = dev.canary`, canary опубликован | редирект на `.../1.5.1000/`, лог `Сборка: channel=dev.canary, version=1.5.1000` |
| `selected = prod`, prod не опубликован | ошибка «Нет доступной версии», повтор по кнопке, лог `[gate] Нет доступной версии: channel=prod` |
| `channels.json` недоступен | `ChannelSelection` возвращает `DEFAULT_CHANNEL = prod`; при наличии публикации — редирект на prod, иначе ошибка «Нет доступной версии» |
| `selected`/`allowed` не опубликованы, но canary опубликован | ошибка «Нет доступной версии»: канал выбирается строго по настройкам, canary не подставляется |

Дополнительно проверить в DevTools:

- scope SW = `/helpdesk-app/pwa/`;
- Cache Storage = только `gate-v5`;
- запрос к `/helpdesk-app/v2/channels/...` идёт в сеть;
- офлайн-открытие гейта работает, сборки приложения — нет.

---

## 10. Команды проверки

```bash
./gradlew :core:update:api:allTests
./gradlew :core:update:impl:jvmTest
./gradlew :features:authorization:impl:allTests
./gradlew :features:settings:impl:allTests
./gradlew :webShell:jsTest
./gradlew allTests
./gradlew detekt
./gradlew --warning-mode=fail help
./gradlew generateCoverageBadge
./gradlew build-web-app build-web-shell build-jvm-app
```

Для ручной проверки JVM-обновления:

```bash
git worktree add ../helpdesk-140 jvm-v1.4.0-alpha.0
cd ../helpdesk-140
./gradlew build-jvm-app
# установить/распаковать образ и запустить старую версию
```

После проверки worktree удалить.

---

## 11. Требования к серверным данным

Код приложения не управляет этими данными, но без них проверка не даст результата:

1. Опубликовать canary-таргеты для нужных ОС: непустые `hash`, положительный `size`,
   актуальные `version`/`link`/`date`.
2. Для пользователей, у которых `selected = "prod"`, либо опубликовать `prod`,
   либо изменить `channels.json` (`selected`/`allowed`).
3. Фолбэк на последнюю известную сборку убран, поэтому гейт больше не ведёт на
   удалённую версию. Предыдущую версию всё же не стоит удалять до завершения
   обновления клиентов — как минимум ради уже открытых вкладок.
4. Проверить путь выкладки. `build.gradle.kts:208-212` формирует
   `helpdesk-app/channels-v2/...`, а живой манифест ссылается на
   `helpdesk-app/v2/channels/...`. Нужно убедиться, что CI/выкладка переписывает
   путь или что архив кладётся именно по ссылке из манифеста.

---

## 12. Известные ограничения и риски

1. **Автоперезапуск и сессия.** Если «запомнить меня» выключено, `persistAuthState`
   не пишет сессию на диск, а shutdown hook очищает хранилище. После обновления
   потребуется повторный вход. Это сознательное следствие выбранного режима
   «скачать и установить автоматически». Если это неприемлемо, отдельной задачей
   можно добавить «перезапустить позже» или одноразовое сохранение сессии на время
   обновления.
2. **Один запуск проверки за процесс.** Повторный вход другим пользователем в том же
   процессе не запустит новую проверку. Следующая попытка — при следующем запуске.
3. **Жёсткая политика канала.** Канал выбирается строго по настройкам пользователя:
   `selected` → все `allowed` → `DEFAULT_CHANNEL`. Canary не подставляется, если в
   настройках его нет. Пока канал не опубликован, web видит ошибку, а JVM не пускает
   пользователя дальше экрана авторизации — это сознательное следствие требования.
4. **Ошибка «Нет доступной версии» при временном сбое.** Если манифест недоступен,
   состояние — `Error`, и карточка показывает ошибку, а не разлогинивает. Разлогин
   наступает только когда манифест прочитан, но подходящего таргета нет ни у одного
   канала, включая `DEFAULT_CHANNEL`. Для неподдерживаемой ОС (`UNSUPPORTED_PLATFORM`)
   вход тоже разрешён — это не случай «нет версии».
5. **SW не кэширует сборки.** Офлайн-запуск приложения невозможен; кэшируется только
   страница гейта.
6. **Карточка только в настройках.** Пока пользователь не откроет настройки, он не
   видит прогресс. Это соответствует требованию.
7. **Модуль `features:update` не используется.** `UpdateScreen`, `UpdateStartupGate`
   и `UpdateScreenModule` не подключены ни к `webApp`, ни к `jvmApp`. В этой задаче
   не удаляются; решение об удалении — отдельная техническая задача.
8. **`AppUpdateManager` не поддерживает отмену.** Закрытие приложения во время
   установки оставляет временные файлы; текущее поведение не меняется.

---

## 13. Процесс исполнения

- **Ветка:** `fix/update-check-after-auth` создана от `develop`.
- **Режим исполнения:** native driven — один агент выполняет T1–T8 по порядку
  в текущей сессии.
- **Ревью:** после всех задач, одним проходом по диффу и AC.
- **Дизайн-документ:** удалить после завершения задачи и мержа отдельным коммитом
  (решение владельца).
- **Коммиты:** по одной логической задаче; сообщения по правилам `AGENTS.md`.
- **Перед PR:** `./gradlew generateCoverageBadge`, `allTests`, `detekt`,
  `--warning-mode=fail help`; в описание PR включить ручные проверки из раздела 9.

---

## 14. Definition of Done

- [ ] T1–T8 выполнены, все AC закрыты.
- [ ] `AppUpdateService` доступен из `commonMain`, JVM-адаптер не протекает в web.
- [ ] Проверка запускается после успешного входа и восстановления сессии.
- [ ] При наличии обновления установка стартует автоматически.
- [ ] В настройках есть карточка с бесконечным индикатором и текстом этапа; процент
      этапа сохранён в `InProgress.progress`.
- [ ] При ошибке та же карточка показывает «Ошибка обновления», раскрывающийся блок
      с очищенным текстом и кнопку копирования; в лог причина не пишется.
- [ ] Карточка скрыта, когда обновлений нет или платформа не поддерживает обновления.
- [ ] Канал в настройках берётся из серверных настроек пользователя, а не из `prod`.
- [ ] Выбор канала — `selected → все allowed → DEFAULT_CHANNEL` без последнего
      известного канала; при отсутствии публикации web показывает ошибку, JVM
      разлогинивает и оставляет на экране авторизации с «Нет доступной версии».
- [ ] Мёртвый `LaunchedEffect` в `main.kt` удалён.
- [ ] В логах и в карточке нет email, токенов и содержимого исключений.
- [ ] SW не кэширует сборки, старые кэши удаляются.
- [ ] Гейт логирует канал и резолв таргета, не редиректит на `lastUrl`.
- [ ] `allTests`, `detekt`, `help --warning-mode=fail` зелёные.
- [ ] Ручной сценарий JVM-обновления пройден на реальной установке.
- [ ] Ручной сценарий web-редиректа проверен для canary и для ошибки при prod.
- [ ] Бейдж покрытия обновлён.
