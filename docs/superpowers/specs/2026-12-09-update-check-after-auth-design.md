# Проверка обновлений после авторизации и индикатор в настройках

**Дата:** 2026-12-09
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
  индикатором** и текстом текущего этапа;
- политику выбора канала в гейте **не меняем**, добавляем только диагностические логи;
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

Следствие: новый или неизвестный пользователь получает канал `prod`, у которого сейчас
нет публикации. Это отдельная серверная настройка, не дефект кода.

### 2.3. Web-гейт

- Для `dev.canary` ссылка `https://helpdesk.lpmti.ru/helpdesk-app/v2/channels/dev/canary/web/1.5.1000/`
  отдаёт `200 text/html`; `webApp.js` (56.9 МБ) и `styles.css` доступны по относительным
  путям. Редирект на актуальную canary-сборку работает.
- Для `prod` таргет не опубликован. `GateApp` выбирает канал
  `ChannelSelection.select(...)` → `prod`, получает `null` из `manifest.targetFor(prod)`
  и вызывает `lastUrlFallback(...)`, то есть редирект на `storage.lastUrl`.
- Старая сборка `.../channels/dev/canary/web/1.4.1001/` сейчас отдаёт **404**.
  Если `lastUrl` указывает на удалённую версию, пользователь увидит ошибку сервера.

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
3. Показывать на странице настроек карточку обновления с текущим этапом и
   бесконечным круговым индикатором, пока процесс не завершён.
4. Не показывать карточку, если обновлений нет, проверка недоступна или платформа
   не поддерживает обновления.
5. Убрать мёртвую ветку кэширования сборок из Service Worker и явно зафиксировать,
   что SW обслуживает только гейт.
6. Добавить в гейт диагностические логи выбора канала и результата резолва таргета
   без персональных данных.
7. Проверить и описать корректность редиректа гейта на актуальную сборку выбранного
   канала.

### 3.2. Не-цели

- Не менять политику выбора канала в `ChannelSelection`: `selected → первый allowed →
  последний известный → dev.canary` остаётся как есть.
- Не добавлять кнопку ручного запуска обновления и не менять пайплайн установки.
- Не менять формат манифеста, DTO и мапперы.
- Не добавлять индикатор обновления вне страницы настроек (никаких глобальных баннеров).
- Не переносить JVM-модели `UpdateState`, `CheckUpdateState`, `AvailableUpdate` в
  `commonMain`.
- Не исправлять удаление старых версий с сервера и не менять деплой в этой задаче.
- Не трогать неиспользуемый модуль `features:update` (см. раздел 12).

### 3.3. Анти-цели

- Блокировать запуск приложения или навигацию на время проверки/загрузки.
- Показывать в UI или логах email, содержимое исключений, URL с токенами.
- Дублировать экран настроек через `expect/actual`.
- Запускать повторные проверки/загрузки в цикле после ошибки.
- Оставлять два независимых триггера проверки (в `main.kt` и после авторизации).

---

## 4. Принятые решения

| Вопрос | Решение |
|--------|---------|
| Когда проверять | После успешной авторизации: вход по паролю и восстановление сессии |
| Что делать при наличии обновления | Скачать и установить автоматически, затем перезапуск |
| Что показывать в настройках | Карточка: заголовок, версия, текст этапа, бесконечный `CircularProgressIndicator` |
| Канал в гейте | Не менять; только логи |
| Service Worker | Убрать `cacheFirst` для сборок, оставить SW для гейта |
| Связь JVM-менеджера с общими экранами | Тонкий общий контракт `AppUpdateService` + JVM-адаптер |
| Повторный запуск проверки | Один раз за процесс; повтор — при следующем запуске приложения |
| Показ ошибки проверки | Карточка скрыта; причина пишется в лог |

---

## 5. Рассмотренные подходы

### Подход A — тонкий общий контракт + JVM-адаптер (**выбран**)

В `core:update:api/commonMain` добавляется `AppUpdateService` с
`StateFlow<AppUpdateStatus>` и методом `onAuthorized(email)`. JVM-адаптер в
`core:update:impl/jvmMain` переводит существующие `checkUpdateState`/`updateState`
в общий статус. Для web регистрируется no-op.

Плюсы:

- общие ViewModel зависят от стабильного контракта, а не от внутренностей установщика;
- JVM-пайплайн не меняется;
- web-сборка не тянет JVM-код;
- легко тестируется фейками.

Минусы: появляется дополнительный слой маппинга.

### Подход B — перенести JVM-модели в `commonMain`

`UpdateState`, `CheckUpdateState`, `AvailableUpdate`, типизированный `UpdateChannel`
переезжают в общий source set, настройки подписываются на `AppUpdateManager` напрямую.

Плюсы: меньше классов. Минусы: внутренние этапы установщика протекают в общий UI,
затрагивается больше файлов и тестов, web получает лишние типы. Отклонён.

### Подход C — `expect/actual` для экрана настроек

Общий экран получает платформенную реализацию карточки. Плюсы: изоляция. Минусы:
дублирование UI и логики, расхождение текстов. Отклонён.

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

    /**
     * Вызывается после успешной авторизации.
     *
     * @param email email авторизованного пользователя; null, если он неизвестен.
     */
    fun onAuthorized(email: String?)
}

/** Состояние обновления, которое умеет отображать общий UI. */
sealed interface AppUpdateStatus {
    /** Карточку показывать не нужно: обновлений нет или платформа их не поддерживает. */
    data object Hidden : AppUpdateStatus

    /** Проверка или установка идёт. */
    data class InProgress(
        val phase: AppUpdatePhase,
        val version: String? = null,
        val secondsToRestart: Int? = null,
    ) : AppUpdateStatus

    /** Установка прервана на этапе [phase]. Повтор — при следующем запуске. */
    data class Failed(val phase: AppUpdatePhase) : AppUpdateStatus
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
object NoOpAppUpdateService : AppUpdateService {
    override val state: StateFlow<AppUpdateStatus> =
        MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Hidden)

    override fun onAuthorized(email: String?) = Unit
}
```

Требования:

- файл не импортирует JVM-классы;
- `NoOpAppUpdateService` не пишет логов;
- состояние `Failed` не содержит текста исключения — только этап.

### 6.2. JVM-адаптер

Новый файл:
`core/update/impl/src/jvmMain/kotlin/domain/AppUpdateServiceJvm.kt`.

```kotlin
class AppUpdateServiceJvm(
    private val manager: AppUpdateManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : AppUpdateService
```

Алгоритм `onAuthorized(email)`:

1. `AtomicBoolean.compareAndSet(false, true)` — один запуск на процесс; повторные
   вызовы игнорируются.
2. В `scope.launch`:
   - `_state.value = InProgress(CHECKING)`;
   - `manager.checkUpdate(email)`;
   - если `manager.checkUpdateState.value` не `CheckUpdateState.Available` —
     `_state.value = Hidden`, выход;
   - иначе `_state.value = InProgress(DOWNLOADING, version)` и
     `manager.startUpdate()`;
   - параллельно запустить сбор `manager.updateState` и маппить его в `_state`.

Маппинг `UpdateState` → `AppUpdateStatus`:

| `UpdateState` | `AppUpdateStatus` |
|---------------|-------------------|
| `Idle` | не публиковать (пропустить) |
| `Loading(stage)` | `InProgress(DOWNLOADING, version)` |
| `Verification(stage)` | `InProgress(VERIFYING, version)` |
| `IntegrityChecking(stage)` | `InProgress(VERIFYING, version)` |
| `Unpacking(stage)` | `InProgress(UNPACKING, version)` |
| `Installation(stage)` | `InProgress(INSTALLING, version)` |
| `CleaningTemporaryFiles(stage)` | `InProgress(CLEANING, version)` |
| `Restarting(remaining)` | `InProgress(RESTARTING, version, secondsToRestart = remaining)` |

Для `stage is CurrentStageState.Error` на любом этапе → `Failed(phase)`.
Для `CurrentStageState.Idle`, `Progress`, `Success` → `InProgress(phase, version)`.

Особенности:

- `version` берётся из `AvailableUpdate.version.toString()` (например, `1.5.0-Alpha.1`).
- Коллектор `updateState` запускается **до** `manager.startUpdate()`, чтобы не потерять
  первые эмиссии. `Idle` пропускается, иначе `DOWNLOADING` на мгновение сменится на
  `CHECKING`.
- Scope — время жизни процесса; отменять его не нужно.
- В логах: `[AppUpdateService]` + этап + версия. Запрещено печатать email и текст
  исключения; для ошибок — только `error::class.simpleName`.

### 6.3. Точка запуска после авторизации

`features/authorization/impl/src/commonMain/kotlin/presentation/viewmodel/AuthorizationScreenViewModel.kt`:

- добавить зависимость `appUpdateService: AppUpdateService`;
- после успешного входа, когда сохранены auth data, autoLogin и userData,
  и до `delay(1_000.milliseconds)`/`openHomeScreen()`, вызвать
  `appUpdateService.onAuthorized(email)`;
- в ветке восстановления сессии после `dataRestored == true` получить email из
  `authorizer.getUserData().email` (через `runCatching`) и вызвать
  `appUpdateService.onAuthorized(restoredEmail)` до `openHomeScreen()`;
- при ошибке входа/восстановления не вызывать.

Вызов не должен быть `suspend` в UI-корутине: `onAuthorized` немедленно возвращает
управление и работает в собственном scope адаптера.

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

- новая зависимость `appUpdateService: AppUpdateService`;
- в `init` подписаться: `scope.launch { appUpdateService.state.collect { status ->
  updateState { copy(updateStatus = status) } } }`;
- версию и канал заполнять как сейчас.

`SettingsModule` передаёт `appUpdateService = koinInject()`.

Новый composable:
`features/settings/impl/src/commonMain/kotlin/presentation/screen/shared/version/UpdateCard.kt`.

Требования к карточке:

- `Card`, тот же стиль, что `VersionCard` (`surfaceContainerLow`);
- строка: круговой индикатор + колонка с заголовком и текстом этапа;
- `CircularProgressIndicator` без аргумента `progress` — бесконечная прокрутка;
  размер `24.dp`, `strokeWidth = 3.dp`, `Modifier.testTag("settings_update_progress")`;
- индикатор показывается только для `InProgress`; для `Failed` — без индикатора;
- заголовок: «Обновление»;
- вторая строка: текст этапа; при известной версии — «Версия 1.5.0-Alpha.1»;
- для `RESTARTING` с `secondsToRestart` — «Перезапуск через N с»;
- для `Failed` — «Не удалось установить обновление. Повторим при следующем запуске»;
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
    single<AppUpdateService> { NoOpAppUpdateService }
}
```

и добавить `updateModule` в `koinModules`.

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

- при успешном резолве таргета:
  `[gate] Сборка: channel=<channel>, version=<version>`;
- при fallback:
  `[gate] Фолбэк на последнюю сборку: channel=<channel>, reason=<причина>`;
- email, `allowed`, `users` в лог не попадают.

Добавить чистые функции вроде `renderTargetResolvedLog` и `renderFallbackLog`,
чтобы покрыть их тестами (`GateAppLogTest`).

Политику `ChannelSelection` не менять. В документе фиксируем: пользователи с
`selected = prod` (и `allowed = dev.rc`) не получат canary автоматически, пока
сервер не опубликует их канал или не изменит `channels.json`.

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
| `core/update/api/src/commonTest/kotlin/domain/NoOpAppUpdateServiceTest.kt` | Тест no-op |
| `features/settings/impl/src/commonMain/kotlin/presentation/screen/shared/version/UpdateCard.kt` | Карточка |
| `features/settings/impl/src/commonMain/kotlin/presentation/utils/UpdateStatusMapper.kt` | Этап → ресурс |
| `features/settings/impl/src/commonTest/kotlin/presentation/utils/UpdateStatusMapperTest.kt` | Тест маппинга |

### Изменяемые

| Файл | Изменение |
|------|-----------|
| `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/main.kt` | Удалить мёртвый `LaunchedEffect` и `updateManager` |
| `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/JvmAppDefinition.kt` | Биндинг `AppUpdateService` |
| `webApp/src/webMain/kotlin/org/lpmti/helpdeskplatform/WebAppDefinition.kt` | No-op биндинг |
| `webApp/build.gradle.kts` | Зависимость `core:update:api` |
| `features/authorization/impl/build.gradle.kts` | Зависимость `core:update:api` |
| `features/authorization/impl/src/commonMain/kotlin/presentation/viewmodel/AuthorizationScreenViewModel.kt` | Вызов `onAuthorized` |
| `features/authorization/impl/src/commonMain/kotlin/navigation/AuthorizationScreenModule.kt` | `koinInject()` |
| `features/authorization/impl/src/commonTest/kotlin/presentation/viewmodel/AuthorizationScreenViewModelTest.kt` | Новые проверки |
| `features/settings/impl/src/commonMain/kotlin/presentation/state/SettingsUiState.kt` | Поле `updateStatus` |
| `features/settings/impl/src/commonMain/kotlin/presentation/viewmodel/SettingsScreenViewModel.kt` | Подписка на статус |
| `features/settings/impl/src/commonMain/kotlin/navigation/SettingsModule.kt` | `koinInject()` |
| `features/settings/impl/src/commonMain/kotlin/presentation/screen/compact/SettingsScreenCompact.kt` | Вставка `UpdateCard` |
| `features/settings/impl/src/commonMain/composeResources/values/strings.xml` | Новые строки |
| `features/settings/impl/src/commonTest/kotlin/presentation/viewmodel/SettingsScreenViewModelTest.kt` | Фейк и проверки |
| `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt` | Логи |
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
- `` `no-op update service ignores authorization`() ``.

Критерии приёмки:

- модуль компилируется для js и jvm;
- `AppUpdateStatus` и `AppUpdatePhase` не зависят от JVM;
- no-op не бросает исключений и не меняет состояние.

### T2. JVM-адаптер

**SP:** 3, **размер:** M

Файлы:

- `core/update/impl/src/jvmMain/kotlin/domain/AppUpdateServiceJvm.kt`;
- `core/update/impl/src/jvmTest/kotlin/domain/AppUpdateServiceJvmTest.kt`.

Тесты:

- `` `passes the authorized email to the channel check`() ``;
- `` `starts installation when a newer version is available`() ``;
- `` `hides the card when the installed version is current`() ``;
- `` `hides the card when no build is published`() ``;
- `` `hides the card when the update check fails`() ``;
- `` `maps every installation stage to a user facing phase`() ``;
- `` `maps a stage error to a failed status`() ``;
- `` `keeps restart countdown in the restarting phase`() ``;
- `` `ignores repeated authorization calls`() ``.

Фейк `AppUpdateManager` хранит `MutableStateFlow` для `checkUpdateState` и
`updateState`, записывает email и количество вызовов `checkUpdate`/`startUpdate`.
Scope теста передаётся в конструктор (`TestScope.backgroundScope`).

Критерии приёмки:

- `startUpdate()` вызывается только при `Available`;
- `updateState.Idle` не затирает текущий этап;
- ошибка этапа даёт `Failed`;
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
- `` `does not start update check when session restore fails`() ``.

Критерии приёмки:

- вход по паролю вызывает `onAuthorized(email)` ровно один раз;
- восстановление сессии вызывает `onAuthorized(email из getUserData())`;
- ошибки и отмена не вызывают;
- переход на задачи не ждёт проверки.

### T5. Карточка в настройках

**SP:** 3, **размер:** M

Файлы: `SettingsUiState.kt`, `SettingsScreenViewModel.kt`, `SettingsModule.kt`,
`UpdateCard.kt`, `UpdateStatusMapper.kt`, `SettingsScreenCompact.kt`,
`strings.xml`, тесты ViewModel и маппера.

Тесты:

- `` `exposes update status from the update service`() ``;
- `` `keeps update card hidden by default`() ``;
- `` `maps every phase to its own text resource`() ``;
- `` `uses restart countdown text when seconds are known`() ``.

Критерии приёмки:

- `Hidden` не создаёт карточку;
- `InProgress` показывает бесконечный индикатор и текст этапа;
- `Failed` показывает текст ошибки без индикатора;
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

Файлы: `GateApp.kt`, `GateAppLogTest.kt`, `webResources/update-sw.js`.

Тесты:

- `` `target resolved log contains channel and version without personal data`() ``;
- `` `fallback log contains channel and reason without personal data`() ``.

Критерии приёмки:

- логи не содержат email, `allowed`, `users`;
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
   - после установки приложение перезапускается;
   - в настройках версия `1.5.0-Alpha.1`.
6. Негативные проверки:
   - нет обновления → карточки нет, приложение работает;
   - манифест недоступен → карточки нет, в логе тип ошибки;
   - `prod` не опубликован и пользователь на `prod` → `Unavailable`, карточки нет.

### 9.2. Web-гейт

| Условие | Ожидаемое поведение |
|---------|---------------------|
| `selected = dev.canary`, canary опубликован | редирект на `.../1.5.1000/`, лог `Сборка: channel=dev.canary, version=1.5.1000` |
| `selected = prod`, prod не опубликован | уведомление о фолбэке, редирект на `lastUrl`, лог с причиной |
| `lastUrl` отсутствует | ошибка «Нет последней известной сборки», повтор по кнопке |
| `lastUrl` указывает на удалённую версию | 404 на сервере — известное ограничение, см. раздел 12 |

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
3. Не удалять предыдущую версию с сервера, пока все клиенты не обновятся: иначе
   `lastUrl` в гейте приведёт к 404.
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
3. **Политика канала в гейте не меняется.** Пользователь с `selected = prod` останется
   на `lastUrl`, пока `prod` не опубликован. Это задокументировано, но не исправлено
   по решению владельца.
4. **Удалённые старые сборки.** `lastUrl` может вести на 404; сервер должен хранить
   предыдущую версию.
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
- [ ] В настройках есть карточка с бесконечным индикатором и текстом этапа.
- [ ] Карточка скрыта, когда обновлений нет или проверка недоступна.
- [ ] Мёртвый `LaunchedEffect` в `main.kt` удалён.
- [ ] В логах нет email и содержимого исключений.
- [ ] SW не кэширует сборки, старые кэши удаляются.
- [ ] Гейт логирует канал и резолв таргета.
- [ ] `allTests`, `detekt`, `help --warning-mode=fail` зелёные.
- [ ] Ручной сценарий JVM-обновления пройден на реальной установке.
- [ ] Ручной сценарий web-редиректа проверен для canary и prod-fallback.
- [ ] Бейдж покрытия обновлён.
