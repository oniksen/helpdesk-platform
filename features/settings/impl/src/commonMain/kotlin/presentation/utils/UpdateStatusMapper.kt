package presentation.utils

import domain.AppUpdatePhase
import helpdesk_platform.features.settings.impl.generated.resources.Res
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_checking
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_cleaning
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_downloading
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_installing
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_restarting
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_unpacking
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_verifying
import org.jetbrains.compose.resources.StringResource

/** Возвращает текст этапа обновления для карточки в настройках. */
internal fun AppUpdatePhase.titleResource(): StringResource = when (this) {
    AppUpdatePhase.CHECKING -> Res.string.settings_update_checking
    AppUpdatePhase.DOWNLOADING -> Res.string.settings_update_downloading
    AppUpdatePhase.VERIFYING -> Res.string.settings_update_verifying
    AppUpdatePhase.UNPACKING -> Res.string.settings_update_unpacking
    AppUpdatePhase.INSTALLING -> Res.string.settings_update_installing
    AppUpdatePhase.CLEANING -> Res.string.settings_update_cleaning
    AppUpdatePhase.RESTARTING -> Res.string.settings_update_restarting
}
