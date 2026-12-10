package domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class NoOpAppUpdateServiceTest {

    @Test
    fun `no-op update service keeps hidden state`() {
        val service = NoOpAppUpdateService()

        assertEquals(AppUpdateStatus.Hidden, service.state.value, "Начальное состояние должно быть скрытым")
    }

    @Test
    fun `no-op update service ignores authorization`() = runTest {
        val service = NoOpAppUpdateService()

        val outcome = service.onAuthorized("user@example.com")

        assertIs<UpdateCheckOutcome.Continue>(outcome, "No-op сервис должен продолжать вход")
        assertEquals(AppUpdateStatus.Hidden, service.state.value, "Авторизация не должна менять состояние")
    }

    @Test
    fun `no-op update service keeps provided channel`() {
        val service = NoOpAppUpdateService(initialChannel = "dev.canary")

        assertEquals("dev.canary", service.channel.value, "Сервис должен сохранить переданный канал")
    }
}
