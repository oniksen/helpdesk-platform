package presentation.viewmodel

import AppException
import AppNavigator
import Authorization
import BaseViewModel
import ErrorTextMapper
import auth.AuthData
import domain.AppUpdateService
import domain.UpdateCheckOutcome
import domain.intent.AuthorizationScreenIntent
import helpdesk_platform.features.authorization.impl.generated.resources.Res
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_invalid_credentials
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_no_version
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_restore_failed
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import login.LoginCredentials
import login.LoginMode
import login.LoginStrategy
import navigation.TasksPageRoute
import presentation.effect.AuthorizationScreenEffect
import presentation.state.AuthorizationState
import kotlin.time.Duration.Companion.milliseconds

internal class AuthorizationScreenViewModel(
    private val navigator: AppNavigator,
    private val authorizer: Authorization,
    private val loginStrategy: LoginStrategy,
    private val appUpdateService: AppUpdateService,
    errorTextMapper: ErrorTextMapper,
) : BaseViewModel<AuthorizationState, AuthorizationScreenEffect>(
    AuthorizationState(
        loginMode = loginStrategy.mode,
        inProgress = loginStrategy.mode == LoginMode.Silent,
    ),
    errorTextMapper,
) {

    fun sendIntent(intent: AuthorizationScreenIntent) {
        when(intent) {
            is AuthorizationScreenIntent.Authorize -> authorize(intent.credentials, intent.autoLogin)
        }
    }

    init {
        when (loginStrategy.mode) {
            LoginMode.Silent -> authorize()
            LoginMode.Credentials -> {
                if (authorizer.getAutoLogin())
                    scope.launch {
                        updateState { copy(inProgress = true, authResultMessage = "Восстановление сессии") }

                        val dataRestored = runCatching {
                            withTimeout(RESTORE_TIMEOUT_MS) { authorizer.restoreAuthState() }
                        }.getOrDefault(false)
                        if (dataRestored) {
                            updateState { copy(inProgress = true, authResultMessage = "Сессия восстановлена") }
                            val restoredEmail = runCatching { authorizer.getUserData().email }.getOrNull()
                            if (!handleUpdateCheck(appUpdateService.onAuthorized(restoredEmail))) return@launch
                            delay(1_000.milliseconds)
                            openHomeScreen()
                        } else {
                            showAuthorizationError(
                                AppException.Unknown(
                                    cause = null,
                                    userMessageKey = Res.string.auth_error_restore_failed.key,
                                )
                            )
                        }
                    }
            }
        }
    }

    private fun authorize(credentials: LoginCredentials? = null, autoLogin: Boolean = false) {
        if (loginStrategy.mode == LoginMode.Credentials) {
            val email = credentials?.email?.trim().orEmpty()
            val password = credentials?.password.orEmpty()
            if (email.isEmpty() || !email.contains("@") || password.isEmpty()) {
                val error = AppException.ValidationError.InvalidForm(
                    fields = listOf("email", "password"),
                    message = "invalid credentials",
                    userMessageKey = Res.string.auth_error_invalid_credentials.key,
                )
                scope.launch { showAuthorizationError(error) }
                return
            }
        }

        updateState { copy(inProgress = true, authResultMessage = null) }
        scope.launch {
            try {
                val authResponse = loginStrategy.authorize(credentials)

                val email = when (loginStrategy.mode) {
                    LoginMode.Silent -> authResponse.email
                    LoginMode.Credentials -> credentials?.email
                } ?: throw AppException.LoginError.IncorrectCredentials(message = "Внутренняя ошибка получения Email")

                val userData = authorizer.fetchUserData(email)
                updateState { copy(
                    inProgress = true,
                    authResultMessage = "Сохранение полученных данных",
                ) }

                authorizer.run {
                    saveAuthData(AuthData(
                        token = authResponse.bearerToken,
                        cookies = authResponse.cookies,
                    ))
                    saveAutoLogin(autoLogin)
                    saveUser(userData)
                    if (autoLogin) {
                        persistAuthState()
                    } else {
                        clearAuthState()
                    }
                }

                if (!handleUpdateCheck(appUpdateService.onAuthorized(email))) return@launch
                delay(1_000.milliseconds)
                openHomeScreen()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                showAuthorizationError(e)
            }
        }
    }

    /**
     * @return true, если можно продолжать вход; false, если пользователя
     * нужно оставить на экране авторизации.
     */
    private suspend fun handleUpdateCheck(outcome: UpdateCheckOutcome): Boolean {
        if (outcome is UpdateCheckOutcome.NoVersionAvailable) {
            authorizer.clearAuthState()
            showAuthorizationError(
                AppException.Unknown(
                    cause = null,
                    userMessageKey = Res.string.auth_error_no_version.key,
                ),
            )
            return false
        }
        return true
    }

    private fun openHomeScreen() {
        // Индикатор держим до самого перехода, иначе на кадр появляется пустая форма входа.
        updateState { copy(authResultMessage = "Успешная авторизация") }

        scope.launch {
            navigator.navigateAndClearBackStack(TasksPageRoute)
        }
    }

    private suspend fun showAuthorizationError(error: Throwable) {
        val message = error.toUserMessage()
        val resultMessage = userMessageOf(Res.string.auth_error_result.key)

        updateEffect { AuthorizationScreenEffect.ShowSnackBar(message) }

        updateState { copy(
            authResultMessage = resultMessage,
            inProgress = false,
        ) }
    }

    private companion object {
        const val RESTORE_TIMEOUT_MS = 10_000L
    }
}
