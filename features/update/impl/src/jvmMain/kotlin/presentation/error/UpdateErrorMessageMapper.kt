package presentation.error

import AppException
import ErrorTextMapper
import helpdesk_platform.features.update.impl.generated.resources.Res
import helpdesk_platform.features.update.impl.generated.resources.allStringResources
import helpdesk_platform.features.update.impl.generated.resources.update_error_manifest
import helpdesk_platform.features.update.impl.generated.resources.update_error_no_internet
import helpdesk_platform.features.update.impl.generated.resources.update_error_server
import helpdesk_platform.features.update.impl.generated.resources.update_error_timeout
import helpdesk_platform.features.update.impl.generated.resources.update_error_unknown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Резолвер пользовательских текстов ошибок фичи обновления.
 *
 * Приоритет отдаётся ключу [AppException.userMessageKey], проставленному в месте
 * возникновения ошибки. Если ключ не задан или неизвестен, текст подбирается по типу.
 */
internal class UpdateErrorMessageMapper : ErrorTextMapper {

    override suspend fun map(error: Throwable): String =
        getString(error.toUserMessageResource())

    override suspend fun map(userMessageKey: String): String =
        getString(Res.allStringResources[userMessageKey] ?: Res.string.update_error_unknown)

    /**
     * Подобрать ресурс текста для [this].
     *
     * Ключ, заданный в [AppException.userMessageKey], имеет приоритет. Если ключа нет
     * или он не зарегистрирован, используется значение по типу ошибки.
     */
    internal fun Throwable.toUserMessageResource(): StringResource {
        val explicitKey = (this as? AppException)?.userMessageKey
        if (explicitKey != null) {
            Res.allStringResources[explicitKey]?.let { return it }
        }

        return when (this) {
            is AppException.UpdateError.CheckFailed -> Res.string.update_error_manifest
            is AppException.UpdateError -> Res.string.update_error_unknown
            is AppException.Network.NoInternet -> Res.string.update_error_no_internet
            is AppException.Network.Timeout -> Res.string.update_error_timeout
            is AppException.Network.ServerError -> Res.string.update_error_server
            is AppException.Unknown -> Res.string.update_error_manifest
            else -> Res.string.update_error_unknown
        }
    }
}
