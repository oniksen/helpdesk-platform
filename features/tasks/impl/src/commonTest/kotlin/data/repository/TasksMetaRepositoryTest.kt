package data.repository

import AppException
import DownloadStatus
import KtorClient
import NetworkResult
import domain.model.TasksMeta
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class TasksMetaRepositoryTest {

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

    private fun metaBody(path: String): String = when (path) {
        "/help-desk/v3/tasks/meta/statuses" -> """{"ACCEPTED":"Принято в работу"}"""
        "/help-desk/v3/tasks/meta/categories" -> """{"CURRENT":{"id":4571,"name":"Текущая","default_label_color":"#FFA500"}}"""
        "/help-desk/v3/tasks/meta/buildings" -> """{"221":"1"}"""
        "/help-desk/v3/tasks/meta/services" -> """[{"id":18,"name":"Электрики","path":"http://example/img.png"}]"""
        else -> error("Неизвестный путь: $path")
    }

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

    private companion object {
        val JSON_HEADERS = headersOf("Content-Type" to listOf("application/json"))
    }
}
