package presentation.viewmodel

import AppNavigator
import AppVersionProvider
import AuthSession
import AuthorizationScreenRoute
import BaseViewModel
import ErrorTextMapper
import domain.AppUpdateService
import domain.intent.SettingsIntent
import kotlinx.coroutines.launch
import login.LoginMode
import login.LoginStrategy
import presentation.effect.SettingsEffect
import presentation.state.SettingsUiState

internal class SettingsScreenViewModel(
    appVersionProvider: AppVersionProvider,
    appUpdateService: AppUpdateService,
    private val navigator: AppNavigator,
    private val loginStrategy: LoginStrategy,
    private val authSession: AuthSession,
    errorTextMapper: ErrorTextMapper,
): BaseViewModel<SettingsUiState, SettingsEffect>(SettingsUiState(), errorTextMapper) {
    init {
        val appVersion = appVersionProvider.provide()

        updateState { copy(
            projectUiVersion = appVersion.toString(),
            exitButtonAvailable = loginStrategy.mode == LoginMode.Credentials,
        ) }

        scope.launch {
            appUpdateService.state.collect { status ->
                updateState { copy(updateStatus = status) }
            }
        }
        scope.launch {
            appUpdateService.channel.collect { channel ->
                updateState { copy(currentChannel = channel) }
            }
        }
    }

    fun sendIntent(intent: SettingsIntent) {
        when (intent) {
            SettingsIntent.Logout -> if (uiState.value.exitButtonAvailable) logout()
        }
    }

    private fun logout() {
        scope.launch {
            authSession.clearAuthState()
            navigator.navigateAndClearBackStack(AuthorizationScreenRoute)
        }
    }
}
