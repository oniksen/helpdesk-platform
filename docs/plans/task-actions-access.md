# Доступы и действия задачи: домен и слой API

> **Для исполнителя:** обязательный sub-skill — `superpowers:executing-plans` (native) или
> `superpowers:subagent-driven-development` (sub-agents). Шаги отмечены чекбоксами.
>
> **Задача:** [#118 «Реализовать домен доступных действий и слой вызова API»](https://github.com/oniksen/helpdesk-platform/issues/118)
> **Родительская история:** [#117 «Управление жизненным циклом задачи»](https://github.com/oniksen/helpdesk-platform/issues/117)
> **Эпик:** #125 «Задачи: управление задачей»
> **Ветка:** `feature/task-actions-access`
> **Worktree:** `C:\Users\admin\Documents\projects\helpdesk-platform-container\worktrees\feature-task-actions-access`
> **Способ исполнения:** native — один агент выполняет задачи по порядку в текущей сессии.
> **Ревью:** одно финальное ревью ветки после всех задач.
> **Судьба документа:** удалить после завершения задачи отдельным коммитом.

---

## 1. Цель и контекст

Появляется доменное правило «какие действия доступны задаче и роли» и слой вызова API действий,
независимый от UI. Это фундамент для #147 (панель действий), #119 (статусные переходы),
#120 (эскалация с выбором сервиса) и #123 (назначение сотрудников).

Сейчас в проекте:

- `UserRole` содержит `NONE`, `MANAGER`, `DISPATCHER`, а правило ролей зашито в `UserDataMapper`
  вместе с магическими ID групп `5`/`7`;
- `AccessLevel` разбирается через `valueOf`, поэтому неизвестное значение роняет авторизацию;
- `ServiceUser` хранит сырые `accessLevel`/`groups`;
- домена доступности действий нет: `TaskActionsUseCase` — заглушка, FAB показывает все действия всем;
- API действий на бэкенде уже существует (8 PATCH-эндпоинтов).

Клиентская политика нужна только для отображения. Источник истины — серверная валидация.

---

## 2. Принятые решения

### 2.1. Роль и уровень доступа — две независимые оси

- **Роль** определяется группами пользователя:
  - ID `5` → `DISPATCHER`;
  - ID `7` → `MANAGER`;
  - нет известных групп → `EMPLOYEE`.
- **Уровень доступа** (`access_level`) — отдельная ось функциональных прав:
  `EMPLOYEE`, `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR`, `HOLDING_DIRECTOR`.
- Значения `MANAGER`/`DISPATCHER` в `access_level` — временные и deprecated на сервере.
  Они, как и `null` и любой неизвестный код, дают `AccessLevel.EMPLOYEE` без исключения.
- При наличии обеих групп приоритет у диспетчера (как в `helpdesk-multiplatform`).

### 2.2. Права складываются

Правила аддитивные: доступ к действию даёт либо роль, либо уровень доступа. Менеджер с уровнем
`DEPARTMENT_HEAD` получает и права менеджера, и права руководителя отдела. Это выбрано для
гибкости настройки доступов.

### 2.3. Границы задачи

Входит:

- модель доступа в `core/authorization/api`;
- чистый резолвер роли и уровня, отказ от магических чисел в data-слое;
- доменные типы действий, запросов и статусов;
- декларативная политика доступности действий;
- репозиторий и use case вызова API действий;
- тесты политики, резолвера и каждого эндпоинта;
- передача списка доступных действий в состояние экрана деталей.

Не входит:

- вёрстка панели действий и подтверждения (#147);
- статусные переходы в UI (#119);
- выбор сервиса при эскалации (#120);
- назначение сотрудников в UI (#123);
- типизация `ServiceUser` и фильтры списка по роли.

---

## 3. Модель доступа (`core/authorization/api`)

```kotlin
enum class UserRole(val description: String) {
    EMPLOYEE("Работник"),
    MANAGER("Менеджер"),
    DISPATCHER("Диспетчер"),
}

enum class AccessLevel(val description: String) {
    EMPLOYEE("Работник"),
    DEPARTMENT_HEAD("Руководитель отдела"),
    COMPANY_DIRECTOR("Директор компании"),
    HOLDING_DIRECTOR("Директор холдинга"),
}

data class UserAccess(
    val role: UserRole,
    val accessLevel: AccessLevel,
)

fun resolveUserAccess(
    groups: List<Int>,
    rawAccessLevel: String?,
): UserAccess
```

Правила резолвера:

- `groups.contains(DISPATCHER_GROUP_ID)` → `DISPATCHER`;
- иначе `groups.contains(MANAGER_GROUP_ID)` → `MANAGER`;
- иначе `EMPLOYEE`;
- уровень — первое совпадение по имени без учёта регистра и пробелов, иначе `EMPLOYEE`.

ID групп (`5`, `7`) объявлены только в файле резолвера. `UserData` хранит `access: UserAccess`
вместо пары `role`/`accessLevel`. `UserDataMapper` только маппит DTO и вызывает резолвер.

---

## 4. Домен действий (`features/tasks/impl`)

### 4.1. Типы

```kotlin
internal enum class TaskAction {
    Close,
    SubmitForCheck,
    Reject,
    Rework,
    Escalate,
    Commercialize,
    AssignEmployees,
    Reopen,
}

internal sealed interface TaskActionRequest {
    data class Close(val comment: String? = null) : TaskActionRequest
    data object SubmitForCheck : TaskActionRequest
    data class Reject(val reason: String? = null) : TaskActionRequest
    data class Rework(val reason: String? = null) : TaskActionRequest
    data class Escalate(val serviceId: Int) : TaskActionRequest
    data class Commercialize(val commercial: Boolean) : TaskActionRequest
    data class AssignEmployees(
        val assignedUsers: List<Int>,
        val inProgressUsers: List<Int>,
        val completedUsers: List<Int>,
    ) : TaskActionRequest
    data class Reopen(val reason: String? = null) : TaskActionRequest
}

@JvmInline
internal value class TaskStatus(val code: String) {
    companion object {
        val CREATED = TaskStatus("CREATED")
        val ACCEPTED = TaskStatus("ACCEPTED")
        val APPOINTED = TaskStatus("APPOINTED")
        val AWAIT_PROVISION = TaskStatus("AWAIT_PROVISION")
        val REQUIRE_CONFIRM = TaskStatus("REQUIRE_CONFIRM")
        val REQUIRE_CHECK = TaskStatus("REQUIRE_CHECK")
        val REWORKED = TaskStatus("REWORKED")
        val REJECTED = TaskStatus("REJECTED")
        val COMPLETED = TaskStatus("COMPLETED")
        val CLOSED = TaskStatus("CLOSED")
    }
}
```

### 4.2. Политика доступности

```kotlin
internal object TaskActionPolicy {
    fun availableActions(task: TaskDetails, access: UserAccess): List<TaskAction>
}
```

Правила (аддитивные; терминальные статусы — `CLOSED`, `REJECTED`):

| Действие | Роль | Уровень доступа | Статус |
|---|---|---|---|
| `Close` | `MANAGER`, `DISPATCHER` | — | `REQUIRE_CHECK` |
| `SubmitForCheck` | — | `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR` | не `REQUIRE_CHECK`, не терминальный |
| `Reject` | `MANAGER`, `DISPATCHER` | `HOLDING_DIRECTOR` | не терминальный |
| `Rework` | `MANAGER`, `DISPATCHER` | `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR`, `HOLDING_DIRECTOR` | не терминальный |
| `Escalate` | `MANAGER`, `DISPATCHER` | все директора | не терминальный |
| `Commercialize` | `MANAGER`, `DISPATCHER` | `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR` | не терминальный |
| `AssignEmployees` | `MANAGER`, `DISPATCHER` | все директора | не терминальный |
| `Reopen` | `MANAGER`, `DISPATCHER` | все директора | `CLOSED` |

Неизвестный или отсутствующий статус не роняет политику и скрывает все статусные действия.

---

## 5. Слой вызова API

### 5.1. Контракт

```kotlin
internal interface TaskActionsRepository {
    suspend fun execute(
        taskId: Int,
        initiatorId: Int,
        request: TaskActionRequest,
    ): NetworkResult<Unit>
}

internal class TaskActionsUseCase(
    private val repository: TaskActionsRepository,
    private val currentUser: () -> UserData,
) {
    suspend fun execute(taskId: Int, request: TaskActionRequest): NetworkResult<Unit>
}
```

Use case сам подставляет ID авторизованного пользователя; UI не работает с идентификатором.

### 5.2. Эндпоинты

База: `https://helpdesk.lpmti.ru/help-desk/v3/tasks/{taskId}`.

| Действие | Метод и путь | Тело |
|---|---|---|
| `Close` | `PATCH /close` | `closed_by`, `comment?` |
| `Reject` | `PATCH /reject` | `initiator_id`, `reject_reason?` |
| `Rework` | `PATCH /rework` | `initiator_id`, `rework_reason?` |
| `Reopen` | `PATCH /reopen` | `initiator_id`, `reopen_reason?` |
| `Escalate` | `PATCH /escalation` | `service_id`, `escalated_by` |
| `Commercialize` | `PATCH /commercial-status` | `initiator_id`, `commercial` (`"Y"`/`"N"`) |
| `SubmitForCheck` | `PATCH /status` | `status_code = "REQUIRE_CHECK"`, `initiator_id` |
| `AssignEmployees` | `PATCH /employee_statuses` | `initiator_id`, `statuses { assigned_users, in_progress_users, completed_users }` |

### 5.3. Ошибки

- Ошибки возвращаются как `NetworkResult.Error` с `AppException` — общий формат проекта.
- Для `400` с телом `{"message": "unknown_task"}` добавляется
  `AppException.TasksException.ActionFailed(code)`.
- Остальные не-2xx и сетевые сбои обрабатывает `safeNetworkCall`.
- Тексты для пользователя — ресурс `tasks_error_action_failed` через `TasksErrorMessageMapper`.

---

## 6. Интеграция

- `TaskDetailsState` получает `availableActions: List<TaskAction>`.
- `TaskDetailsViewModel` после загрузки деталей вычисляет список через `TaskActionPolicy`
  и `currentUser().access`.
- `TasksModule` передаёт `Authorization::getUserData` в ViewModel.
- В `features/tasks/impl` добавляется зависимость `core:authorization:api`.
- Выполнение действий с подтверждениями подключается в #147; до этого клик по действию
  по-прежнему показывает «В разработке».

---

## 7. Тесты и фокус ревью

### Фокус ревью

1. `access_level = null` / `"MANAGER"` / `"DISPATCHER"` / мусор — вход выполняется, роль и уровень
   корректны, исключения нет.
2. Пользователь в обеих группах `5` и `7` — роль `DISPATCHER`.
3. Менеджер с уровнем `DEPARTMENT_HEAD` — права складываются, видны и `Close`, и `SubmitForCheck`.
4. Неизвестный статус задачи (`"IN_PROGRESS"` и подобные) — политика не падает и скрывает
   статусные действия.
5. Сервер отвечает `400 unknown_task` — ошибка мапится в `ActionFailed` и показывается
   пользователю, а не превращается в «неизвестную».

### Наборы тестов

- `UserAccessTest` — таблица групп и уровней, включая legacy и неизвестные значения.
- `UserDataMapperTest` — маппер не бросает исключение на legacy-уровне и берёт роль из групп.
- `TaskActionPolicyTest` — таблица «роль × уровень × статус → действия», аддитивность,
  терминальные и неизвестные статусы.
- `TaskActionsRepositoryTest` — MockEngine на каждый эндпоинт: метод, путь, тело, успех,
  `400` и `500`.
- `TaskActionsUseCaseTest` — подстановка ID пользователя и проброс ошибки.
- `TaskDetailsViewModelTest` — `availableActions` в состоянии для менеджера и руководителя.
- `TasksErrorMessageMapperTest` — `ActionFailed` → ресурс текста.

---

## 8. План задач

### Task 1: Модель доступа в core

**Файлы:**
- Изменить: `core/authorization/api/src/commonMain/kotlin/user/UserRole.kt`
- Изменить: `core/authorization/api/src/commonMain/kotlin/user/AccessLevel.kt`
- Создать: `core/authorization/api/src/commonMain/kotlin/user/UserAccess.kt`
- Изменить: `core/authorization/api/build.gradle.kts`
- Тест: `core/authorization/api/src/commonTest/kotlin/user/UserAccessTest.kt`

**Интерфейсы:**
- Создаёт: `UserRole`, `AccessLevel`, `UserAccess`, `resolveUserAccess(groups, rawAccessLevel)`.

- [ ] **Шаг 1: Написать падающий тест**

Табличные случаи в `private companion object`:

```kotlin
val ROLE_CASES = listOf(
    listOf(5) to UserRole.DISPATCHER,
    listOf(7) to UserRole.MANAGER,
    listOf(5, 7) to UserRole.DISPATCHER,
    listOf(1, 3) to UserRole.EMPLOYEE,
    emptyList<Int>() to UserRole.EMPLOYEE,
)
val LEVEL_CASES = listOf(
    "EMPLOYEE" to AccessLevel.EMPLOYEE,
    " department_head " to AccessLevel.DEPARTMENT_HEAD,
    "COMPANY_DIRECTOR" to AccessLevel.COMPANY_DIRECTOR,
    "HOLDING_DIRECTOR" to AccessLevel.HOLDING_DIRECTOR,
    "MANAGER" to AccessLevel.EMPLOYEE,
    "DISPATCHER" to AccessLevel.EMPLOYEE,
    "unknown" to AccessLevel.EMPLOYEE,
    null to AccessLevel.EMPLOYEE,
)
```

Тесты: `groups define role`, `dispatcher wins for both groups`, `access level is parsed safely`.
Сообщения ассертов — на русском, с входными данными.

- [ ] **Шаг 2: Убедиться, что тест падает**

`./gradlew :core:authorization:api:jvmTest --tests "user.UserAccessTest"` → FAIL:
`resolveUserAccess` не найден.

- [ ] **Шаг 3: Реализовать**

`UserRole.NONE` заменить на `EMPLOYEE`. В `UserAccess.kt` объявить `DISPATCHER_GROUP_ID = 5`
и `MANAGER_GROUP_ID = 7`, реализовать резолвер. В `build.gradle.kts` добавить
`commonTest.dependencies { implementation(libs.kotlin.test) }`.

- [ ] **Шаг 4: Проверить**

`./gradlew :core:authorization:api:allTests` → PASS.

- [ ] **Шаг 5: Коммит**

```bash
git add core/authorization/api
git commit -m "feat: добавлена модель доступа пользователя"
```

---

### Task 2: UserData и маппер авторизации

**Файлы:**
- Изменить: `core/authorization/api/src/commonMain/kotlin/user/UserData.kt`
- Изменить: `core/authorization/impl/src/commonMain/kotlin/data/mapper/UserDataMapper.kt`
- Тест: `core/authorization/impl/src/commonTest/kotlin/data/mapper/UserDataMapperTest.kt`
- Изменить: `core/authorization/impl/src/jvmTest/kotlin/data/repository/AuthorizationImplTest.kt`
- Изменить: `features/authorization/impl/src/commonTest/kotlin/presentation/viewmodel/AuthorizationScreenViewModelTest.kt`

**Интерфейсы:**
- Использует: `resolveUserAccess`, `UserAccess`.
- Создаёт: `UserData(..., val access: UserAccess, ...)`.

- [ ] **Шаг 1: Написать падающий тест маппера**

DTO с `user_groups = ["5", "7"]` и `access_level = "MANAGER"` →
`UserAccess(UserRole.DISPATCHER, AccessLevel.EMPLOYEE)`. `access_level = null` не бросает
исключение. Отсутствие `message` по-прежнему даёт ошибку.

- [ ] **Шаг 2: Убедиться, что тест падает**

`./gradlew :core:authorization:impl:jvmTest --tests "data.mapper.UserDataMapperTest"` → FAIL.

- [ ] **Шаг 3: Реализовать**

В `UserDataMapper` вызвать `resolveUserAccess(groups, message.accessLevelDto)` и заполнить
`access`. Удалить константы групп и `AccessLevel.valueOf`. Обновить конструкторы `UserData`
в тестах на `access = UserAccess(...)`.

- [ ] **Шаг 4: Проверить**

`./gradlew :core:authorization:impl:jvmTest :features:authorization:impl:jvmTest` → PASS.

- [ ] **Шаг 5: Коммит**

```bash
git add core/authorization features/authorization
git commit -m "refactor: роль и уровень доступа разделены в данных пользователя"
```

---

### Task 3: Доменные типы действий

**Файлы:**
- Изменить: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskAction.kt`
- Создать: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskActionRequest.kt`
- Создать: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskStatus.kt`

**Интерфейсы:**
- Создаёт: `TaskAction`, `TaskActionRequest`, `TaskStatus` (см. раздел 4.1).

- [ ] **Шаг 1: Заменить `TaskAction` и добавить типы**
- [ ] **Шаг 2: Собрать модуль**

`./gradlew :features:tasks:impl:compileKotlinJvm` → PASS.

- [ ] **Шаг 3: Коммит**

```bash
git add features/tasks/impl/src/commonMain/kotlin/domain/model
git commit -m "feat: добавлены доменные типы действий и статусов задачи"
```

---

### Task 4: Политика доступных действий

**Файлы:**
- Создать: `features/tasks/impl/src/commonMain/kotlin/domain/policy/TaskActionPolicy.kt`
- Тест: `features/tasks/impl/src/commonTest/kotlin/domain/policy/TaskActionPolicyTest.kt`

**Интерфейсы:**
- Использует: `TaskAction`, `TaskStatus`, `TaskDetails`, `UserAccess`.
- Создаёт: `TaskActionPolicy.availableActions(task, access)`.

- [ ] **Шаг 1: Написать падающие табличные тесты**

| Доступ | Статус | Ожидаемые действия |
|---|---|---|
| `EMPLOYEE` / `EMPLOYEE` | `ACCEPTED` | `[]` |
| `MANAGER` / `EMPLOYEE` | `REQUIRE_CHECK` | `[Close, Reject, Rework, Escalate, Commercialize, AssignEmployees]` |
| `MANAGER` / `EMPLOYEE` | `ACCEPTED` | `[Reject, Rework, Escalate, Commercialize, AssignEmployees]` |
| `EMPLOYEE` / `DEPARTMENT_HEAD` | `ACCEPTED` | `[SubmitForCheck, Rework, Escalate, Commercialize, AssignEmployees]` |
| `EMPLOYEE` / `HOLDING_DIRECTOR` | `ACCEPTED` | `[Reject, Rework, Escalate, AssignEmployees]` |
| `MANAGER` / `DEPARTMENT_HEAD` | `ACCEPTED` | `[SubmitForCheck, Reject, Rework, Escalate, Commercialize, AssignEmployees]` |
| `EMPLOYEE` / `COMPANY_DIRECTOR` | `CLOSED` | `[Reopen]` |
| любой | `"IN_PROGRESS"` | `[]` |

- [ ] **Шаг 2: Убедиться, что тест падает**

`./gradlew :features:tasks:impl:jvmTest --tests "domain.policy.TaskActionPolicyTest"` → FAIL.

- [ ] **Шаг 3: Реализовать таблицу правил**

Приватные `Rule(action, roles, levels, allowedStatuses, excludedStatuses)`. Правило срабатывает
при `access.role in roles || access.accessLevel in levels` и подходящем статусе. Порядок
результата — порядок объявления правил.

- [ ] **Шаг 4: Проверить**

`./gradlew :features:tasks:impl:jvmTest --tests "domain.policy.TaskActionPolicyTest"` → PASS.

- [ ] **Шаг 5: Коммит**

```bash
git add features/tasks/impl/src/commonMain/kotlin/domain/policy features/tasks/impl/src/commonTest/kotlin/domain/policy
git commit -m "feat: добавлена политика доступных действий задачи"
```

---

### Task 5: DTO тел запросов и контракт репозитория

**Файлы:**
- Создать: `features/tasks/impl/src/commonMain/kotlin/data/dto/actions/CloseTaskBodyDto.kt`
- Создать: `.../RejectTaskBodyDto.kt`, `ReworkTaskBodyDto.kt`, `ReopenTaskBodyDto.kt`,
  `EscalateTaskBodyDto.kt`, `ChangeCommercialBodyDto.kt`, `ChangeStatusBodyDto.kt`,
  `UpdateEmployeeStatusesBodyDto.kt`
- Создать: `features/tasks/impl/src/commonMain/kotlin/data/repository/TaskActionsRepository.kt`

**Интерфейсы:**
- Создаёт: `TaskActionsRepository.execute(taskId, initiatorId, request)`.
- Поля тел — по таблице эндпоинтов из раздела 5.2.

- [ ] **Шаг 1: Создать DTO и интерфейс**
- [ ] **Шаг 2: Собрать**

`./gradlew :features:tasks:impl:compileKotlinJvm` → PASS.

- [ ] **Шаг 3: Коммит**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data
git commit -m "feat: добавлены DTO и контракт репозитория действий"
```

---

### Task 6: Репозиторий действий и ошибка выполнения

**Файлы:**
- Изменить: `core/exception/src/commonMain/kotlin/AppException.kt`
- Создать: `features/tasks/impl/src/commonMain/kotlin/data/repository/TaskActionsRepositoryImpl.kt`
- Тест: `features/tasks/impl/src/commonTest/kotlin/data/repository/TaskActionsRepositoryTest.kt`

**Интерфейсы:**
- Создаёт: `AppException.TasksException.ActionFailed(code)`,
  `TaskActionsRepositoryImpl(client: KtorClient)`.

- [ ] **Шаг 1: Написать падающий тест**

`MockEngine` и `FakeKtorClient` как в `TaskDetailsRepositoryTest`. Таблица «запрос → путь →
ожидаемые поля тела»; проверять `PATCH`, полный URL и JSON-поля. Отдельно: `400
{"message":"unknown_task"}` → `ActionFailed` с `code == "unknown_task"`; `500` →
`Network.ServerError`.

- [ ] **Шаг 2: Убедиться, что тест падает**

`./gradlew :features:tasks:impl:jvmTest --tests "data.repository.TaskActionsRepositoryTest"` → FAIL.

- [ ] **Шаг 3: Реализовать**

`when (request)` выбирает путь и DTO. Общий `inline fun <reified T : Any> patch(path, body)`:
`400` читает `ErrorBody.message` и бросает `ActionFailed`, остальные не-2xx → `ServerError`,
всё внутри `safeNetworkCall`.

- [ ] **Шаг 4: Проверить**

`./gradlew :features:tasks:impl:jvmTest --tests "data.repository.TaskActionsRepositoryTest"` → PASS.

- [ ] **Шаг 5: Коммит**

```bash
git add core/exception features/tasks/impl/src/commonMain/kotlin/data/repository features/tasks/impl/src/commonTest/kotlin/data/repository/TaskActionsRepositoryTest.kt
git commit -m "feat: добавлен слой вызова API действий задачи"
```

---

### Task 7: Use case выполнения действия

**Файлы:**
- Изменить: `features/tasks/impl/src/commonMain/kotlin/domain/usecase/TaskActionsUseCase.kt`
- Тест: `features/tasks/impl/src/commonTest/kotlin/domain/usecase/TaskActionsUseCaseTest.kt`

**Интерфейсы:**
- Использует: `TaskActionsRepository`, `TaskActionRequest`, `UserData`.
- Создаёт: `TaskActionsUseCase(repository, currentUser).execute(taskId, request)`.

- [ ] **Шаг 1: Написать падающий тест**

Фейковый репозиторий запоминает `taskId`, `initiatorId`, `request`. Тест
`passes current user id and request to repository`: пользователь `id = 42`, ожидаются `42`
и тот же request. Тест `returns repository error as is`: `NetworkResult.Error(ActionFailed(...))`
возвращается без изменений.

- [ ] **Шаг 2: Убедиться, что тест падает**

`./gradlew :features:tasks:impl:jvmTest --tests "domain.usecase.TaskActionsUseCaseTest"` → FAIL.

- [ ] **Шаг 3: Реализовать use case**
- [ ] **Шаг 4: Проверить**

`./gradlew :features:tasks:impl:jvmTest --tests "domain.usecase.TaskActionsUseCaseTest"` → PASS.

- [ ] **Шаг 5: Коммит**

```bash
git add features/tasks/impl/src/commonMain/kotlin/domain/usecase/TaskActionsUseCase.kt features/tasks/impl/src/commonTest/kotlin/domain/usecase/TaskActionsUseCaseTest.kt
git commit -m "feat: use case действий подставляет авторизованного пользователя"
```

---

### Task 8: Доступные действия в состоянии экрана

**Файлы:**
- Изменить: `features/tasks/impl/src/commonMain/kotlin/presentation/details/state/TaskDetailsState.kt`
- Изменить: `features/tasks/impl/src/commonMain/kotlin/presentation/details/viewmodel/TaskDetailsViewModel.kt`
- Изменить: `features/tasks/impl/src/commonMain/kotlin/navigation/TasksModule.kt`
- Изменить: `features/tasks/impl/build.gradle.kts`
- Удалить: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskActionResult.kt`
- Изменить: `features/tasks/impl/src/commonTest/kotlin/presentation/details/viewmodel/TaskDetailsViewModelTest.kt`
- Изменить: `features/tasks/impl/src/commonMain/kotlin/presentation/error/TasksErrorMessageMapper.kt`
- Изменить: `features/tasks/impl/src/commonMain/composeResources/values/strings.xml`
- Тест: `features/tasks/impl/src/commonTest/kotlin/presentation/error/TasksErrorMessageMapperTest.kt`

**Интерфейсы:**
- Создаёт: `TaskDetailsState(..., availableActions)` и
  `TaskDetailsViewModel(..., currentUser: () -> UserData, ...)`.

- [ ] **Шаг 1: Написать падающие тесты**

Для `MANAGER`/`EMPLOYEE` и статуса `REQUIRE_CHECK` список содержит `Close` и не содержит
`SubmitForCheck`. Для `EMPLOYEE`/`DEPARTMENT_HEAD` и статуса `ACCEPTED` список содержит
`SubmitForCheck`. Маппер: `ActionFailed` → `tasks_error_action_failed`.

- [ ] **Шаг 2: Убедиться, что тесты падают**

`./gradlew :features:tasks:impl:jvmTest --tests "presentation.details.viewmodel.TaskDetailsViewModelTest" --tests "presentation.error.TasksErrorMessageMapperTest"` → FAIL.

- [ ] **Шаг 3: Реализовать**

Добавить `availableActions`, вычислять список после успешной загрузки. Удалить `actionsUseCase`
и `TaskActionResult`; заглушка «В разработке» остаётся до #147. В `TasksModule` передать
`koinInject<Authorization>()::getUserData`. В `build.gradle.kts` добавить
`implementation(projects.core.authorization.api)`. Добавить ресурс `tasks_error_action_failed`
и ветку маппера.

- [ ] **Шаг 4: Проверить**

`./gradlew :features:tasks:impl:jvmTest` → PASS.

- [ ] **Шаг 5: Коммит**

```bash
git add features/tasks/impl
git commit -m "feat: экран задачи получает доступные действия из домена"
```

---

### Task 9: Финальная проверка

- [ ] **Шаг 1: Все тесты**

`./gradlew allTests` → BUILD SUCCESSFUL.

- [ ] **Шаг 2: Линтер**

`./gradlew detekt` → BUILD SUCCESSFUL.

- [ ] **Шаг 3: Бейдж покрытия**

`./gradlew generateCoverageBadge`; закоммитить `coverage-badge.svg`.

- [ ] **Шаг 4: Коммит**

```bash
git add coverage-badge.svg
git commit -m "chore: обновлён бейдж покрытия"
```

- [ ] **Шаг 5: Удалить дизайн-документ**

```bash
git rm docs/plans/task-actions-access.md
git commit -m "docs: удалён план после завершения задачи"
```

---

## 9. Проверка критериев приёмки #118

- [x] Домен возвращает список доступных действий для задачи и роли — `TaskActionPolicy`
      и тесты `TaskActionPolicyTest`.
- [x] Слой вызывает API действия и возвращает результат/ошибку — `TaskActionsRepository`,
      `TaskActionsUseCase`, `NetworkResult` и `AppException`.
- [x] Добавлены unit-тесты доступности и вызова API — политика, резолвер, репозиторий, use case.
- [x] `./gradlew allTests` и `./gradlew detekt` проходят — финальная проверка Task 9.

---

## 10. Ссылки

- Задача: https://github.com/oniksen/helpdesk-platform/issues/118
- Родительская история: https://github.com/oniksen/helpdesk-platform/issues/117
- Спецификация API действий: https://documenter.getpostman.com/view/21702195/2sAYQZHrrN
- Референс модели ролей: `helpdesk-multiplatform`, `shared/src/commonMain/kotlin/userRoles`
