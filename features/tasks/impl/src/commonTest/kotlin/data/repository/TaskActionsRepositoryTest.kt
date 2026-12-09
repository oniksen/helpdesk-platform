package data.repository

import AppException
import DownloadStatus
import KtorClient
import NetworkResult
import domain.model.TaskActionRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TaskActionsRepositoryTest {

    private class FakeKtorClient(
        engine: MockEngine,
        withRetry: Boolean = false,
    ) : KtorClient {
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            if (withRetry) {
                install(HttpRequestRetry) {
                    retryOnServerErrors(maxRetries = 5)
                    retryOnException(maxRetries = 5, retryOnTimeout = true)
                    exponentialDelay()
                }
            }
        }

        override fun baseInstance(): HttpClient = client

        override suspend fun downloadFileWithProgress(
            url: String,
            destinationFilePath: String,
        ): Flow<DownloadStatus> = error("Не используется в тестах")
    }

    @Test
    fun `sends matching request for every action`() = runTest {
        CASES.forEach { case ->
            val engine = MockEngine { respond("", HttpStatusCode.OK, JSON_HEADERS) }
            val repository = TaskActionsRepositoryImpl(FakeKtorClient(engine))

            val result = repository.execute(TASK_ID, INITIATOR_ID, case.request)

            check(result is NetworkResult.Success<*>) { "Ожидался успешный ответ для ${case.request}: $result" }
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Patch, request.method, "Неверный метод для ${case.request}: ${request.method}")
            assertEquals(
                "https://helpdesk.lpmti.ru/help-desk/v3/tasks/$TASK_ID/${case.path}",
                request.url.toString(),
                "Неверный адрес для ${case.request}: ${request.url}",
            )
            val body = Json.parseToJsonElement((request.body as TextContent).text)
            assertEquals(
                case.expectedBody,
                body.toString(),
                "Неверное тело для ${case.request}: $body",
            )
        }
    }

    @Test
    fun `maps bad request message into action failed`() = runTest {
        val engine = MockEngine {
            respond("""{"message":"unknown_task"}""", HttpStatusCode.BadRequest, JSON_HEADERS)
        }
        val repository = TaskActionsRepositoryImpl(FakeKtorClient(engine))

        val result = repository.execute(TASK_ID, INITIATOR_ID, TaskActionRequest.SubmitForCheck)

        check(result is NetworkResult.Error) { "Ожидалась ошибка для unknown_task: $result" }
        val exception = result.exception
        check(exception is AppException.TasksException.ActionFailed) {
            "Неверный тип ошибки для unknown_task: $exception"
        }
        assertEquals("unknown_task", exception.code, "Неверный код ошибки: $exception")
    }

    @Test
    fun `does not retry action request on server error`() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            respond("", HttpStatusCode.InternalServerError, JSON_HEADERS)
        }
        val repository = TaskActionsRepositoryImpl(FakeKtorClient(engine, withRetry = true))

        repository.execute(TASK_ID, INITIATOR_ID, TaskActionRequest.SubmitForCheck)

        assertEquals(1, calls, "Мутирующий запрос не должен повторяться после ошибки сервера")
    }

    @Test
    fun `returns server error for internal failure`() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.InternalServerError, JSON_HEADERS) }
        val repository = TaskActionsRepositoryImpl(FakeKtorClient(engine))

        val result = repository.execute(TASK_ID, INITIATOR_ID, TaskActionRequest.SubmitForCheck)

        check(result is NetworkResult.Error) { "Ожидалась ошибка сервера: $result" }
        val exception = result.exception
        check(exception is AppException.Network.ServerError) {
            "Неверный тип ошибки сервера: $exception"
        }
        assertEquals(500, exception.code, "Неверный код ошибки сервера: $exception")
    }

    private data class Case(
        val request: TaskActionRequest,
        val path: String,
        val expectedBody: String,
    )

    private companion object {
        const val TASK_ID = 6936
        const val INITIATOR_ID = 42

        val JSON_HEADERS = headersOf("Content-Type" to listOf("application/json"))

        val CASES = listOf(
            Case(TaskActionRequest.Close("Готово"), "close", """{"closed_by":42,"comment":"Готово"}"""),
            Case(
                TaskActionRequest.SubmitForCheck,
                "status",
                """{"status_code":"REQUIRE_CHECK","initiator_id":42}""",
            ),
            Case(
                TaskActionRequest.Reject("некорректно"),
                "reject",
                """{"initiator_id":42,"reject_reason":"некорректно"}""",
            ),
            Case(TaskActionRequest.Rework(null), "rework", """{"initiator_id":42}"""),
            Case(
                TaskActionRequest.Escalate(serviceId = 18),
                "escalation",
                """{"service_id":18,"escalated_by":42}""",
            ),
            Case(
                TaskActionRequest.Commercialize(true),
                "commercial-status",
                """{"initiator_id":42,"commercial":"Y"}""",
            ),
            Case(
                TaskActionRequest.Commercialize(false),
                "commercial-status",
                """{"initiator_id":42,"commercial":"N"}""",
            ),
            Case(
                TaskActionRequest.AssignEmployees(
                    assignedUsers = listOf(1),
                    inProgressUsers = listOf(2),
                    completedUsers = listOf(3),
                ),
                "employee_statuses",
                """{"initiator_id":42,"statuses":{"assigned_users":[1],"in_progress_users":[2],"completed_users":[3]}}""",
            ),
            Case(
                TaskActionRequest.Reopen("нашли ошибку"),
                "reopen",
                """{"initiator_id":42,"reopen_reason":"нашли ошибку"}""",
            ),
        )
    }
}
