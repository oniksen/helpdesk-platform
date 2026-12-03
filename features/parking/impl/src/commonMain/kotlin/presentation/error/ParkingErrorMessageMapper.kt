package presentation.error

import AppException
import ErrorTextMapper
import helpdesk_platform.features.parking.impl.generated.resources.Res
import helpdesk_platform.features.parking.impl.generated.resources.allStringResources
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_invalid_number
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_no_internet
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_server
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_timeout
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_unknown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Резолвер пользовательских текстов ошибок фичи парковки.
 *
 * Приоритет отдаётся ключу [AppException.userMessageKey], проставленному в месте
 * возникновения ошибки. Если ключ не задан или неизвестен, текст подбирается по типу.
 */
internal class ParkingErrorMessageMapper : ErrorTextMapper {

    override suspend fun map(error: Throwable): String =
        getString(error.toUserMessageResource())

    override suspend fun map(userMessageKey: String): String =
        getString(Res.allStringResources[userMessageKey] ?: Res.string.parking_error_unknown)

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
            is AppException.ValidationError.InvalidField -> Res.string.parking_error_invalid_number
            is AppException.Network.NoInternet -> Res.string.parking_error_no_internet
            is AppException.Network.Timeout -> Res.string.parking_error_timeout
            is AppException.Network.ServerError -> Res.string.parking_error_server
            else -> Res.string.parking_error_unknown
        }
    }
}
