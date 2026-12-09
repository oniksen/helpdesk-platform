# Роли пользователя и проверка доступа: расширение UserAccess

> **Для исполнителя:** обязательный sub-skill — `superpowers:executing-plans` (native) или
> `superpowers:subagent-driven-development` (sub-agents).
>
> **Задача:** доработка модели доступов из #118 / PR #216.
> **Референс:** `helpdesk-multiplatform`, `shared/src/commonMain/kotlin/userRoles`.
> **Ветка:** `feature/task-actions-access`.
> **Способ исполнения:** native — один агент выполняет задачи по порядку (по умолчанию, подтверждается перед стартом).
> **Ревью:** одно финальное ревью ветки после всех задач.
> **Судьба документа:** удалить после завершения задачи отдельным коммитом.

---

## 1. Цель и контекст

Сейчас в проекте две независимые оси доступа:

- `UserRole` — `EMPLOYEE`, `MANAGER`, `DISPATCHER`, определяется только группами;
- `AccessLevel` — `EMPLOYEE`, `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR`, `HOLDING_DIRECTOR`,
  разбирается из `access_level`.

Права живут в `TaskActionPolicy` приватными правилами `Role(...) | Level(...)` и наружу
отдаются только списком доступных действий.

Нужно привести модель к референсу `helpdesk-multiplatform`:

- роли расширяются до шести значений;
- роль директора определяется из `access_level`, если нет ключевых групп;
- проверка права выдаётся отдельным методом `AccessPolicy.canAccess(feature, access)`,
  как `AccessPolicy.canAccess(feature, role)` в референсе;
- перекрёстность осей сохраняется: права роли и уровня складываются.

Клиентская проверка нужна только для отображения. Источник истины — серверная валидация.

---

## 2. Принятые решения

### 2.1. Состав ролей

```kotlin
enum class UserRole(val description: String) {
    EMPLOYEE("Работник"),
    DISPATCHER("Диспетчер"),
    MANAGER("Менеджер"),
    DEPARTMENT_HEAD("Руководитель отдела"),
    COMPANY_DIRECTOR("Директор компании"),
    HOLDING_DIRECTOR("Директор холдинга"),
}
```

`DEPARTMENT_HEAD` остаётся ролью: он есть в референсе, в `AccessLevel` и уже участвует
в правах действий.

### 2.2. Определение роли

Приоритет источников:

1. группа `5` → `DISPATCHER`;
2. группа `7` → `MANAGER`;
3. обе группы → `DISPATCHER`;
4. иначе уровень доступа `DEPARTMENT_HEAD` / `COMPANY_DIRECTOR` / `HOLDING_DIRECTOR`
   становится одноимённой ролью;
5. `EMPLOYEE`, `null`, неизвестное значение, legacy `MANAGER` / `DISPATCHER` → `EMPLOYEE`.

ID групп (`5`, `7`) остаются только в файле резолвера.

### 2.3. Уровень доступа — вторая ось

`AccessLevel` не меняется и разбирается тем же безопасным способом: `trim`, без учёта
регистра и пробелов, неизвестное значение → `EMPLOYEE`, без исключений.

Роль и уровень могут расходиться: например, диспетчер с уровнем `HOLDING_DIRECTOR`
получает роль `DISPATCHER` и уровень `HOLDING_DIRECTOR`.

### 2.4. Права аддитивны

Доступ к возможности даёт либо роль, либо уровень. Проверка — `canAccess`:

```kotlin
access.role in rule.roles || access.accessLevel in rule.levels
```

### 2.5. Метод проверки права

В `core/authorization/api` добавляется перечень возможностей и политика доступа, как
`UiFeature` + `AccessPolicy` в референсе. Карта прав переезжает из приватных правил
`TaskActionPolicy` в `AccessPolicy`; `TaskActionPolicy` отвечает только за привязку
к статусу задачи.

### 2.6. Новых прав не появляется

Расширение ролей не меняет набор доступных действий: директора получают ровно те же
права, что уже давали их уровни доступа. Поведение экрана задачи остаётся прежним.

---

## 3. Модель (`core/authorization/api`)

```kotlin
data class UserAccess(
    val role: UserRole,
    val accessLevel: AccessLevel,
)

fun resolveUserAccess(
    groups: List<Int>,
    rawAccessLevel: String?,
): UserAccess
```

```kotlin
/** Возможность приложения, доступ к которой проверяется по роли и уровню. */
enum class UiFeature {
    CloseTask,
    ToManagerCheck,
    RejectTask,
    ReworkTask,
    EscalationTask,
    ChangeCommercial,
    EmployeeManagement,
    ReopenTask,
}

object AccessPolicy {
    fun canAccess(feature: UiFeature, access: UserAccess): Boolean
}
```

Внутреннее представление правила:

```kotlin
private data class FeatureAccess(
    val roles: Set<UserRole> = emptySet(),
    val levels: Set<AccessLevel> = emptySet(),
)
```

Карта прав сохраняет текущее поведение:

| Возможность | Роли | Уровни |
|---|---|---|
| `CloseTask` | `MANAGER`, `DISPATCHER` | — |
| `ToManagerCheck` | `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR` | `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR` |
| `RejectTask` | `MANAGER`, `DISPATCHER`, `HOLDING_DIRECTOR` | `HOLDING_DIRECTOR` |
| `ReworkTask` | `MANAGER`, `DISPATCHER`, все директора | все директора |
| `EscalationTask` | `MANAGER`, `DISPATCHER`, все директора | все директора |
| `ChangeCommercial` | `MANAGER`, `DISPATCHER`, `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR` | `DEPARTMENT_HEAD`, `COMPANY_DIRECTOR` |
| `EmployeeManagement` | `MANAGER`, `DISPATCHER`, все директора | все директора |
| `ReopenTask` | `MANAGER`, `DISPATCHER`, все директора | все директора |

Неизвестная возможность → `false` (fail-closed).

---

## 4. Интеграция

- `TaskActionPolicy` хранит только правила статусов и порядок действий. Для каждого
  действия задаётся соответствующая `UiFeature`, доступность = `AccessPolicy.canAccess(...)`
  и подходящий статус.
- Отображение `TaskAction` → `UiFeature` — приватное в `TaskActionPolicy`:
  `Close → CloseTask`, `SubmitForCheck → ToManagerCheck`, `Reject → RejectTask`,
  `Rework → ReworkTask`, `Escalate → EscalationTask`,
  `Commercialize → ChangeCommercial`, `AssignEmployees → EmployeeManagement`,
  `Reopen → ReopenTask`.
- `TaskDetailsViewModel`, `TaskDetailsState`, `TasksModule` и UI не меняются.
- `UserDataMapper`, DTO и DI не меняются: маппер по-прежнему вызывает `resolveUserAccess`.

---

## 5. Тесты и фокус ревью

### Фокус ревью

1. `access_level = null`, пустая строка, мусор — вход выполняется, роль и уровень `EMPLOYEE`.
2. `access_level = COMPANY_DIRECTOR` / `HOLDING_DIRECTOR` / `DEPARTMENT_HEAD` без групп —
   одноимённая роль и тот же уровень.
3. `access_level = MANAGER` / `DISPATCHER` без групп — роль `EMPLOYEE` (legacy).
4. Группы `5` и `7` при директорском `access_level` — роль `DISPATCHER`, но права
   директора сохраняются (аддитивность).
5. Набор доступных действий задачи для всех комбинаций роли, уровня и статуса
   не изменился относительно текущего поведения.

### Наборы тестов

- `UserAccessTest` — таблица «группы × access_level → роль и уровень», включая legacy,
  пустые значения и конфликт групп с директорским уровнем.
- `AccessPolicyTest` — таблица «возможность × доступ → доступно/нет», проверка
  аддитивности, fail-closed для неизвестной возможности не требуется (enum).
- `TaskActionPolicyTest` — прежняя таблица «роль × уровень × статус → действия»
  проходит без изменения ожиданий; добавляются кейсы директорских ролей.
- `UserDataMapperTest`, `TaskDetailsViewModelTest` — без изменений ожиданий,
  компилируются после расширения enum.
- `./gradlew allTests` и `./gradlew detekt` — зелёные.

---

## 6. Влияние и совместимость

- **Действия задачи:** пользователь видит тот же набор действий, что и раньше.
- **Директора без групп:** теперь у них роль-директор, а не `EMPLOYEE`; права те же,
  поэтому UI не меняется. Значение может понадобиться фильтрам и сценариям #147/#123.
- **Сериализация:** `UserRole`/`AccessLevel` не сериализуются и не хранятся в
  `AuthStateDto` по имени, поэтому миграция данных не нужна.
- **Порядок enum:** нигде не используется ordinal; порядок задаётся для читаемости.
- **Расширяемость:** новая возможность = запись в карту `AccessPolicy`; новое действие
  задачи = `UiFeature` + правило статуса.

---

## 7. План задач

### Task 1: Расширить роли и резолвер

**Файлы:**
- Изменить: `core/authorization/api/src/commonMain/kotlin/user/UserRole.kt`
- Изменить: `core/authorization/api/src/commonMain/kotlin/user/UserAccess.kt`
- Тест: `core/authorization/api/src/commonTest/kotlin/user/UserAccessTest.kt`

- [ ] **Шаг 1: Написать падающие табличные тесты**
- [ ] **Шаг 2: Убедиться, что тесты падают**
- [ ] **Шаг 3: Реализовать роли и резолвер**
- [ ] **Шаг 4: Проверить** — `./gradlew :core:authorization:api:allTests`
- [ ] **Шаг 5: Коммит**

### Task 2: Политика доступа в core

**Файлы:**
- Создать: `core/authorization/api/src/commonMain/kotlin/user/UiFeature.kt`
- Создать: `core/authorization/api/src/commonMain/kotlin/user/AccessPolicy.kt`
- Тест: `core/authorization/api/src/commonTest/kotlin/user/AccessPolicyTest.kt`

- [ ] **Шаг 1: Написать падающий тест** — таблица возможностей и комбинированный доступ
- [ ] **Шаг 2: Убедиться, что тест падает**
- [ ] **Шаг 3: Реализовать карту прав и `canAccess`**
- [ ] **Шаг 4: Проверить** — `./gradlew :core:authorization:api:allTests`
- [ ] **Шаг 5: Коммит**

### Task 3: Политика действий задачи через AccessPolicy

**Файлы:**
- Изменить: `features/tasks/impl/src/commonMain/kotlin/domain/policy/TaskActionPolicy.kt`
- Тест: `features/tasks/impl/src/commonTest/kotlin/domain/policy/TaskActionPolicyTest.kt`

- [ ] **Шаг 1: Дополнить тесты директорскими ролями, сохранив прежние ожидания**
- [ ] **Шаг 2: Убедиться, что тесты падают на новых ролях**
- [ ] **Шаг 3: Перенести права в `AccessPolicy`, оставить статусные правила**
- [ ] **Шаг 4: Проверить** — `./gradlew :features:tasks:impl:jvmTest`
- [ ] **Шаг 5: Коммит**

### Task 4: Финальная проверка

- [ ] **Шаг 1:** `./gradlew allTests`
- [ ] **Шаг 2:** `./gradlew detekt`
- [ ] **Шаг 3:** `./gradlew generateCoverageBadge`, закоммитить `coverage-badge.svg`
- [ ] **Шаг 4:** удалить этот документ отдельным коммитом
- [ ] **Шаг 5:** финальное ревью ветки

---

## 8. Что остаётся за исполнителем

- Точная структура `AccessPolicy` (object, sealed-правило или data-класс) — на усмотрение
  исполнителя, важно только поведение `canAccess` и аддитивность.
- Формулировки тестов и группировка кейсов.
- Порядок действий внутри `TaskActionPolicy` должен остаться прежним: `Close`,
  `SubmitForCheck`, `Reject`, `Rework`, `Escalate`, `Commercialize`,
  `AssignEmployees`, `Reopen`.

---

## 9. Ссылки

- PR доработки: https://github.com/oniksen/helpdesk-platform/pull/216
- Референс: `helpdesk-multiplatform`, `shared/src/commonMain/kotlin/userRoles`
