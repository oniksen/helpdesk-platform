# Человекочитаемые метаданные задач: план реализации

> **Для исполняющего агента:** ОБЯЗАТЕЛЬНЫЙ SUB-SKILL — `superpowers:executing-plans` (нативный режим в текущей сессии). `subagent-driven-development` не применять, модель ИИ не менять. Шаги отмечены чекбоксами `- [ ]`.

**Goal:** Загрузить четыре справочника метаданных один раз, сохранить их в репозитории и превратить `TaskData` в гейт с финальными строками для карточки задачи.

**Architecture:** `TasksRepository` получает `loadTasksMeta()`, последовательно запрашивает `/help-desk/v3/tasks/meta/{statuses,categories,buildings,services}` через `safeNetworkCall`, маппит ответы в `TasksMeta` и кэширует в поле экземпляра. `TasksPageDto.toDomain(meta)` подставляет названия вместо ID и кодов; ViewModel до старта опроса страниц вызывает загрузку метаданных и просто копирует готовые поля в `TaskModel`, куда добавлен `category`.

**Tech Stack:** Kotlin Multiplatform (`commonMain`), Ktor, kotlinx.serialization value classes, `safeNetworkCall`, `NetworkResult`, kotlin-test + `ktor-client-mock`, Gradle.

**Spec:** `docs/superpowers/specs/2026-12-01-task-meta-friendly-labels-design.md`

## Global Constraints

- Ветка `feature/task-details-page`; работать в ней, новую не создавать.
- Выполнение: нативно в текущей сессии, без суб-агентов и без смены модели ИИ.
- Первым шагом закоммитить уже существующие незакоммиченные изменения (5 файлов).
- `TaskData` — гейт UI: только финальные не-nullable строки для `building`, `category`, `service`, `status`; сырые ID и коды остаются в DTO.
- `TaskModel` — добавляется только поле `category: String`; остальные поля уже есть в рабочей копии.
- `TaskDetails`, маппер деталей и его тесты не менять; `loadPage`/`loadTaskDetails` сохраняют сигнатуры.
- Код — `commonMain`, тесты — `commonTest`/`jvmTest` модуля `features/tasks/impl`; `core/*` не трогать.
- Адреса: HTTPS, хост `KtorClient.DEFAULT_BASE_URL`, путь `help-desk/v3/tasks/meta/<имя>`; `expectSuccess = true`.
- Запросы оборачиваются в `safeNetworkCall`; при падении любого из четырёх эндпоинтов кэш не обновляется.
- Комментарии на русском, `kotlin.code.style=official`.
- Имена тестов — английская фраза в backticks, нижний регистр, без точки; сообщения ассертов на русском с входными данными; однотипные случаи — таблицей в `private companion object`.
- Коммит: один `-m` на заголовок (≤40 символов, без точки) и один `-m` на весь список пунктов (`- `, точка в конце), без пустых строк между пунктами.
- Перед созданием PR: `./gradlew generateCoverageBadge` и коммит `coverage-badge.svg`.
- Последний этап — ручная проверка заказчиком: запросить результат, при положительном ответе удалить дизайн-документ.

## Review Focus

- Плоский JSON верхнего уровня для `statuses`/`buildings`: value class должен десериализоваться напрямую — тест `parses flat metadata maps from json` в Task 2.
- `services` — массив с числовыми `id`, а `service_id` задачи — строка: ключом карты должна быть строка — тест `maps services ids to names as strings` в Task 2 и `maps metadata into final task labels` в Task 4.
- Неизвестный код или `null` в поле не должен просочиться в `TaskData` как сырой ID — тест `uses placeholders for unknown metadata` в Task 4.
- Ошибка одного мета-эндпоинта не должна оставлять частично заполненный кэш — тест `keeps cache empty when metadata request fails` в Task 3.
- Мок репозитория в UI-тесте должен знать о новом методе, иначе `init` ViewModel упадёт до загрузки страниц — тест `loads the next page on a small phone screen` в Task 5.

---

### Task 1: Коммит существующих изменений

**Files:**
- Modify (уже изменены): `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskModel.kt`, `features/tasks/impl/src/commonMain/kotlin/presentation/screen/compact/TasksPageContentCompact.kt`, `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt`, `features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt`, `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/TasksPageContentCompactPreview.kt`

**Interfaces:**
- Consumes: текущая рабочая копия (5 изменённых файлов).
- Produces: чистое дерево перед реализацией; в `TaskModel` уже есть `description`, `building`, `status`.

- [ ] **Step 1: Проверить состав изменений**

Run: `git status --short`
Expected: ровно 5 файлов из списка выше, без посторонних.

- [ ] **Step 2: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/domain/model/TaskModel.kt features/tasks/impl/src/commonMain/kotlin/presentation/screen/compact/TasksPageContentCompact.kt features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/TasksPageContentCompactPreview.kt
git commit -m "Карточка задачи с деталями" -m "- Добавлены описание, здание и статус в модель задачи.
- Обновлена карточка: заголовок, описание, разделитель и статус.
- Увеличен отступ между карточками списка.
- Обновлено превью экрана задач."
```

---

### Task 2: DTO, домен и маппер метаданных

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskStatusesMetaDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskBuildingsMetaDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskCategoriesMetaDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskCategoryMetaDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskServicesMetaDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskServiceMetaDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TasksMeta.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/CategoryMeta.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/mapper/ToDomainMapper.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/data/mapper/TasksMetaMapperTest.kt`

**Interfaces:**
- Consumes: `@Serializable`, `@SerialName`, `kotlinx.serialization.json.Json`.
- Produces: `TaskStatusesMetaDto`, `TaskBuildingsMetaDto`, `TaskCategoriesMetaDto`, `TaskServicesMetaDto` (value classes с свойством `values`); `TaskCategoryMetaDto`, `TaskServiceMetaDto`; `TasksMeta(statuses, categories, buildings, services)` с `companion object { val EMPTY }`; `CategoryMeta(id, name, defaultLabelColor)`; `internal fun TaskStatusesMetaDto.toDomain(): Map<String, String>`, `TaskBuildingsMetaDto.toDomain(): Map<String, String>`, `TaskCategoriesMetaDto.toDomain(): Map<String, CategoryMeta>`, `TaskServicesMetaDto.toDomain(): Map<String, String>`.

- [ ] **Step 1: Написать падающие тесты маппера и десериализации**

Создать `TasksMetaMapperTest.kt` с тестами:

```kotlin
@Test
fun `parses flat metadata maps from json`() {
    val statuses = Json.decodeFromString<TaskStatusesMetaDto>(STATUSES_JSON)
    val buildings = Json.decodeFromString<TaskBuildingsMetaDto>(BUILDINGS_JSON)

    assertEquals(mapOf("ACCEPTED" to "Принято в работу"), statuses.toDomain(), "Неверный статус: $STATUSES_JSON")
    assertEquals(mapOf("221" to "1"), buildings.toDomain(), "Неверное здание: $BUILDINGS_JSON")
}

@Test
fun `maps category entries with color`() {
    val dto = Json.decodeFromString<TaskCategoriesMetaDto>(CATEGORIES_JSON)

    assertEquals(
        CategoryMeta(4571, "Текущая", "#FFA500"),
        dto.toDomain()["CURRENT"],
        "Неверная категория: $CATEGORIES_JSON",
    )
}

@Test
fun `maps services ids to names as strings`() {
    val dto = Json.decodeFromString<TaskServicesMetaDto>(SERVICES_JSON)

    assertEquals(
        mapOf("18" to "Электрики"),
        dto.toDomain(),
        "Неверный сервис: $SERVICES_JSON",
    )
}

@Test
fun `returns empty domain for empty metadata`() {
    assertEquals(emptyMap(), Json.decodeFromString<TaskStatusesMetaDto>("{}").toDomain(), "Пустой ответ статусов")
    assertEquals(emptyMap(), Json.decodeFromString<TaskServicesMetaDto>("[]").toDomain(), "Пустой ответ сервисов")
}
```

В `private companion object` — JSON-фикстуры: `STATUSES_JSON` (`{"ACCEPTED":"Принято в работу"}`), `BUILDINGS_JSON` (`{"221":"1"}`), `CATEGORIES_JSON` (`{"CURRENT":{"id":4571,"name":"Текущая","default_label_color":"#FFA500"}}`), `SERVICES_JSON` (`[{"id":18,"name":"Электрики","path":"http://example/img.png"},{"id":19,"name":null,"path":null}]`). Второй элемент services проверяет пропуск записи без имени.

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.mapper.TasksMetaMapperTest"`
Expected: FAIL — не разрешаются ссылки на DTO, `TasksMeta` и `toDomain()`.

- [ ] **Step 3: Создать DTO и домен, добавить мапперы**

Сигнатуры (тела пишутся по образцу существующих DTO; все поля nullable со значениями по умолчанию):

```kotlin
// data/dto/TaskStatusesMetaDto.kt
@Serializable
@JvmInline
value class TaskStatusesMetaDto(val values: Map<String, String>)

// data/dto/TaskBuildingsMetaDto.kt
@Serializable
@JvmInline
value class TaskBuildingsMetaDto(val values: Map<String, String>)

// data/dto/TaskCategoriesMetaDto.kt
@Serializable
@JvmInline
value class TaskCategoriesMetaDto(val values: Map<String, TaskCategoryMetaDto>)

// data/dto/TaskCategoryMetaDto.kt
@Serializable
data class TaskCategoryMetaDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("name") val nameDto: String? = null,
    @SerialName("default_label_color") val defaultLabelColorDto: String? = null,
)

// data/dto/TaskServicesMetaDto.kt
@Serializable
@JvmInline
value class TaskServicesMetaDto(val values: List<TaskServiceMetaDto>)

// data/dto/TaskServiceMetaDto.kt
@Serializable
data class TaskServiceMetaDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("name") val nameDto: String? = null,
    @SerialName("path") val pathDto: String? = null,
)

// domain/model/TasksMeta.kt
data class TasksMeta(
    val statuses: Map<String, String> = emptyMap(),
    val categories: Map<String, CategoryMeta> = emptyMap(),
    val buildings: Map<String, String> = emptyMap(),
    val services: Map<String, String> = emptyMap(),
) {
    companion object {
        val EMPTY = TasksMeta()
    }
}

// domain/model/CategoryMeta.kt
data class CategoryMeta(
    val id: Int?,
    val name: String,
    val defaultLabelColor: String?,
)
```

В `ToDomainMapper.kt` добавить четыре `internal fun ...toDomain()`: статусы и здания возвращают `values` как есть; категории — `mapValues` в `CategoryMeta` с `name = nameDto ?: "Не указано"`; сервисы — `mapNotNull` с парой `idDto.toString() to nameDto` и финальным `toMap()` (записи без `id` или `name` пропускаются). Если value class не разберёт плоский JSON, заменить обёртки на `typealias` над `Map`/`List`, сохранив те же сигнатуры `toDomain()`.

- [ ] **Step 4: Убедиться, что тесты проходят**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.mapper.TasksMetaMapperTest"`
Expected: PASS (4 теста).

- [ ] **Step 5: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data/dto/TaskStatusesMetaDto.kt features/tasks/impl/src/commonMain/kotlin/data/dto/TaskBuildingsMetaDto.kt features/tasks/impl/src/commonMain/kotlin/data/dto/TaskCategoriesMetaDto.kt features/tasks/impl/src/commonMain/kotlin/data/dto/TaskCategoryMetaDto.kt features/tasks/impl/src/commonMain/kotlin/data/dto/TaskServicesMetaDto.kt features/tasks/impl/src/commonMain/kotlin/data/dto/TaskServiceMetaDto.kt features/tasks/impl/src/commonMain/kotlin/domain/model/TasksMeta.kt features/tasks/impl/src/commonMain/kotlin/domain/model/CategoryMeta.kt features/tasks/impl/src/commonMain/kotlin/data/mapper/ToDomainMapper.kt features/tasks/impl/src/commonTest/kotlin/data/mapper/TasksMetaMapperTest.kt
git commit -m "Метаданные задач: DTO и домен" -m "- Добавлены DTO и домен для четырёх справочников задач.
- Добавлены мапперы метаданных и тесты десериализации."
```

---

### Task 3: Методы загрузки и сохранения метаданных в репозитории

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepository.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/data/repository/TasksMetaRepositoryTest.kt`

**Interfaces:**
- Consumes: `TasksMeta`, `Task*MetaDto.toDomain()` из Task 2, `KtorClient.baseInstance()`, `safeNetworkCall`, `NetworkResult`.
- Produces: `TasksRepository.loadTasksMeta(): NetworkResult<TasksMeta>`; в `TasksRepositoryImpl` — кэш `tasksMeta: TasksMeta? = null` (повторный вызов возвращает его без запросов), доступный `loadPage` в Task 4.

- [ ] **Step 1: Написать падающие тесты репозитория**

Создать `TasksMetaRepositoryTest.kt` с `FakeKtorClient` по образцу `TaskDetailsRepositoryTest` и тестами:

```kotlin
@Test
fun `requests all four metadata endpoints`() = runTest {
    val engine = MockEngine { request -> respond(metaBody(request.url.encodedPath), headers = JSON_HEADERS) }
    val repository = TasksRepositoryImpl(FakeKtorClient(engine))

    repository.loadTasksMeta()

    assertEquals(
        setOf(
            "https://helpdesk.lpmti.ru/help-desk/v3/tasks/meta/statuses",
            "https://helpdesk.lpmti.ru/help-desk/v3/tasks/meta/categories",
            "https://helpdesk.lpmti.ru/help-desk/v3/tasks/meta/buildings",
            "https://helpdesk.lpmti.ru/help-desk/v3/tasks/meta/services",
        ),
        engine.requestHistory.map { it.url.toString() }.toSet(),
        "Неверные адреса справочников: ${engine.requestHistory.map { it.url }}",
    )
}

@Test
fun `maps metadata responses into domain`() = runTest {
    val engine = MockEngine { request -> respond(metaBody(request.url.encodedPath), headers = JSON_HEADERS) }

    val result = TasksRepositoryImpl(FakeKtorClient(engine)).loadTasksMeta()

    check(result is NetworkResult.Success<*>) { "Ожидался успех: $result" }
    val meta = result.data as TasksMeta
    assertEquals("Принято в работу", meta.statuses["ACCEPTED"], "Неверный статус: $meta")
    assertEquals("Текущая", meta.categories["CURRENT"]?.name, "Неверная категория: $meta")
    assertEquals("1", meta.buildings["221"], "Неверное здание: $meta")
    assertEquals("Электрики", meta.services["18"], "Неверный сервис: $meta")
}

@Test
fun `reuses cached metadata on repeated calls`() = runTest {
    val engine = MockEngine { request -> respond(metaBody(request.url.encodedPath), headers = JSON_HEADERS) }
    val repository = TasksRepositoryImpl(FakeKtorClient(engine))

    repository.loadTasksMeta()
    repository.loadTasksMeta()

    assertEquals(4, engine.requestHistory.size, "Справочники запрошены повторно: ${engine.requestHistory.map { it.url }}")
}

@Test
fun `keeps cache empty when metadata request fails`() = runTest {
    var servicesAvailable = false
    val engine = MockEngine { request ->
        if (request.url.encodedPath.endsWith("services") && !servicesAvailable) {
            respond("""{"message":"error"}""", HttpStatusCode.InternalServerError, JSON_HEADERS)
        } else {
            respond(metaBody(request.url.encodedPath), headers = JSON_HEADERS)
        }
    }
    val repository = TasksRepositoryImpl(FakeKtorClient(engine))

    val failed = repository.loadTasksMeta()
    check(failed is NetworkResult.Error) { "Ожидалась ошибка: $failed" }
    servicesAvailable = true
    val retry = repository.loadTasksMeta()

    check(retry is NetworkResult.Success<*>) { "Повторная загрузка должна быть успешной: $retry" }
    assertEquals(8, engine.requestHistory.size, "Кэш был сохранён после ошибки: ${engine.requestHistory.map { it.url }}")
}
```

`metaBody(path)` возвращает минимальные JSON по образцу из Task 2 (по одному элементу на справочник).

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.repository.TasksMetaRepositoryTest"`
Expected: FAIL — `loadTasksMeta` отсутствует в контракте и реализации.

- [ ] **Step 3: Добавить метод в контракт**

В `TasksRepository.kt` рядом с `loadTaskDetails` добавить с KDoc на русском:

```kotlin
/** Однократная загрузка справочников статусов, категорий, зданий и сервисов. */
suspend fun loadTasksMeta(): NetworkResult<TasksMeta>
```

Импорт `domain.model.TasksMeta`.

- [ ] **Step 4: Реализовать метод и кэш**

В `TasksRepositoryImpl` добавить `private var tasksMeta: TasksMeta? = null` и `override suspend fun loadTasksMeta(): NetworkResult<TasksMeta>`. В начале — `tasksMeta?.let { return NetworkResult.Success(it) }`; затем `safeNetworkCall { ... }` с четырьмя GET по образцу `loadTaskDetails` (`method = HttpMethod.Get`, `expectSuccess = true`, `protocol = URLProtocol.HTTPS`, `host = KtorClient.DEFAULT_BASE_URL`, `path("help-desk", "v3", "tasks", "meta", <имя>)`), каждый `.body<...MetaDto>().toDomain()`; в конце собрать `TasksMeta(statuses, categories, buildings, services)`, записать в кэш и вернуть. Допустимо вынести повторяющийся GET в приватный `inline fun <reified T> getMeta(vararg segments: String): T`. Существующие методы не трогать.

- [ ] **Step 5: Убедиться, что тесты проходят**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.repository.TasksMetaRepositoryTest"`
Expected: PASS (4 теста).

- [ ] **Step 6: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepository.kt features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt features/tasks/impl/src/commonTest/kotlin/data/repository/TasksMetaRepositoryTest.kt
git commit -m "Загрузка метаданных задач" -m "- Добавлен метод загрузки четырёх справочников задач.
- Реализовано сохранение справочников в кэше репозитория.
- Добавлены тесты адресов, ответа и кэширования."
```

---

### Task 4: TaskData как гейт и преобразование в маппере

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskData.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/mapper/ToDomainMapper.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt` (`loadPage`)
- Modify: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPaginationUiTest.kt` (фикстура)
- Test: `features/tasks/impl/src/commonTest/kotlin/data/mapper/TasksPageMapperTest.kt`

**Interfaces:**
- Consumes: `TasksMeta`, `TasksPageDto.toDomain(meta)`, `TasksRepositoryImpl.tasksMeta` из Task 3.
- Produces: `TaskData(building: String, category: String, commercial: Boolean, contacts: List<String>, dateCreate: String?, description: String, id: Int, initiator: String, reopenCount: Int, service: String, status: String, statuses: Statuses, title: String)`; `internal fun TasksPageDto.toDomain(meta: TasksMeta = TasksMeta.EMPTY): TasksPage`.

- [ ] **Step 1: Написать падающие тесты маппера списка**

Создать `TasksPageMapperTest.kt`:

```kotlin
@Test
fun `maps metadata into final task labels`() {
    val dto = TasksPageDto(
        dataDto = listOf(
            TaskDataDto(
                buildingDto = 221,
                categoryDto = "CURRENT",
                idDto = "42",
                serviceIdDto = "18",
                statusDto = "ACCEPTED",
                titleDto = "Замена лампы",
            ),
        ),
    )
    val meta = TasksMeta(
        statuses = mapOf("ACCEPTED" to "Принято в работу"),
        categories = mapOf("CURRENT" to CategoryMeta(4571, "Текущая", "#FFA500")),
        buildings = mapOf("221" to "1"),
        services = mapOf("18" to "Электрики"),
    )

    val task = dto.toDomain(meta).data.single()

    assertEquals("1", task.building, "Неверное здание: $task")
    assertEquals("Текущая", task.category, "Неверная категория: $task")
    assertEquals("Электрики", task.service, "Неверный сервис: $task")
    assertEquals("Принято в работу", task.status, "Неверный статус: $task")
}

@Test
fun `uses placeholders for unknown metadata`() {
    val cases = listOf(
        TaskDataDto(buildingDto = 999, categoryDto = "UNKNOWN", serviceIdDto = "999", statusDto = "UNKNOWN") to
            Triple("Не указано", "Не указано", "Не указан"),
        TaskDataDto() to Triple("Не указано", "Текущая", "Не указан"),
    )

    cases.forEach { (dto, expected) ->
        val task = TasksPageDto(dataDto = listOf(dto.copy(idDto = "1"))).toDomain(TasksMeta.EMPTY).data.single()
        assertEquals(expected.first, task.building, "Неверное здание для $dto")
        assertEquals(expected.second, task.category, "Неверная категория для $dto")
        assertEquals(expected.third, task.service, "Неверный сервис для $dto")
        assertEquals("Не указано", task.status, "Неверный статус для $dto")
    }
}

@Test
fun `rejects task without id`() {
    val dto = TasksPageDto(dataDto = listOf(TaskDataDto(titleDto = "Без ID")))

    assertFailsWith<MappingFailed>("Ожидалась ошибка маппинга для $dto") { dto.toDomain() }
}
```

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.mapper.TasksPageMapperTest"`
Expected: FAIL — у `TasksPageDto.toDomain` нет параметра `meta`, у `TaskData` нет полей `service`/финальных типов.

- [ ] **Step 3: Обновить TaskData и маппер**

`TaskData` — ровно те поля и типы из блока Interfaces (сырые `building: Int?`, `serviceId`, nullable `status` удаляются; `statuses`, `dateCreate` и остальное остаются).

В `ToDomainMapper.kt`:
- `internal fun TasksPageDto.toDomain(meta: TasksMeta = TasksMeta.EMPTY): TasksPage`;
- `private fun TaskDataDto.toDomain(meta: TasksMeta): TaskData`;
- `building = meta.buildings[buildingDto?.toString().orEmpty()] ?: "Не указано"`;
- `category = categoryDto?.let { meta.categories[it]?.name ?: "Не указано" } ?: "Текущая"`;
- `service = meta.services[serviceIdDto.orEmpty()] ?: "Не указан"`;
- `status = statusDto?.let { meta.statuses[it] ?: "Не указано" } ?: "Не указано"`;
- отсутствующий `id` по-прежнему бросает `MappingFailed(field = "TaskDataDto.id", ...)`.

Маппер деталей и `StatusesDto?.toDomain()` не трогать.

- [ ] **Step 4: Передать кэш в loadPage и обновить фикстуру UI-теста**

В `TasksRepositoryImpl.loadPage` заменить `.body<TasksPageDto>().toDomain()` на `.body<TasksPageDto>().toDomain(tasksMeta ?: TasksMeta.EMPTY)`.

В `TasksPaginationUiTest.task()` заменить поля на `building = "1"`, `category = "Текущая"`, `service = "Электрики"`, `status = "Принято в работу"` (остальная фикстура без изменений).

- [ ] **Step 5: Убедиться, что тесты проходят**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.mapper.TasksPageMapperTest"`
Expected: PASS (3 теста).

- [ ] **Step 6: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/domain/model/TaskData.kt features/tasks/impl/src/commonMain/kotlin/data/mapper/ToDomainMapper.kt features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPaginationUiTest.kt features/tasks/impl/src/commonTest/kotlin/data/mapper/TasksPageMapperTest.kt
git commit -m "Преобразование метаданных в UI" -m "- TaskData теперь содержит только финальные значения для карточки.
- Маппер списка подставляет названия статусов, категорий, зданий и сервисов.
- Обновлены тесты маппера и фикстура UI-теста."
```

---

### Task 5: Интеграция в ViewModel и карточку

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskModel.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt`
- Modify: `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/TasksPageContentCompactPreview.kt`
- Modify: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPaginationUiTest.kt`

**Interfaces:**
- Consumes: `TaskData` с финальными полями из Task 4, `TasksRepository.loadTasksMeta()` из Task 3.
- Produces: `TaskModel(..., category: String)`; карточка показывает сервис, категорию, здание и статус; UI-тест сначала грузит метаданные, затем страницы.

- [ ] **Step 1: Обновить мок и добавить проверку отображения**

В `TasksPaginationUiTest.setUp()` добавить стаб:

```kotlin
everySuspend { loadTasksMeta() } returns NetworkResult.Success(TasksMeta.EMPTY)
```

В `runPaginationScenario` после появления первого элемента добавить проверку, что в карточке виден дружелюбный статус:

```kotlin
onNodeWithText("Принято в работу").assertIsDisplayed()
```

- [ ] **Step 2: Убедиться, что тест падает**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "presentation.screen.TasksPaginationUiTest"`
Expected: FAIL — `loadTasksMeta` не вызывается/не застаблен, либо текст статуса не отображается.

- [ ] **Step 3: Интегрировать метаданные в ViewModel**

В `init` до `_currentPage.flatMapLatest` один раз выполнить `tasksRepository.loadTasksMeta().getResultOrSendEffect { error -> showError(error = error) }` в том же `scope.launch`, затем запустить существующий поток страниц. В `onDataLoaded` заменить тело создания `TaskModel` на копирование готовых полей:

```kotlin
entityCache[it.id.toLong()] = TaskModel(
    id = it.id.toLong(),
    title = it.title,
    description = it.description,
    service = it.service,
    dateCreate = it.dateCreate ?: "Не указано",          // TODO: сериализатор даты
    building = it.building,
    status = it.status,
    category = it.category,
)
```

- [ ] **Step 4: Добавить категорию в модель и карточку**

В `TaskModel` добавить `val category: String`. В `TaskItemCard` обернуть существующий `ServiceLabel` и новый `CategoryLabel(value = data.category)` в `Row(horizontalArrangement = Arrangement.spacedBy(8.dp))` в начале `Column`; `CategoryLabel` — такой же `Card` с `tertiaryContainer`. В `TasksPageContentCompactPreview.previewState` добавить `category = "Текущая"`.

- [ ] **Step 5: Убедиться, что тесты проходят**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "presentation.screen.TasksPaginationUiTest"`
Expected: PASS (4 теста).

- [ ] **Step 6: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt features/tasks/impl/src/commonMain/kotlin/domain/model/TaskModel.kt features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/TasksPageContentCompactPreview.kt features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPaginationUiTest.kt
git commit -m "Дружелюбные поля в карточке" -m "- ViewModel загружает справочники до отображения списка.
- Карточка показывает категорию вместе с сервисом.
- Убраны временные подстановки ID и кодов в ViewModel."
```

---

### Task 6: Финальные проверки и бейдж покрытия

**Files:**
- Modify: `coverage-badge.svg` (генерируется)

**Interfaces:**
- Consumes: все изменения Task 1–5.

- [ ] **Step 1: Прогнать все проверки**

Run: `./gradlew allTests`
Expected: PASS на JVM и JS.

Run: `./gradlew detekt`
Expected: PASS.

Run: `./gradlew --warning-mode=fail help`
Expected: PASS (как в CI).

- [ ] **Step 2: Обновить бейдж покрытия**

Run: `./gradlew generateCoverageBadge`
Expected: `coverage-badge.svg` обновлён в корне репозитория.

- [ ] **Step 3: Закоммитить бейдж**

```bash
git add coverage-badge.svg
git commit -m "Обновить бейдж покрытия" -m "- Обновлён бейдж покрытия после добавления справочников задач."
```

---

### Task 7: Ручная проверка заказчика

**Files:**
- Delete: `docs/superpowers/specs/2026-12-01-task-meta-friendly-labels-design.md` — только после подтверждения.

**Interfaces:**
- Consumes: результат Task 6.

- [ ] **Step 1: Запросить результат ручной проверки**

Спросить у заказчика, что проверить: отображение статуса, категории, здания и сервиса в карточке; работу списка при недоступности справочников; отсутствие сырых ID и кодов в UI. Дождаться ответа.

- [ ] **Step 2: При положительном результате удалить дизайн-документ**

```bash
rm docs/superpowers/specs/2026-12-01-task-meta-friendly-labels-design.md
```

Если результат отрицательный — исправить найденные проблемы, повторить Task 6 и снова запросить проверку.
