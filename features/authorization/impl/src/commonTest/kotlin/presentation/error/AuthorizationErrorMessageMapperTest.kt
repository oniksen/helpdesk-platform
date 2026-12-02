package presentation.error

import AppException
import helpdesk_platform.features.authorization.impl.generated.resources.Res
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_incorrect_credentials
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_invalid_credentials
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_max_unavailable
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_no_internet
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_server
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_session_expired
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_timeout
import helpdesk_platform.features.authorization.impl.generated.resources.auth_error_unknown
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Проверяет выбор ресурса текста без загрузки самих строк: тест не зависит
 * от инициализации compose-ресурсов на таргете.
 */
internal class AuthorizationErrorMessageMapperTest {

    @Test
    fun `maps known error types to their resource keys`() {
        val mapper = AuthorizationErrorMessageMapper()
        val cases = listOf(
            AppException.LoginError.MaxLoginUnavailable() to Res.string.auth_error_max_unavailable,
            AppException.LoginError.IncorrectCredentials() to
                Res.string.auth_error_incorrect_credentials,
            AppException.LoginError.SessionExpiredException() to
                Res.string.auth_error_session_expired,
            AppException.Network.NoInternet() to Res.string.auth_error_no_internet,
            AppException.Network.Timeout() to Res.string.auth_error_timeout,
            AppException.Network.ServerError(500, "Ошибка сервера: 500") to
                Res.string.auth_error_server,
            AppException.ValidationError.MappingFailed("email") to
                Res.string.auth_error_invalid_credentials,
            AppException.Unknown(IllegalStateException("boom")) to Res.string.auth_error_unknown,
        )

        cases.forEach { (error, expected) ->
            assertEquals(
                expected.key,
                with(mapper) { error.toUserMessageResource().key },
                "Неверный ресурс текста для $error",
            )
        }
    }

    @Test
    fun `uses the explicit user message key regardless of the error type`() {
        val mapper = AuthorizationErrorMessageMapper()
        val error = AppException.Network.ServerError(
            code = 500,
            message = "Ошибка сервера: 500",
            userMessageKey = Res.string.auth_error_timeout.key,
        )

        assertEquals(
            Res.string.auth_error_timeout.key,
            with(mapper) { error.toUserMessageResource().key },
            "Ключ из AppException.userMessageKey должен иметь приоритет над типом ошибки",
        )
    }

    @Test
    fun `ignores an unknown explicit user message key`() {
        val mapper = AuthorizationErrorMessageMapper()
        val error = AppException.Network.NoInternet(userMessageKey = "auth_error_missing")

        assertEquals(
            Res.string.auth_error_no_internet.key,
            with(mapper) { error.toUserMessageResource().key },
            "Неизвестный ключ должен откатываться к выбору по типу ошибки",
        )
    }
}
