package data.repository

import AppException
import KtorClient
import NetworkResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class UsersRepositoryTest {
    private class FakeKtorClient(engine: MockEngine) : KtorClient {
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        override fun baseInstance(): HttpClient = client
        override suspend fun downloadFileWithProgress(url: String, destinationFilePath: String) = error("not used")
    }

    private companion object {
        val JSON_HEADERS = headersOf("Content-Type" to listOf("application/json"))
        private const val USERS_JSON =
            """[{"id":11,"name":"Константин","surname":"Кузьмин","patronymic":"Андреевич","services":[11,12],"buildings":[],"access_level":"EMPLOYEE","groups":[3,4]}]"""
    }

    @Test
    fun `requests users by task service id`() = runTest {
        val engine = MockEngine { respond(USERS_JSON, headers = JSON_HEADERS) }
        val repo = UsersRepositoryImpl(FakeKtorClient(engine))
        repo.loadUsersByService(18)
        assertEquals("https://helpdesk.lpmti.ru/help-desk/v3/users/service/18", engine.requestHistory.single().url.toString())
    }

    @Test
    fun `maps users response into domain models`() = runTest {
        val engine = MockEngine { respond(USERS_JSON, headers = JSON_HEADERS) }
        val repo = UsersRepositoryImpl(FakeKtorClient(engine))
        val result = repo.loadUsersByService(18)
        assertTrue(result is NetworkResult.Success<*>)
        val data = (result as NetworkResult.Success<*>).data as List<*>
        assertEquals(1, data.size)
        val user = data[0] as domain.model.ServiceUser
        assertEquals("Константин", user.name)
    }

    @Test
    fun `returns server error for unknown service`() = runTest {
        val engine = MockEngine { respond("""{"message":"bad"}""", HttpStatusCode.BadRequest, JSON_HEADERS) }
        val repo = UsersRepositoryImpl(FakeKtorClient(engine))
        val result = repo.loadUsersByService(18)
        assertTrue(result is NetworkResult.Error)
        val ex = (result as NetworkResult.Error).exception
        assertTrue(ex is AppException.Network.ServerError)
        assertEquals(400, (ex as AppException.Network.ServerError).code)
    }

    @Test
    fun `reuses cached users for the same service`() = runTest {
        val engine = MockEngine { respond(USERS_JSON, headers = JSON_HEADERS) }
        val repo = UsersRepositoryImpl(FakeKtorClient(engine))
        repo.loadUsersByService(18)
        repo.loadUsersByService(18)
        assertEquals(1, engine.requestHistory.size)
    }

    @Test
    fun `does not cache failed response`() = runTest {
        var fail = true
        val engine = MockEngine {
            if (fail) respond("""{"message":"bad"}""", HttpStatusCode.BadRequest, JSON_HEADERS)
            else respond(USERS_JSON, headers = JSON_HEADERS)
        }
        val repo = UsersRepositoryImpl(FakeKtorClient(engine))
        val first = repo.loadUsersByService(18)
        assertTrue(first is NetworkResult.Error)
        fail = false
        val second = repo.loadUsersByService(18)
        assertTrue(second is NetworkResult.Success<*>)
        assertEquals(2, engine.requestHistory.size)
    }
}
