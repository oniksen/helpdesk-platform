# Загрузка деталей задачи: план реализации

> **Для исполняющего агента:** ОБЯЗАТЕЛЬНЫЙ SUB-SKILL — `superpowers:executing-plans` (нативный режим в текущей сессии). `subagent-driven-development` не применять, модель не менять. Шаги отмечены чекбоксами `- [ ]`.

**Goal:** Добавить в `TasksRepository` метод загрузки подробной информации о задаче по `id` и реализовать его по образцу `loadPage`, с отдельными DTO, доменной моделью и маппером.

**Architecture:** Ответ `GET /help-desk/v3/tasks/{id}` разбирается в отдельный `TaskDetailsDto` со вложенными DTO (`history`, три счётчика), затем маппером `toDomain()` превращается в `TaskDetails`; статусы переиспользуют `StatusesDto`/`Statuses`. Вызов обёрнут в `safeNetworkCall`, как в `loadPage`. Контракт списка не меняется.

**Tech Stack:** Kotlin Multiplatform (`commonMain`), Ktor, kotlinx.serialization, `safeNetworkCall`, kotlin-test, `ktor-client-mock`, Gradle.

**Spec:** `docs/superpowers/specs/2026-11-30-task-details-loading-design.md`

## Global Constraints

- Ветка `feature/task-details-page`, создана от `develop`; работать в ней.
- Выполнение: нативно в текущей сессии, без sub-агентов и без смены модели.
- Код — в `commonMain`, API/Impl-разделение; production-код меняется только в `features/tasks/impl` (плюс тесты и бейдж).
- Адрес запроса: HTTPS, хост `helpdesk.lpmti.ru`, путь `help-desk/v3/tasks/<id>`; `id` — сегмент пути, не query-параметр.
- `safeNetworkCall`, `NetworkResult`, `AppException`, `KtorClient` не менять; HTTP 400 → `NetworkResult.Error(AppException.Network.ServerError(400, ...))`, тело `{"message": ...}` не разбирается.
- Тело ошибки и `unknown_task` в UI не пробрасывать (отдельная задача на общий слой ошибок).
- `history[].assigned`, `history[].in_progress`, `history[].completed`, `reopen_history` и `reject_history` — `List<String>` (временные метки); `rework_history` — массив объектов `{rework_id, reason, rework_date_time}`, в домен попадает `rework_date_time`. id пользователя в истории — `history[].user_id`; `service_id` — число; даты остаются строками формата `30.11.2026 11:11:33`.
- Значения по умолчанию в маппере: «Не указано», «Не указан инициатор», `CURRENT`, `false`, пустые списки, `0` для счётчиков; отсутствующий `id` — ошибка, как в `TaskDataDto.toDomain()`.
- Комментарии на русском; `kotlin.code.style=official`.
- Имена тестов — английская фраза в backticks, нижний регистр, без точки; сообщения ассертов на русском с входными данными; однотипные случаи — таблицей.
- Коммит: один `-m` на заголовок (≤40 символов, без точки) и один `-m` на весь список пунктов (`- `, точка в конце), без пустых строк между пунктами.
- Перед PR: `./gradlew generateCoverageBadge` и коммит обновлённого `coverage-badge.svg`.

## Review Focus

- Отсутствует `id` в ответе → маппер должен бросать ошибку, а не возвращать задачу с `id = 0`; тест `rejects details without id` в Task 1.
- `null` внутри `contacts`, `history`, `assigned`, `in_progress`, `*_history` → отфильтрованы, в домене нет null; тест `filters null entries from detail collections` в Task 1.
- `service_id` — число (18), а не строка как в списке; `history[].assigned` — id, `in_progress` — строки-метки → маппинг без падения; тест `maps complete task details response to domain model` в Task 1.
- HTTP 400 с `{"message":"unknown_task"}` → `NetworkResult.Error` с `ServerError.code == 400`, исключение не выходит наружу; тест `returns server error for unknown task` в Task 2.
- Адрес: `/help-desk/v3/tasks/6936`, HTTPS, хост `helpdesk.lpmti.ru`, без query-параметров; тест `requests task details by id in path` в Task 2.

---

### Task 1: DTO, модель и маппер деталей задачи

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskDetailsDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskHistoryItemDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/TaskCountersDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskDetails.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskHistoryItem.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskCounters.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/mapper/ToDomainMapper.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/data/mapper/TaskDetailsMapperTest.kt`

**Interfaces:**
- Consumes: `data.dto.StatusesDto`, `domain.model.Statuses`, приватный `StatusesDto?.toDomain(): Statuses` из `ToDomainMapper.kt`.
- Produces: `TaskDetailsDto.toDomain(): TaskDetails`; модели `TaskDetails`, `TaskHistoryItem`, `TaskCounters`.

- [ ] **Step 1: Написать падающие тесты маппера**

Создать `features/tasks/impl/src/commonTest/kotlin/data/mapper/TaskDetailsMapperTest.kt`:

```kotlin
package data.mapper

import data.dto.StatusesDto
import data.dto.TaskDetailsDto
import data.dto.TaskHistoryItemDto
import data.dto.TaskRejectDto
import data.dto.TaskReopenDto
import data.dto.TaskReworkDto
import domain.model.Statuses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TaskDetailsMapperTest {

    @Test
    fun `maps complete task details response to domain model`() {
        val dto = TaskDetailsDto(
            idDto = 6936,
            titleDto = "\"Дизайн парк\"",
            descriptionDto = "1 корп, 2 эт, в коридоре, возле офиса № 203, моргает лампа, необходимо заменить, с собой взять лестницу.",
            dateCreateDto = "30.11.2026 11:11:33",
            dateCloseDto = null,
            serviceIdDto = 18,
            initiatorDto = "Александра",
            contactsDto = listOf("8-953-356-03-97"),
            buildingDto = 221,
            floorDto = "2",
            roomDto = null,
            statusDto = "ACCEPTED",
            commercialDto = false,
            categoryDto = "CURRENT",
            statusesDto = StatusesDto(
                assignedUsersDto = emptyList(),
                completedUsersDto = emptyList(),
                inProgressUsersDto = listOf(39),
            ),
            historyDto = listOf(
                TaskHistoryItemDto(
                    userIdDto = 39,
                    assignedDto = listOf(12),
                    inProgressDto = listOf("2026-11-30 11:40:15"),
                    completedDto = emptyList(),
                ),
            ),
            reopenDto = TaskReopenDto(countDto = null, historyDto = emptyList()),
            reworkDto = TaskReworkDto(countDto = null, historyDto = emptyList()),
            rejectDto = TaskRejectDto(countDto = null, historyDto = emptyList()),
        )

        val result = dto.toDomain()

        assertEquals(6936, result.id, "Неверный ID для деталей $dto")
        assertEquals("\"Дизайн парк\"", result.title, "Неверный заголовок для деталей $dto")
        assertEquals(18, result.serviceId, "Неверный service_id для деталей $dto")
        assertEquals("30.11.2026 11:11:33", result.dateCreate, "Неверная дата создания для деталей $dto")
        assertNull(result.dateClose, "Дата закрытия должна быть null для деталей $dto")
        assertEquals(221, result.building, "Неверный корпус для деталей $dto")
        assertEquals("2", result.floor, "Неверный этаж для деталей $dto")
        assertNull(result.room, "Кабинет должен быть null для деталей $dto")
        assertEquals(listOf("8-953-356-03-97"), result.contacts, "Неверные контакты для деталей $dto")
        assertEquals(
            Statuses(emptyList(), emptyList(), listOf(39)),
            result.statuses,
            "Неверные статусы для деталей $dto",
        )
        assertEquals(1, result.history.size, "Неверная история для деталей $dto")
        assertEquals(39, result.history.single().userId, "Неверный пользователь в истории $dto")
        assertEquals(listOf(12), result.history.single().assigned, "Неверные назначения в истории $dto")
        assertEquals(
            listOf("2026-11-30 11:40:15"),
            result.history.single().inProgress,
            "Неверные метки in_progress в истории $dto",
        )
        assertEquals(0, result.reopen.count, "Неверный reopen_count для деталей $dto")
        assertEquals(0, result.rework.count, "Неверный rework_count для деталей $dto")
        assertEquals(0, result.reject.count, "Неверный reject_count для деталей $dto")
    }

    @Test
    fun `fills defaults for missing detail fields`() {
        val dto = TaskDetailsDto()

        val result = dto.toDomain()

        assertEquals("Не указано", result.title, "Неверный заголовок по умолчанию для $dto")
        assertEquals("Не указано", result.description, "Неверное описание по умолчанию для $dto")
        assertEquals("Не указан инициатор", result.initiator, "Неверный инициатор по умолчанию для $dto")
        assertEquals("CURRENT", result.category, "Неверная категория по умолчанию для $dto")
        assertFalse(result.commercial, "Коммерческая задача по умолчанию для $dto")
        assertEquals(0, result.serviceId, "Неверный service_id по умолчанию для $dto")
        assertTrue(result.contacts.isEmpty(), "Контакты по умолчанию должны быть пустыми для $dto")
        assertTrue(result.history.isEmpty(), "История по умолчанию должна быть пустой для $dto")
        assertEquals(0, result.reopen.count, "reopen_count по умолчанию для $dto")
        assertTrue(result.reopen.history.isEmpty(), "reopen_history по умолчанию пустой для $dto")
        assertEquals(
            Statuses(emptyList(), emptyList(), emptyList()),
            result.statuses,
            "Статусы по умолчанию для $dto",
        )
        assertNull(result.dateCreate, "Дата создания по умолчанию для $dto")
        assertNull(result.dateClose, "Дата закрытия по умолчанию для $dto")
        assertNull(result.building, "Корпус по умолчанию для $dto")
        assertNull(result.floor, "Этаж по умолчанию для $dto")
        assertNull(result.room, "Кабинет по умолчанию для $dto")
        assertNull(result.status, "Статус по умолчанию для $dto")
    }

    @Test
    fun `filters null entries from detail collections`() {
        val dto = TaskDetailsDto(
            idDto = 42,
            contactsDto = listOf("8-953-356-03-97", null),
            historyDto = listOf(
                null,
                TaskHistoryItemDto(
                    userIdDto = 39,
                    assignedDto = listOf(null, 12),
                    inProgressDto = listOf("2026-11-30 11:40:15", null),
                    completedDto = null,
                ),
            ),
            reopenDto = TaskReopenDto(countDto = 1, historyDto = listOf("2026-11-30 11:40:15", null)),
        )

        val result = dto.toDomain()

        assertEquals(listOf("8-953-356-03-97"), result.contacts, "Не отфильтрованы контакты $dto")
        assertEquals(1, result.history.size, "Не отфильтрована история $dto")
        assertEquals(listOf(12), result.history.single().assigned, "Не отфильтрованы назначения $dto")
        assertEquals(
            listOf("2026-11-30 11:40:15"),
            result.history.single().inProgress,
            "Не отфильтрованы метки in_progress $dto",
        )
        assertTrue(result.history.single().completed.isEmpty(), "completed должен быть пустым для $dto")
        assertEquals(
            listOf("2026-11-30 11:40:15"),
            result.reopen.history,
            "Не отфильтрован reopen_history $dto",
        )
    }

    @Test
    fun `rejects details without id`() {
        val dto = TaskDetailsDto(titleDto = "Без ID")

        assertFailsWith<IllegalStateException>("Ожидалась ошибка для деталей без ID: $dto") {
            dto.toDomain()
        }
    }
}
```

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.mapper.TaskDetailsMapperTest"`
Expected: FAIL — не разрешаются ссылки на `TaskDetailsDto`, `TaskHistoryItemDto`, `TaskReopenDto`, `TaskDetails` и `toDomain()`.

- [ ] **Step 3: Создать DTO и доменные модели, добавить маппер**

Создать файлы с ровно такими сигнатурами (тела — по образцу существующих DTO/моделей; все поля nullable со значениями по умолчанию, `@SerialName` совпадают с ключами ответа):

```kotlin
// data/dto/TaskDetailsDto.kt
@Serializable
data class TaskDetailsDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("title") val titleDto: String? = null,
    @SerialName("description") val descriptionDto: String? = null,
    @SerialName("date_create") val dateCreateDto: String? = null,
    @SerialName("date_close") val dateCloseDto: String? = null,
    @SerialName("service_id") val serviceIdDto: Int? = null,
    @SerialName("initiator") val initiatorDto: String? = null,
    @SerialName("contacts") val contactsDto: List<String?>? = null,
    @SerialName("building") val buildingDto: Int? = null,
    @SerialName("floor") val floorDto: String? = null,
    @SerialName("room") val roomDto: String? = null,
    @SerialName("status") val statusDto: String? = null,
    @SerialName("commercial") val commercialDto: Boolean? = null,
    @SerialName("category") val categoryDto: String? = null,
    @SerialName("statuses") val statusesDto: StatusesDto? = null,
    @SerialName("history") val historyDto: List<TaskHistoryItemDto?>? = null,
    @SerialName("reopen") val reopenDto: TaskReopenDto? = null,
    @SerialName("rework") val reworkDto: TaskReworkDto? = null,
    @SerialName("reject") val rejectDto: TaskRejectDto? = null,
)

// data/dto/TaskHistoryItemDto.kt
@Serializable
data class TaskHistoryItemDto(
    @SerialName("user_id") val userIdDto: Int? = null,
    @SerialName("assigned") val assignedDto: List<Int?>? = null,
    @SerialName("in_progress") val inProgressDto: List<String?>? = null,
    @SerialName("completed") val completedDto: List<String?>? = null,
)

// data/dto/TaskCountersDto.kt — три DTO, у каждого свои ключи счётчика
@Serializable
data class TaskReopenDto(
    @SerialName("reopen_count") val countDto: Int? = null,
    @SerialName("reopen_history") val historyDto: List<String?>? = null,
)
@Serializable
data class TaskReworkDto(
    @SerialName("rework_count") val countDto: Int? = null,
    @SerialName("rework_history") val historyDto: List<String?>? = null,
)
@Serializable
data class TaskRejectDto(
    @SerialName("reject_count") val countDto: Int? = null,
    @SerialName("reject_history") val historyDto: List<String?>? = null,
)

// domain/model/TaskDetails.kt
data class TaskDetails(
    val id: Int,
    val title: String,
    val description: String,
    val dateCreate: String?,
    val dateClose: String?,
    val serviceId: Int,
    val initiator: String,
    val contacts: List<String>,
    val building: Int?,
    val floor: String?,
    val room: String?,
    val status: String?,
    val commercial: Boolean,
    val category: String,
    val statuses: Statuses,
    val history: List<TaskHistoryItem>,
    val reopen: TaskCounters,
    val rework: TaskCounters,
    val reject: TaskCounters,
)

// domain/model/TaskHistoryItem.kt
data class TaskHistoryItem(
    val userId: Int?,
    val assigned: List<Int>,
    val inProgress: List<String>,
    val completed: List<String>,
)

// domain/model/TaskCounters.kt
data class TaskCounters(
    val count: Int,
    val history: List<String>,
)
```

В `data/mapper/ToDomainMapper.kt` добавить `internal fun TaskDetailsDto.toDomain(): TaskDetails` и приватные мапперы для `TaskHistoryItemDto`, `TaskReopenDto`, `TaskReworkDto`, `TaskRejectDto`. Значения — из Global Constraints; `statuses` берётся через существующий `StatusesDto?.toDomain()`, `id` — `?: error("Не указан ID задачи")`.

- [ ] **Step 4: Убедиться, что тесты проходят**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.mapper.TaskDetailsMapperTest"`
Expected: PASS (4 теста).

- [ ] **Step 5: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data/dto features/tasks/impl/src/commonMain/kotlin/domain/model features/tasks/impl/src/commonMain/kotlin/data/mapper/ToDomainMapper.kt features/tasks/impl/src/commonTest/kotlin/data/mapper/TaskDetailsMapperTest.kt
git commit -m "Модель деталей задачи" -m "- Добавлены DTO и модель подробной информации о задаче.
- Добавлен маппер деталей в доменную модель.
- Добавлены тесты маппирования деталей."
```

---

### Task 2: Метод загрузки деталей в репозитории

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepository.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt`
- Modify: `features/tasks/impl/build.gradle.kts`
- Test: `features/tasks/impl/src/commonTest/kotlin/data/repository/TaskDetailsRepositoryTest.kt`

**Interfaces:**
- Consumes: `TaskDetailsDto.toDomain(): TaskDetails` (Task 1), `KtorClient.baseInstance(): HttpClient`, `safeNetworkCall`.
- Produces: `TasksRepository.loadTaskDetails(taskId: Int): NetworkResult<TaskDetails>`.

- [ ] **Step 1: Добавить тестовую зависимость**

В `commonTest.dependencies` файла `features/tasks/impl/build.gradle.kts` добавить `implementation(libs.ktor.client.mock)` (`kotlin-test` уже приходит через `libs.bundles.composeUiTest`).

- [ ] **Step 2: Написать падающие тесты репозитория**

Создать `features/tasks/impl/src/commonTest/kotlin/data/repository/TaskDetailsRepositoryTest.kt`:

```kotlin
package data.repository

import AppException
import DownloadStatus
import KtorClient
import NetworkResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskDetailsRepositoryTest {

    private class FakeKtorClient(engine: MockEngine) : KtorClient {
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

        override fun baseInstance(): HttpClient = client

        override suspend fun downloadFileWithProgress(
            url: String,
            destinationFilePath: String,
        ): Flow<DownloadStatus> = error("Не используется в тестах")
    }

    @Test
    fun `requests task details by id in path`() = runBlocking {
        val engine = MockEngine { respond(DETAILS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        repository.loadTaskDetails(6936)

        assertEquals(
            "https://helpdesk.lpmti.ru/help-desk/v3/tasks/6936",
            engine.requests.single().url.toString(),
            "Неверный адрес запроса деталей: ${engine.requests.single().url}",
        )
    }

    @Test
    fun `maps successful detail response into domain model`() = runBlocking {
        val engine = MockEngine { respond(DETAILS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(6936)

        check(result is NetworkResult.Success) { "Ожидался успешный ответ для id=6936: $result" }
        assertEquals(6936, result.data.id, "Неверный ID в ответе для id=6936: $result")
        assertEquals(18, result.data.serviceId, "Неверный service_id в ответе для id=6936: $result")
        assertEquals(1, result.data.history.size, "Неверная история в ответе для id=6936: $result")
    }

    @Test
    fun `returns server error for unknown task`() = runBlocking {
        val engine = MockEngine {
            respond("""{"message":"unknown_task"}""", HttpStatusCode.BadRequest, JSON_HEADERS)
        }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(9999)

        check(result is NetworkResult.Error) { "Ожидалась ошибка для id=9999: $result" }
        check(result.exception is AppException.Network.ServerError) {
            "Неверный тип ошибки для id=9999: ${result.exception}"
        }
        assertEquals(
            400,
            result.exception.code,
            "Неверный код ошибки для id=9999: ${result.exception}",
        )
    }

    private companion object {
        val JSON_HEADERS = headersOf("Content-Type" to listOf("application/json"))

        val DETAILS_JSON = """
            {
              "id": 6936,
              "title": "\"Дизайн парк\"",
              "description": "1 корп, 2 эт, в коридоре, возле офиса № 203, моргает лампа, необходимо заменить, с собой взять лестницу.",
              "date_create": "30.11.2026 11:11:33",
              "date_close": null,
              "service_id": 18,
              "initiator": "Александра",
              "contacts": ["8-953-356-03-97"],
              "building": 221,
              "floor": "2",
              "room": null,
              "status": "ACCEPTED",
              "commercial": false,
              "category": "CURRENT",
              "statuses": {
                "assigned_users": [],
                "in_progress_users": [39],
                "completed_users": []
              },
              "history": [
                {
                  "user_id": 39,
                  "assigned": [],
                  "in_progress": ["2026-11-30 11:40:15"],
                  "completed": []
                }
              ],
              "reopen": { "reopen_count": null, "reopen_history": [] },
              "rework": { "rework_count": null, "rework_history": [] },
              "reject": { "reject_count": null, "reject_history": [] }
            }
        """.trimIndent()
    }
}
```

- [ ] **Step 3: Убедиться, что тесты падают**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.repository.TaskDetailsRepositoryTest"`
Expected: FAIL — `loadTaskDetails` отсутствует в `TasksRepository`/`TasksRepositoryImpl`.

- [ ] **Step 4: Добавить метод в контракт**

В `data/repository/TasksRepository.kt` рядом с `loadPage` добавить:

```kotlin
suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails>
```

KDoc: «Загрузка подробной информации о задаче по её идентификатору. @throws NoTransformationFoundException ... @throws DoubleReceiveException ...» — по образцу `loadPage`. Импорт `domain.model.TaskDetails`.

- [ ] **Step 5: Реализовать метод в `TasksRepositoryImpl`**

Сигнатура:

```kotlin
override suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails>
```

Внутри — `safeNetworkCall { httpClient.get { ... }.body<TaskDetailsDto>().toDomain() }`; `method = HttpMethod.Get`, `protocol = URLProtocol.HTTPS`, `host = "helpdesk.lpmti.ru"`, `path("help-desk", "v3", "tasks", taskId.toString())` — как в `loadPage`. Импорты `data.dto.TaskDetailsDto` и `domain.model.TaskDetails`. Существующий `loadPage` не трогать.

- [ ] **Step 6: Убедиться, что тесты проходят**

Run: `./gradlew :features:tasks:impl:jvmTest --tests "data.repository.TaskDetailsRepositoryTest"`
Expected: PASS (3 теста).

- [ ] **Step 7: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data/repository features/tasks/impl/build.gradle.kts features/tasks/impl/src/commonTest/kotlin/data/repository/TaskDetailsRepositoryTest.kt
git commit -m "Метод деталей в репозитории" -m "- Добавлен метод загрузки деталей задачи в контракт репозитория.
- Реализован запрос деталей через safeNetworkCall.
- Добавлены тесты адреса, ответа и ошибки."
```

---

### Task 3: Финальные проверки и бейдж покрытия

**Files:**
- Modify: `coverage-badge.svg` (генерируется)

**Interfaces:**
- Consumes: изменения Task 1 и Task 2.

- [ ] **Step 1: Прогнать все тесты и проверки**

Run: `./gradlew allTests`
Expected: PASS, без падений на js/jvm.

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
git commit -m "Обновить бейдж покрытия" -m "- Обновлён бейдж покрытия после добавления загрузки деталей задачи."
```
