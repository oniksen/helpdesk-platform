package domain

import AppException
import domain.model.ChannelAccessSnapshot
import domain.model.CheckUpdateState
import domain.model.CurrentStageState
import domain.model.UnavailableReason
import domain.model.UpdateChannel
import domain.model.UpdateState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import normalizeFromTechnical
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateServiceJvmTest {

    @Test
    fun `passes the authorized email to the channel check`() = runTest {
        val manager = FakeManager()
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        service.onAuthorized("user@example.com")

        assertEquals("user@example.com", manager.email, "Email должен передаваться в проверку")
        assertEquals(1, manager.checkCalls, "Проверка должна запускаться один раз")
    }

    @Test
    fun `starts installation when a newer version is available`() = runTest {
        val manager = FakeManager(checkState = availableState())
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        val outcome = service.onAuthorized(null)
        runCurrent()

        assertIs<UpdateCheckOutcome.Continue>(outcome, "Вход должен продолжаться")
        assertEquals(1, manager.startCalls, "Установка должна запускаться при наличии обновления")
        val status = assertIs<AppUpdateStatus.InProgress>(service.state.value)
        assertEquals(AppUpdatePhase.DOWNLOADING, status.phase, "Должен быть показан этап загрузки")
        assertEquals("1.5.0-Alpha.0", status.version, "Версия должна прийти из обновления")
    }

    @Test
    fun `hides the card when the installed version is current`() = runTest {
        val manager = FakeManager(checkState = CheckUpdateState.IsUpToDate)
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        val outcome = service.onAuthorized(null)

        assertIs<UpdateCheckOutcome.Continue>(outcome)
        assertEquals(AppUpdateStatus.Hidden, service.state.value, "Карточка должна быть скрыта")
        assertEquals(0, manager.startCalls, "Установка не должна запускаться")
    }

    @Test
    fun `returns no version available when no channel has a published build`() = runTest {
        val manager = FakeManager(
            checkState = CheckUpdateState.Unavailable(UnavailableReason.NO_PUBLISHED_BUILD),
        )
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        val outcome = service.onAuthorized(null)

        assertIs<UpdateCheckOutcome.NoVersionAvailable>(outcome, "Нужно разлогинить пользователя")
        assertEquals(AppUpdateStatus.Hidden, service.state.value, "Карточка должна быть скрыта")
        assertEquals(0, manager.startCalls, "Установка не должна запускаться")
    }

    @Test
    fun `allows login on unsupported platform`() = runTest {
        val manager = FakeManager(
            checkState = CheckUpdateState.Unavailable(UnavailableReason.UNSUPPORTED_PLATFORM),
        )
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        val outcome = service.onAuthorized(null)

        assertIs<UpdateCheckOutcome.Continue>(outcome, "Вход должен быть разрешён")
        assertEquals(AppUpdateStatus.Hidden, service.state.value, "Карточка должна быть скрыта")
    }

    @Test
    fun `shows sanitized check error details in failed status`() = runTest {
        val error = AppException.UpdateError.CheckFailed(
            message = "Ошибка для user@example.com token=secret123",
            cause = IllegalStateException("Bearer abcdef1234567890"),
        )
        val manager = FakeManager(checkState = CheckUpdateState.Error(error))
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        val outcome = service.onAuthorized(null)

        assertIs<UpdateCheckOutcome.Continue>(outcome)
        val status = assertIs<AppUpdateStatus.Failed>(service.state.value)
        assertEquals(AppUpdatePhase.CHECKING, status.phase)
        val details = requireNotNull(status.details)
        assertEquals(false, "user@example.com" in details, "Email не должен попадать в текст ошибки")
        assertEquals(false, "secret123" in details, "Токен не должен попадать в текст ошибки")
        assertEquals(false, "abcdef1234567890" in details, "Bearer-токен не должен попадать в текст")
    }

    @Test
    fun `maps every installation stage to a user facing phase`() {
        val cases = listOf(
            UpdateState.Loading(CurrentStageState.Idle) to AppUpdatePhase.DOWNLOADING,
            UpdateState.Verification(CurrentStageState.Idle) to AppUpdatePhase.VERIFYING,
            UpdateState.IntegrityChecking(CurrentStageState.Idle) to AppUpdatePhase.VERIFYING,
            UpdateState.Unpacking(CurrentStageState.Idle) to AppUpdatePhase.UNPACKING,
            UpdateState.Installation(CurrentStageState.Idle) to AppUpdatePhase.INSTALLING,
            UpdateState.CleaningTemporaryFiles(CurrentStageState.Idle) to AppUpdatePhase.CLEANING,
            UpdateState.Restarting(3) to AppUpdatePhase.RESTARTING,
        )

        cases.forEach { (state, expectedPhase) ->
            val status = mapUpdateState(state, VERSION)
            val actualPhase = (status as? AppUpdateStatus.InProgress)?.phase
            assertEquals(expectedPhase, actualPhase, "Неверный этап для $state")
        }
    }

    @Test
    fun `maps a stage error to a failed status`() {
        val status = mapUpdateState(
            UpdateState.Loading(CurrentStageState.Error("Нет доступа к user@example.com")),
            VERSION,
        )

        val failed = assertIs<AppUpdateStatus.Failed>(status)
        assertEquals(AppUpdatePhase.DOWNLOADING, failed.phase)
        assertEquals(false, "user@example.com" in requireNotNull(failed.details))
    }

    @Test
    fun `keeps stage progress in the in progress status`() {
        val status = mapUpdateState(
            UpdateState.Loading(CurrentStageState.Progress(42f)),
            VERSION,
        )

        val inProgress = assertIs<AppUpdateStatus.InProgress>(status)
        assertEquals(42f, inProgress.progress, "Процент этапа должен сохраняться")
    }

    @Test
    fun `keeps restart countdown in the restarting phase`() {
        val status = mapUpdateState(UpdateState.Restarting(7), VERSION)

        val inProgress = assertIs<AppUpdateStatus.InProgress>(status)
        assertEquals(7, inProgress.secondsToRestart, "Отсчёт до перезапуска должен сохраняться")
        assertNull(inProgress.progress, "Для перезапуска процент не определён")
    }

    @Test
    fun `exposes the effective channel from channel access snapshot`() = runTest {
        val manager = FakeManager(
            channelState = ChannelAccessSnapshot(current = UpdateChannel.DEV_RC),
        )
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        service.onAuthorized(null)
        runCurrent()

        assertEquals("dev.rc", service.channel.value, "Канал должен браться из снимка доступа")
    }

    @Test
    fun `ignores repeated authorization calls`() = runTest {
        val manager = FakeManager()
        val service = AppUpdateServiceJvm(manager, backgroundScope)

        service.onAuthorized("first@example.com")
        val outcome = service.onAuthorized("second@example.com")

        assertIs<UpdateCheckOutcome.Continue>(outcome)
        assertEquals(1, manager.checkCalls, "Повторный вызов не должен запускать проверку")
        assertEquals("first@example.com", manager.email, "Email первого вызова должен остаться")
    }

    private fun availableState() = CheckUpdateState.Available(
        domain.model.AvailableUpdate(
            version = "1.5.1000".normalizeFromTechnical(),
            channel = UpdateChannel.DEV_CANARY,
            url = "https://example.invalid/update.zip",
            hash = "hash",
            size = 1,
        ),
    )

    private class FakeManager(
        checkState: CheckUpdateState = CheckUpdateState.IsUpToDate,
        channelState: ChannelAccessSnapshot = ChannelAccessSnapshot(),
    ) : AppUpdateManager {
        override val checkUpdateState: StateFlow<CheckUpdateState> = MutableStateFlow(checkState)
        override val updateState: StateFlow<UpdateState> = MutableStateFlow<UpdateState>(UpdateState.Idle)
        override val channelAccessState: StateFlow<ChannelAccessSnapshot> = MutableStateFlow(channelState)

        var email: String? = null
            private set
        var checkCalls: Int = 0
            private set
        var startCalls: Int = 0
            private set

        override suspend fun checkUpdate(email: String?) {
            this.email = email
            checkCalls += 1
        }

        override fun startUpdate() {
            startCalls += 1
            (updateState as MutableStateFlow).update { UpdateState.Loading(CurrentStageState.Progress(10f)) }
        }
    }

    private companion object {
        const val VERSION = "1.5.0-Alpha.1"
    }
}
