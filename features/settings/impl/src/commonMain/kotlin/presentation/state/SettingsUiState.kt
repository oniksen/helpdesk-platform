package presentation.state

import domain.AppUpdateStatus

data class SettingsUiState(
    val projectUiVersion: String? = null,
    val currentChannel: String? = null,
    val exitButtonAvailable: Boolean = false,
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Hidden,
)
