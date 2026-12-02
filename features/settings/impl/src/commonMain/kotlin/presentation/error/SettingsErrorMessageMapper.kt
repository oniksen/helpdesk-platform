package presentation.error

import ErrorTextMapper
import helpdesk_platform.features.settings.impl.generated.resources.Res
import helpdesk_platform.features.settings.impl.generated.resources.allStringResources
import helpdesk_platform.features.settings.impl.generated.resources.settings_error_unknown
import org.jetbrains.compose.resources.getString

/**
 * Резолвер пользовательских текстов ошибок фичи настроек.
 *
 * Сейчас экран не отображает ошибки, поэтому любые сбои сводятся к общему тексту.
 */
internal class SettingsErrorMessageMapper : ErrorTextMapper {

    override suspend fun map(error: Throwable): String = getString(Res.string.settings_error_unknown)

    override suspend fun map(userMessageKey: String): String =
        getString(Res.allStringResources[userMessageKey] ?: Res.string.settings_error_unknown)
}
