package presentation.error

import AppException
import ErrorTextMapper
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.allStringResources
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_action_failed
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_data
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_pagination
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_props
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_no_internet
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_server
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_timeout
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_unknown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Резолвер пользовательских текстов ошибок фичи задач.
 *
 * Приоритет отдаётся ключу [AppException.userMessageKey], проставленному в месте
 * возникновения ошибки. Если ключ не задан или неизвестен, текст подбирается по типу.
 */
internal class TasksErrorMessageMapper : ErrorTextMapper {

    override suspend fun map(error: Throwable): String =
        getString(error.toUserMessageResource())

    override suspend fun map(userMessageKey: String): String =
        getString(Res.allStringResources[userMessageKey] ?: Res.string.tasks_error_unknown)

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
            is AppException.TasksException.ActionFailed ->
                Res.string.tasks_error_action_failed
            is AppException.TasksException.ListIncorrectPaginationProp ->
                Res.string.tasks_error_invalid_pagination
            is AppException.TasksException -> Res.string.tasks_error_invalid_props
            is AppException.Network.NoInternet -> Res.string.tasks_error_no_internet
            is AppException.Network.Timeout -> Res.string.tasks_error_timeout
            is AppException.Network.ServerError -> Res.string.tasks_error_server
            is AppException.ValidationError -> Res.string.tasks_error_invalid_data
            else -> Res.string.tasks_error_unknown
        }
    }
}
