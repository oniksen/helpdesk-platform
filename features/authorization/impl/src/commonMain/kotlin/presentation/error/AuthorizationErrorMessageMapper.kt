package presentation.error

import AppException
import ErrorTextMapper
import helpdesk_platform.features.authorization.impl.generated.resources.Res
import helpdesk_platform.features.authorization.impl.generated.resources.allStringResources
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_incorrect_credentials
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_invalid_credentials
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_max_unavailable
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_no_internet
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_server
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_session_expired
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_timeout
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_unknown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Резолвер пользовательских текстов ошибок фичи авторизации.
 *
 * Приоритет отдаётся ключу [AppException.userMessageKey], проставленному в месте
 * возникновения ошибки. Если ключ не задан или неизвестен, текст подбирается по типу.
 */
internal class AuthorizationErrorMessageMapper : ErrorTextMapper {

    override suspend fun map(error: Throwable): String =
        getString(error.toUserMessageResource())

    override suspend fun map(userMessageKey: String): String =
        getString(Res.allStringResources[userMessageKey] ?: Res.string.auth_error_unknown)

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
            is AppException.LoginError.MaxLoginUnavailable ->
                Res.string.auth_error_max_unavailable
            is AppException.LoginError.IncorrectCredentials ->
                Res.string.auth_error_incorrect_credentials
            is AppException.LoginError.SessionExpiredException ->
                Res.string.auth_error_session_expired
            is AppException.Network.NoInternet -> Res.string.auth_error_no_internet
            is AppException.Network.Timeout -> Res.string.auth_error_timeout
            is AppException.Network.ServerError -> Res.string.auth_error_server
            is AppException.ValidationError -> Res.string.auth_error_invalid_credentials
            else -> Res.string.auth_error_unknown
        }
    }
}
