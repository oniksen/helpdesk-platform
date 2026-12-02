package data.repository

import AppException
import DownloadStatus
import KtorClient
import NetworkResult
import domain.model.Filters
import domain.model.Order
import domain.model.Sort
import domain.model.SortParam
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertIs

internal class TasksPageRepositoryTest {

    private class FakeKtorClient(engine: MockEngine) : KtorClient {
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json {ignoreUnknownKeys = true })
            }
        }

        override fun baseInstance(): HttpClient = client

        override suspend fun downloadFileWithProgress(
            url: String,
            destinationFilePath: String,
        ): Flow<DownloadStatus> = error("Не используется в тестах")
    }

    @Test
    fun `maps bad request body into tasks exception`() = runTest {
        val engine = MockEngine {
            respond("""{"message":"incorrect_prop"}""", HttpStatusCode.BadRequest, JSON_HEADERS)
        }

        val repository = TasksRepositoryImpl(client = FakeKtorClient(engine))

        val result = repository.loadPage(
            page = 1,
            pageSize = 10,
            filters = Filters(buildings = listOf(5)),
            sort = Sort(param = SortParam.DateLastChanged, order = Order.ASC)
        )

        check(result is NetworkResult.Error) { "Ожидалась ошибка для 400: $result" }
        assertIs<AppException.TasksException.ListIncorrectPaginationProp>(
            value = result.exception,
            message = "Неверный тип ошибки для 400: ${result.exception}",
        )
    }

    @Test
    fun `returns server error for non bad request status`() = runTest {
        val engine = MockEngine {
            respond(content = "", status = HttpStatusCode.InternalServerError)
        }

        val repository = TasksRepositoryImpl(client = FakeKtorClient(engine))

        val result = repository.loadPage(
            page = 1,
            pageSize = 10,
            filters = Filters(buildings = listOf(5)),
            sort = Sort(param = SortParam.DateLastChanged, order = Order.ASC)
        )

        check(result is NetworkResult.Error) { "Ожидалась ошибка для 500: $result" }

        assertIs<AppException.Network.ServerError>(
            value = result.exception,
            message = "Неверный тип ошибки для 500: ${result.exception}",
        )
    }

    @Test
    fun `maps bad request without body into list incorrect prop`() = runTest {
        val engine = MockEngine {
            respond(content = "", status = HttpStatusCode.BadRequest)
        }

        val repository = TasksRepositoryImpl(client = FakeKtorClient(engine))

        val result = repository.loadPage(
            page = 1,
            pageSize = 10,
            filters = Filters(buildings = listOf(5)),
            sort = Sort(param = SortParam.DateLastChanged, order = Order.ASC),
        )

        check(result is NetworkResult.Error) { "Ожидалась ошибка для 400 без тела: $result" }
        assertIs<AppException.TasksException.ListIncorrectProp>(
            value = result.exception,
            message = "Неверный тип ошибки для 400 без тела: ${result.exception}",
        )
    }

    @Test
    fun `maps unauthorized forbidden and not found into server errors`() = runTest {
        listOf(
            HttpStatusCode.Unauthorized,
            HttpStatusCode.Forbidden,
            HttpStatusCode.NotFound,
        ).forEach { status ->
            val engine = MockEngine {
                respond(content = "", status = status)
            }
            val repository = TasksRepositoryImpl(client = FakeKtorClient(engine))

            val result = repository.loadPage(
                page = 1,
                pageSize = 10,
                filters = Filters(buildings = listOf(5)),
                sort = Sort(param = SortParam.DateLastChanged, order = Order.ASC),
            )

            check(result is NetworkResult.Error) { "Ожидалась ошибка для $status: $result" }
            assertIs<AppException.Network.ServerError>(
                value = result.exception,
                message = "Неверный тип ошибки для $status: ${result.exception}",
            )
        }
    }

    private companion object {
        val JSON_HEADERS = headersOf("Content-Type" to listOf("application/json"))
    }
}
