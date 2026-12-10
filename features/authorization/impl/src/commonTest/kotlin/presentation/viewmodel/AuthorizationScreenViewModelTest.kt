package presentation.viewmodel

import AppNavigator
import AuthResponse
import Authorization
import ErrorTextMapper
import auth.AuthData
import domain.AppUpdateService
import domain.UpdateCheckOutcome
import dev.mokkery.MockMode.autoUnit
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode.Companion.exactly
import dev.mokkery.verify.VerifyMode.Companion.not
import dev.mokkery.verifySuspend
import domain.intent.AuthorizationScreenIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import login.LoginCredentials
import login.LoginMode
import login.LoginStrategy
import navigation.TasksPageRoute
import user.AccessLevel
import user.UserAccess
import user.UserData
import user.UserRole
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Ключевой сценарий входа и восстановления сессии для JS и JVM.
 *
 * Граница теста — [AuthorizationScreenViewModel]: платформенные различия спрятаны
 * за mock-ами [LoginStrategy] и [Authorization], поэтому один общий тест доказывает
 * поведение формы на обоих таргетах.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AuthorizationScreenViewModelTest {

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `successful login saves session and opens tasks`(): TestResult = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val navigator = mock<AppNavigator>(autoUnit)
        val authorizer = mock<Authorization>(autoUnit) {
            every { getAutoLogin() } returns false
            everySuspend { fetchUserData(EMAIL) } returns userData
        }
        val loginStrategy = mock<LoginStrategy> {
            every { mode } returns LoginMode.Credentials
            everySuspend { authorize(credentials) } returns authResponse
        }
        val viewModel = createViewModel(navigator, authorizer, loginStrategy)

        assertEquals(null, viewModel.uiState.value.authResultMessage, "До входа сообщения быть не должно")

        viewModel.sendIntent(AuthorizationScreenIntent.Authorize(credentials, autoLogin = true))
        runCurrent()

        // До истечения задержки форма не должна показываться, а переход ещё не выполнен.
        advanceTimeBy(999)
        runCurrent()
        assertTrue(viewModel.uiState.value.inProgress, "Во время входа должен быть индикатор загрузки")
        verify(not) { navigator.navigateAndClearBackStack(any()) }

        advanceTimeBy(1)
        runCurrent()

        verifySuspend(exactly(1)) { loginStrategy.authorize(credentials) }
        verifySuspend(exactly(1)) { authorizer.fetchUserData(EMAIL) }
        verify { authorizer.saveAuthData(AuthData(token = BEARER_TOKEN, cookies = COOKIES)) }
        verify { authorizer.saveUser(userData) }
        verify { authorizer.saveAutoLogin(true) }
        verify { authorizer.persistAuthState() }
        verify(not) { authorizer.clearAuthState() }
        verify(exactly(1)) { navigator.navigateAndClearBackStack(TasksPageRoute) }
        // Пароль не должен уходить напрямую в Authorization: его получает только LoginStrategy.
        verifySuspend(not) { authorizer.helpdeskAuth(any<String>(), any<String>()) }
        verifySuspend(not) { authorizer.helpdeskAuth(any<String>()) }

        assertTrue(viewModel.uiState.value.inProgress, "Индикатор держится до перехода на задачи")
        assertEquals(
            "Успешная авторизация",
            viewModel.uiState.value.authResultMessage,
            "После успешного входа должно быть сообщение об успехе",
        )
    }

    @Test
    fun `successful login clears session when remember me is disabled`(): TestResult = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val navigator = mock<AppNavigator>(autoUnit)
        val authorizer = mock<Authorization>(autoUnit) {
            every { getAutoLogin() } returns false
            everySuspend { fetchUserData(EMAIL) } returns userData
        }
        val loginStrategy = mock<LoginStrategy> {
            every { mode } returns LoginMode.Credentials
            everySuspend { authorize(credentials) } returns authResponse
        }
        val viewModel = createViewModel(navigator, authorizer, loginStrategy)

        viewModel.sendIntent(AuthorizationScreenIntent.Authorize(credentials, autoLogin = false))
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()

        verify { authorizer.saveAutoLogin(false) }
        verify(exactly(1)) { authorizer.clearAuthState() }
        verify(not) { authorizer.persistAuthState() }
        verify(exactly(1)) { navigator.navigateAndClearBackStack(TasksPageRoute) }
    }

    @Test
    fun `session recovery opens tasks when session is restored`(): TestResult = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val navigator = mock<AppNavigator>(autoUnit)
        val authorizer = mock<Authorization>(autoUnit) {
            every { getAutoLogin() } returns true
            everySuspend { restoreAuthState() } returns true
        }
        val loginStrategy = mock<LoginStrategy> {
            every { mode } returns LoginMode.Credentials
        }
        val viewModel = createViewModel(navigator, authorizer, loginStrategy)

        runCurrent()
        assertTrue(viewModel.uiState.value.inProgress, "Пока идёт восстановление, должна быть загрузка")
        assertEquals(
            "Сессия восстановлена",
            viewModel.uiState.value.authResultMessage,
            "После восстановления показывается сообщение о восстановлении сессии",
        )

        // До задержки форма входа не должна появляться и перехода быть не должно.
        advanceTimeBy(999)
        runCurrent()
        verify(not) { navigator.navigateAndClearBackStack(any()) }

        advanceTimeBy(1)
        runCurrent()

        verifySuspend(exactly(1)) { authorizer.restoreAuthState() }
        verify(exactly(1)) { navigator.navigateAndClearBackStack(TasksPageRoute) }
        assertTrue(viewModel.uiState.value.inProgress, "Индикатор держится до перехода на задачи")
        assertEquals(
            "Успешная авторизация",
            viewModel.uiState.value.authResultMessage,
            "После восстановления сессии сообщение должно смениться на успешную авторизацию",
        )
    }

    @Test
    fun `session recovery shows login when session is not restored`(): TestResult = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val navigator = mock<AppNavigator>(autoUnit)
        val authorizer = mock<Authorization>(autoUnit) {
            every { getAutoLogin() } returns true
            everySuspend { restoreAuthState() } returns false
        }
        val loginStrategy = mock<LoginStrategy> {
            every { mode } returns LoginMode.Credentials
        }
        val viewModel = createViewModel(navigator, authorizer, loginStrategy)

        runCurrent()

        verifySuspend(exactly(1)) { authorizer.restoreAuthState() }
        verify(not) { navigator.navigateAndClearBackStack(any()) }
        // Неудачное восстановление не должно сохранять или очищать сессию на этом слое.
        verify(not) { authorizer.persistAuthState() }
        verify(not) { authorizer.saveAuthData(any()) }
        verify(not) { authorizer.saveUser(any()) }
        verify(not) { authorizer.saveAutoLogin(any()) }
        verify(not) { authorizer.clearAuthState() }

        assertFalse(viewModel.uiState.value.inProgress, "После неудачного восстановления форма входа доступна")
        assertEquals(
            AUTHORIZATION_ERROR,
            viewModel.uiState.value.authResultMessage,
            "При ошибке восстановления показывается общий текст ошибки авторизации",
        )
    }

    @Test
    fun `shows login form when restore does not finish`(): TestResult = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val navigator = mock<AppNavigator>(autoUnit)
        val authorizer = mock<Authorization>(autoUnit) {
            every { getAutoLogin() } returns true
            everySuspend { restoreAuthState() } calls {
                // Восстановление зависает, срабатывает таймаут ViewModel, реального ожидания нет.
                delay(Long.MAX_VALUE)
                true
            }
        }
        val loginStrategy = mock<LoginStrategy> {
            every { mode } returns LoginMode.Credentials
        }
        val viewModel = createViewModel(navigator, authorizer, loginStrategy)

        assertTrue(viewModel.uiState.value.inProgress, "Пока идёт восстановление, должна быть загрузка")

        advanceTimeBy(10_000)
        runCurrent()

        verifySuspend(exactly(1)) { authorizer.restoreAuthState() }
        assertFalse(viewModel.uiState.value.inProgress, "После таймаута должна появиться форма входа")
        verify(not) { navigator.navigateAndClearBackStack(any()) }
    }

    @Test
    fun `starts update check after successful login`(): TestResult = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val appUpdateService = continuingUpdateService()

        createViewModel(
            navigator = mock<AppNavigator>(autoUnit),
            authorizer = mock<Authorization>(autoUnit) {
                every { getAutoLogin() } returns false
                everySuspend { fetchUserData(EMAIL) } returns userData
            },
            loginStrategy = mock<LoginStrategy> {
                every { mode } returns LoginMode.Credentials
                everySuspend { authorize(credentials) } returns authResponse
            },
            appUpdateService = appUpdateService,
        ).sendIntent(AuthorizationScreenIntent.Authorize(credentials, autoLogin = true))
        runCurrent()

        verifySuspend(exactly(1)) { appUpdateService.onAuthorized(EMAIL) }
    }

    @Test
    fun `does not start update check when login fails`(): TestResult = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val appUpdateService = continuingUpdateService()

        createViewModel(
            navigator = mock<AppNavigator>(autoUnit),
            authorizer = mock<Authorization>(autoUnit) {
                every { getAutoLogin() } returns false
                everySuspend { fetchUserData(EMAIL) } calls { error("network") }
            },
            loginStrategy = mock<LoginStrategy> {
                every { mode } returns LoginMode.Credentials
                everySuspend { authorize(credentials) } returns authResponse
            },
            appUpdateService = appUpdateService,
        ).sendIntent(AuthorizationScreenIntent.Authorize(credentials, autoLogin = true))
        runCurrent()

        verifySuspend(not) { appUpdateService.onAuthorized(any()) }
    }

    @Test
    fun `starts update check after session restore`(): TestResult = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val appUpdateService = continuingUpdateService()

        createViewModel(
            navigator = mock<AppNavigator>(autoUnit),
            authorizer = mock<Authorization>(autoUnit) {
                every { getAutoLogin() } returns true
                everySuspend { restoreAuthState() } returns true
                every { getUserData() } returns userData
            },
            loginStrategy = mock<LoginStrategy> {
                every { mode } returns LoginMode.Credentials
            },
            appUpdateService = appUpdateService,
        )
        runCurrent()

        verifySuspend(exactly(1)) { appUpdateService.onAuthorized(EMAIL) }
    }

    @Test
    fun `does not start update check when session restore fails`(): TestResult = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val appUpdateService = continuingUpdateService()

        createViewModel(
            navigator = mock<AppNavigator>(autoUnit),
            authorizer = mock<Authorization>(autoUnit) {
                every { getAutoLogin() } returns true
                everySuspend { restoreAuthState() } returns false
            },
            loginStrategy = mock<LoginStrategy> {
                every { mode } returns LoginMode.Credentials
            },
            appUpdateService = appUpdateService,
        )
        runCurrent()

        verifySuspend(not) { appUpdateService.onAuthorized(any()) }
    }

    @Test
    fun `logs out and stays on auth screen when no version is available`(): TestResult = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val appUpdateService = mock<AppUpdateService>(autoUnit) {
            everySuspend { onAuthorized(any()) } returns UpdateCheckOutcome.NoVersionAvailable
        }
        val authorizer = mock<Authorization>(autoUnit) {
            every { getAutoLogin() } returns false
            everySuspend { fetchUserData(EMAIL) } returns userData
        }
        val navigator = mock<AppNavigator>(autoUnit)

        val viewModel = createViewModel(
            navigator = navigator,
            authorizer = authorizer,
            loginStrategy = mock<LoginStrategy> {
                every { mode } returns LoginMode.Credentials
                everySuspend { authorize(credentials) } returns authResponse
            },
            appUpdateService = appUpdateService,
        )

        viewModel.sendIntent(AuthorizationScreenIntent.Authorize(credentials, autoLogin = true))
        runCurrent()

        verify { authorizer.clearAuthState() }
        verify(not) { navigator.navigateAndClearBackStack(any()) }
        assertFalse(viewModel.uiState.value.inProgress, "Форма входа должна быть доступна")
    }

    @Test
    fun `keeps navigation when the update check succeeds`(): TestResult = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val navigator = mock<AppNavigator>(autoUnit)

        createViewModel(
            navigator = navigator,
            authorizer = mock<Authorization>(autoUnit) {
                every { getAutoLogin() } returns false
                everySuspend { fetchUserData(EMAIL) } returns userData
            },
            loginStrategy = mock<LoginStrategy> {
                every { mode } returns LoginMode.Credentials
                everySuspend { authorize(credentials) } returns authResponse
            },
            appUpdateService = continuingUpdateService(),
        ).sendIntent(AuthorizationScreenIntent.Authorize(credentials, autoLogin = true))
        advanceTimeBy(1_000)
        runCurrent()

        verify(exactly(1)) { navigator.navigateAndClearBackStack(TasksPageRoute) }
    }

    private fun continuingUpdateService(): AppUpdateService = mock<AppUpdateService>(autoUnit) {
        everySuspend { onAuthorized(any()) } returns UpdateCheckOutcome.Continue
    }

    private fun createViewModel(
        navigator: AppNavigator,
        authorizer: Authorization,
        loginStrategy: LoginStrategy,
        appUpdateService: AppUpdateService = mock<AppUpdateService>(autoUnit) {
            everySuspend { onAuthorized(any()) } returns UpdateCheckOutcome.Continue
        },
    ) = AuthorizationScreenViewModel(
        navigator = navigator,
        authorizer = authorizer,
        loginStrategy = loginStrategy,
        appUpdateService = appUpdateService,
        errorTextMapper = mock<ErrorTextMapper>(autoUnit) {
            everySuspend { map(any<Throwable>()) } returns RESTORE_FAILED
            everySuspend { map(any<String>()) } returns AUTHORIZATION_ERROR
        },
    )

    private companion object {
        const val EMAIL = "user@example.com"
        const val PASSWORD = "secret"
        const val BEARER_TOKEN = "test-bearer-token"
        const val COOKIES = "test-cookies"
        const val RESTORE_FAILED = "Не удалось восстановить сессию"
        const val AUTHORIZATION_ERROR = "Ошибка авторизации. Повторите снова"

        val credentials = LoginCredentials(email = EMAIL, password = PASSWORD)

        val authResponse = AuthResponse(
            bearerToken = BEARER_TOKEN,
            cookies = COOKIES,
            userId = 42,
            email = EMAIL,
        )

        val userData = UserData(
            id = 42,
            name = "Иван",
            lastName = null,
            patronymic = null,
            email = EMAIL,
            access = UserAccess(role = UserRole.EMPLOYEE, accessLevel = AccessLevel.EMPLOYEE),
            buildings = emptyList(),
            services = emptyList(),
        )
    }
}
