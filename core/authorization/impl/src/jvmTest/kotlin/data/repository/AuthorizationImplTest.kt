package data.repository

import DownloadStatus
import KtorClient
import auth.AuthData
import data.storage.AuthStateStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.*
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import user.AccessLevel
import user.UserAccess
import user.UserData
import user.UserRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthorizationImplTest {

    private class MemoryStorage : AuthStateStorage {
        var saved: String? = null
        var clearCalls = 0

        override fun save(stateJson: String) {
            saved = stateJson
        }

        override fun load(): String? = saved

        override fun clear() {
            clearCalls++
            saved = null
        }
    }

    private class FakeKtorClient(engine: MockEngine) : KtorClient {
        var tokenProvider: () -> String? = { null }

        val client = HttpClient(engine) {
            install(Auth) {
                bearer {
                    loadTokens {
                        tokenProvider()?.let { BearerTokens(accessToken = it, refreshToken = null) }
                    }
                }
            }
            install(HttpRequestRetry) {
                retryOnServerErrors(maxRetries = RETRY_ATTEMPTS)
                retryOnException(maxRetries = RETRY_ATTEMPTS, retryOnTimeout = true)
                delayMillis { 0 }
            }
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

        override fun baseInstance(): HttpClient = client

        override suspend fun downloadFileWithProgress(
            url: String,
            destinationFilePath: String,
        ): Flow<DownloadStatus> = error("Не используется в тестах")
    }

    @Test
    fun `writes only token email and auto login flag`() = runBlocking {
        val storage = MemoryStorage()
        val authorizer = AuthorizationImpl(FakeKtorClient(userEngine()), storage)
        authorizer.saveAuthData(AuthData(token = "token-1", cookies = "session=1"))
        authorizer.saveUser(userData)
        authorizer.saveAutoLogin(true)

        authorizer.persistAuthState()

        val keys = Json.parseToJsonElement(storage.saved!!).jsonObject.keys
        assertEquals(
            setOf("autoLogin", "token", "userEmail"),
            keys,
            "В файл должны попадать только токен, email и флаг авто-входа: ${storage.saved}",
        )
    }

    @Test
    fun `restores user data by email from server`() = runBlocking {
        val engine = userEngine()
        val storage = MemoryStorage().apply {
            saved = """{"autoLogin":true,"token":"token-1","userEmail":"user@example.com"}"""
        }
        val client = FakeKtorClient(engine)
        val authorizer = AuthorizationImpl(client, storage)
        client.tokenProvider = { runCatching { authorizer.getToken() }.getOrNull() }

        assertTrue(authorizer.restoreAuthState(), "Восстановление должно быть успешным")
        assertEquals(42, authorizer.getUserData().id, "Данные пользователя должны прийти с сервера")
        assertEquals("user@example.com", authorizer.getUserData().email, "Email должен прийти с сервера")
        assertEquals("token-1", authorizer.getToken(), "Токен должен восстановиться из файла")
        assertTrue(authorizer.getAutoLogin(), "Флаг авто-входа должен восстановиться из файла")
        assertEquals(1, engine.requestHistory.size, "Данные должны запрашиваться одним запросом")
        assertTrue(
            engine.requestHistory.single().url.toString().contains("users?email="),
            "Запрос должен идти по email пользователя",
        )
        assertEquals(
            "Bearer token-1",
            engine.requestHistory.single().headers[HttpHeaders.Authorization],
            "Запрос данных пользователя должен уйти с токеном из файла",
        )
    }

    @Test
    fun `clears state when saved session is incomplete`() = runBlocking {
        val storage = MemoryStorage().apply {
            saved = """{"autoLogin":true,"token":"token-1"}"""
        }
        val authorizer = AuthorizationImpl(FakeKtorClient(userEngine()), storage)

        assertFalse(authorizer.restoreAuthState(), "Сессия без email не должна восстанавливаться")
        assertNull(storage.saved, "Повреждённое состояние должно удаляться из хранилища")
    }

    @Test
    fun `clears saved session once when server rejects restored token`() = runBlocking {
        val engine = MockEngine { respond("", HttpStatusCode.Unauthorized) }
        val storage = MemoryStorage().apply { saved = SAVED_STATE }
        val authorizer = AuthorizationImpl(FakeKtorClient(engine), storage)

        assertFalse(authorizer.restoreAuthState(), "Сессия с недействительным токеном не должна восстанавливаться")
        assertNull(storage.saved, "Неудачная сессия должна удаляться из хранилища")
        assertEquals(1, storage.clearCalls, "Хранилище должно очищаться один раз")
        assertEquals(1, engine.requestHistory.size, "Отказ авторизации не должен попадать в повторы")
    }

    @Test
    fun `clears saved session when server forbids restored token`() = runBlocking {
        val engine = MockEngine { respond("", HttpStatusCode.Forbidden) }
        val storage = MemoryStorage().apply { saved = SAVED_STATE }
        val authorizer = AuthorizationImpl(FakeKtorClient(engine), storage)

        assertFalse(authorizer.restoreAuthState(), "Сессия с запрещённым токеном не должна восстанавливаться")
        assertNull(storage.saved, "Неудачная сессия должна удаляться из хранилища")
        assertEquals(1, storage.clearCalls, "Хранилище должно очищаться один раз")
        assertEquals(1, engine.requestHistory.size, "Отказ авторизации не должен попадать в повторы")
    }

    @Test
    fun `keeps saved session when profile request fails with network error`() = runBlocking {
        var attempts = 0
        val engine = MockEngine {
            attempts++
            throw IOException("network")
        }
        val storage = MemoryStorage().apply { saved = SAVED_STATE }
        val authorizer = AuthorizationImpl(FakeKtorClient(engine), storage)

        assertFalse(authorizer.restoreAuthState(), "Без сети сессия не должна восстанавливаться")
        assertEquals(SAVED_STATE, storage.saved, "Сетевая ошибка не должна удалять сохранённую сессию")
        assertEquals(0, storage.clearCalls, "При сетевой ошибке хранилище не должно очищаться")
        assertEquals("token-1", authorizer.getToken(), "Токен должен оставаться в памяти")
        assertEquals(RETRY_ATTEMPTS + 1, attempts, "Запрос должен повториться настроенное число раз")
    }

    @Test
    fun `keeps saved session when profile request returns server error`() = runBlocking {
        var attempts = 0
        val engine = MockEngine {
            attempts++
            respond("", HttpStatusCode.InternalServerError)
        }
        val storage = MemoryStorage().apply { saved = SAVED_STATE }
        val authorizer = AuthorizationImpl(FakeKtorClient(engine), storage)

        assertFalse(authorizer.restoreAuthState(), "При ошибке сервера сессия не должна восстанавливаться")
        assertEquals(SAVED_STATE, storage.saved, "Ошибка сервера не должна удалять сохранённую сессию")
        assertEquals(0, storage.clearCalls, "При ошибке сервера хранилище не должно очищаться")
        assertEquals(RETRY_ATTEMPTS + 1, attempts, "Запрос должен повториться настроенное число раз")
    }

    @Test
    fun `propagates cancellation without clearing saved session`() = runBlocking {
        val engine = MockEngine {
            delay(5_000)
            respond("", HttpStatusCode.OK)
        }
        val storage = MemoryStorage().apply { saved = SAVED_STATE }
        val authorizer = AuthorizationImpl(FakeKtorClient(engine), storage)

        assertFailsWith<CancellationException> {
            withTimeout(100) { authorizer.restoreAuthState() }
        }
        assertEquals(SAVED_STATE, storage.saved, "Отмена восстановления не должна удалять сессию")
        assertEquals(0, storage.clearCalls, "При отмене хранилище не должно очищаться")
    }

    @Test
    fun `restores session after a network error`() = runBlocking {
        var failWithNetworkError = true
        val engine = MockEngine {
            if (failWithNetworkError) throw IOException("network")
            respond(
                content = USER_JSON,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val storage = MemoryStorage().apply { saved = SAVED_STATE }
        val authorizer = AuthorizationImpl(FakeKtorClient(engine), storage)

        assertFalse(authorizer.restoreAuthState(), "Первая попытка без сети должна завершиться неудачей")
        assertEquals(SAVED_STATE, storage.saved, "После сетевой ошибки сессия должна остаться на диске")

        failWithNetworkError = false

        assertTrue(authorizer.restoreAuthState(), "После восстановления сети сессия должна восстанавливаться")
        assertEquals(42, authorizer.getUserData().id, "Данные пользователя должны прийти с сервера")
    }

    @Test
    fun `clear removes saved session`() {
        val storage = MemoryStorage().apply { saved = """{"autoLogin":true,"token":"token-1"}""" }
        val authorizer = AuthorizationImpl(FakeKtorClient(userEngine()), storage)

        authorizer.clearAuthState()

        assertNull(storage.saved, "Сессия должна удаляться из хранилища")
    }

    private fun userEngine() = MockEngine {
        respond(
            content = USER_JSON,
            status = HttpStatusCode.OK,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
        )
    }

    private companion object {
        const val RETRY_ATTEMPTS = 5
        const val SAVED_STATE = """{"autoLogin":true,"token":"token-1","userEmail":"user@example.com"}"""
        const val USER_JSON = """{"message":{"id":"42","name":"Иван","email":"user@example.com"}}"""

        val userData = UserData(
            id = 42,
            name = "Иван",
            lastName = null,
            patronymic = null,
            email = "user@example.com",
            access = UserAccess(role = UserRole.EMPLOYEE, accessLevel = AccessLevel.EMPLOYEE),
            buildings = emptyList(),
            services = emptyList(),
        )
    }
}
