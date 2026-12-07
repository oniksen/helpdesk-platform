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
import kotlinx.coroutines.test.runTest
import domain.model.TaskDetails
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TaskDetailsRepositoryTest {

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
    fun `requests task details by id in path`() = runTest {
        val engine = MockEngine { respond(DETAILS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        repository.loadTaskDetails(6936)

        assertEquals(
            "https://helpdesk.lpmti.ru/help-desk/v3/tasks/6936",
            engine.requestHistory.single().url.toString(),
            "Неверный адрес запроса деталей: ${engine.requestHistory.single().url}",
        )
    }

    @Test
    fun `maps successful detail response into domain model`() = runTest {
        val engine = MockEngine { respond(DETAILS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(6936)

        check(result is NetworkResult.Success<*>) { "Ожидался успешный ответ для id=6936: $result" }
        val data = result.data as TaskDetails
        assertEquals(6936, data.id, "Неверный ID в ответе для id=6936: $result")
        assertEquals(18, data.serviceId, "Неверный service_id в ответе для id=6936: $result")
        assertEquals(1, data.history.size, "Неверная история в ответе для id=6936: $result")
    }

    @Test
    fun `parses timestamp strings in assigned history field`() = runTest {
        val engine = MockEngine { respond(ASSIGNED_TIMESTAMPS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(6986)

        check(result is NetworkResult.Success<*>) { "Ожидался успешный ответ с assigned-метками: $result" }
        val data = result.data as domain.model.TaskDetails
        assertEquals(
            listOf("2026-12-07 08:42:06"),
            data.history.single().assigned,
            "Метки assigned должны разбираться как строки: $result",
        )
        assertEquals(10, data.statuses.completedUsersDto.single(), "Неверный пользователь в статусе: $result")
    }

    @Test
    fun `parses rework history objects`() = runTest {
        val engine = MockEngine { respond(REWORK_OBJECTS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(6902)

        check(result is NetworkResult.Success<*>) { "Ожидался успешный ответ с объектами rework: $result" }
        val data = result.data as domain.model.TaskDetails
        assertEquals(1, data.rework.count, "Неверный счётчик доработок: $result")
        assertEquals(
            listOf("03.12.2026 16:31:35"),
            data.rework.history,
            "Метка доработки должна попадать в историю: $result",
        )
    }

    @Test
    fun `parses fully populated detail response`() = runTest {
        val engine = MockEngine { respond(FULL_DETAILS_JSON, headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(879)

        check(result is NetworkResult.Success<*>) { "Ожидался успешный ответ для id=879: $result" }
        val data = result.data as domain.model.TaskDetails
        assertEquals(3, data.reopen.count, "Неверный счётчик повторных открытий: $result")
        assertEquals(3, data.reopen.history.size, "Не разобрана история повторных открытий: $result")
        assertEquals(4, data.reject.count, "Неверный счётчик отклонений: $result")
        assertEquals(4, data.reject.history.size, "Не разобрана история отклонений: $result")
        assertEquals(3, data.history.size, "Неверная история назначений: $result")
    }

    @Test
    fun `returns server error for unknown task`() = runTest {
        val engine = MockEngine {
            respond("""{"message":"unknown_task"}""", HttpStatusCode.BadRequest, JSON_HEADERS)
        }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(9999)

        check(result is NetworkResult.Error) { "Ожидалась ошибка для id=9999: $result" }
        val exception = result.exception
        check(exception is AppException.Network.ServerError) {
            "Неверный тип ошибки для id=9999: $exception"
        }
        assertEquals(
            400,
            exception.code,
            "Неверный код ошибки для id=9999: $exception",
        )
    }

    @Test
    fun `returns mapping error for detail response without id`() = runTest {
        val engine = MockEngine { respond("""{"title":"Без ID"}""", headers = JSON_HEADERS) }
        val repository = TasksRepositoryImpl(FakeKtorClient(engine))

        val result = repository.loadTaskDetails(9999)

        check(result is NetworkResult.Error) { "Ожидалась ошибка для ответа без id: $result" }
        val exception = result.exception
        check(exception is AppException.ValidationError.MappingFailed) {
            "Неверный тип ошибки для ответа без id: $exception"
        }
        assertEquals("TaskDetailsDto.id", exception.field, "Неверное поле ошибки: $exception")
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

        val ASSIGNED_TIMESTAMPS_JSON = """
            {
              "id": 6986,
              "title": "ОАО \"Ленполиграфмаш\"",
              "description": "28 корп. 2 эт. ПЭО",
              "date_create": "07.12.2026 08:41:50",
              "date_close": "07.12.2026 08:42:47",
              "service_id": 11,
              "initiator": "Сеничева Светлана",
              "contacts": ["234-85-50"],
              "building": 244,
              "floor": "2",
              "room": null,
              "status": "CLOSED",
              "commercial": false,
              "category": "CURRENT",
              "statuses": {
                "assigned_users": [],
                "in_progress_users": [],
                "completed_users": [10]
              },
              "history": [
                {
                  "user_id": 10,
                  "assigned": ["2026-12-07 08:42:06"],
                  "in_progress": ["2026-12-07 08:42:06"],
                  "completed": ["2026-12-07 08:42:24"]
                }
              ],
              "reopen": { "reopen_count": null, "reopen_history": [] },
              "rework": { "rework_count": null, "rework_history": [] },
              "reject": { "reject_count": null, "reject_history": [] }
            }
        """.trimIndent()

        val REWORK_OBJECTS_JSON = """
            {
              "id": 6902,
              "title": "ООО \"Холдинг Ленполиграфмаш\"",
              "description": "Установить сушилки для рук",
              "date_create": "25.11.2026 13:25:17",
              "date_close": null,
              "service_id": 18,
              "initiator": "Елагина Алина",
              "contacts": ["234-85-95"],
              "building": 215,
              "floor": null,
              "room": null,
              "status": "REWORKED",
              "commercial": false,
              "category": "PLANNED",
              "statuses": {
                "assigned_users": [],
                "in_progress_users": [],
                "completed_users": []
              },
              "history": [],
              "reopen": { "reopen_count": null, "reopen_history": [] },
              "rework": {
                "rework_count": 1,
                "rework_history": [
                  {
                    "rework_id": 1,
                    "reason": "Заявка переведена в статус \"Плановая\"",
                    "rework_date_time": "03.12.2026 16:31:35"
                  }
                ]
              },
              "reject": { "reject_count": null, "reject_history": [] }
            }
        """.trimIndent()

        val FULL_DETAILS_JSON = """
            {
              "id": 879,
              "title": "ООО 'ОРГТЕСТ'",
              "description": "Проблема в модуле отчётов",
              "date_create": "15.04.2025 14:54:08",
              "date_close": null,
              "service_id": 10,
              "initiator": "2",
              "contacts": ["+8(800) 555 35 35", "test@gmail.com"],
              "building": 223,
              "floor": "3",
              "room": "555",
              "status": "REJECTED",
              "commercial": true,
              "statuses": {
                "assigned_users": [1],
                "in_progress_users": [2],
                "completed_users": [3]
              },
              "history": [
                { "user_id": 1, "assigned": ["2025-04-28 13:00:59"], "in_progress": [], "completed": [] },
                { "user_id": 2, "assigned": ["2025-04-28 13:02:45"], "in_progress": [], "completed": [] },
                { "user_id": 3, "assigned": ["2025-04-28 13:10:07"], "in_progress": [], "completed": [] }
              ],
              "reopen": {
                "reopen_count": 3,
                "reopen_history": [
                  { "reopen_id": 1, "reason": "Test reopen reason", "reopen_date_time": "24.04.2025 20:14:04" },
                  { "reopen_id": 2, "reason": "Test reopen reason", "reopen_date_time": "25.04.2025 10:24:59" },
                  { "reopen_id": 3, "reason": "Test reopen reason", "reopen_date_time": "25.04.2025 14:59:22" }
                ]
              },
              "rework": {
                "rework_count": 5,
                "rework_history": [
                  { "rework_id": 1, "reason": "Не указана", "rework_date_time": "21.05.2025 12:08:10" }
                ]
              },
              "reject": {
                "reject_count": 4,
                "reject_history": [
                  { "reject_id": 1, "reason": "Consequatur debitis", "reject_date_time": "22.05.2025 11:16:32" },
                  { "reject_id": 2, "reason": "Natus laboriosam", "reject_date_time": "22.05.2025 11:16:49" },
                  { "reject_id": 3, "reason": "Не указана", "reject_date_time": "22.05.2025 11:19:10" },
                  { "reject_id": 4, "reason": "Fuga et sit", "reject_date_time": "22.05.2025 11:33:09" }
                ]
              }
            }
        """.trimIndent()
    }
}
