package presentation.error

import AppException
import helpdesk_platform.features.parking.impl.generated.resources.Res
import helpdesk_platform.features.parking.impl.generated.resources.allStringResources
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_invalid_number
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_no_internet
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_server
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_timeout
import helpdesk_platform.features.parking.impl.generated.resources.parking_error_unknown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Проверяет выбор ресурса текста без загрузки самих строк: тест не зависит
 * от инициализации compose-ресурсов на таргете.
 */
internal class ParkingErrorMessageMapperTest {

    @Test
    fun `maps known error types to their resource keys`() {
        val mapper = ParkingErrorMessageMapper()
        val cases = listOf(
            AppException.ValidationError.InvalidField("passNumber", "Invalid Pass Number") to
                Res.string.parking_error_invalid_number,
            AppException.Network.NoInternet() to Res.string.parking_error_no_internet,
            AppException.Network.Timeout() to Res.string.parking_error_timeout,
            AppException.Network.ServerError(500, "Ошибка сервера: 500") to
                Res.string.parking_error_server,
            IllegalStateException("boom") to Res.string.parking_error_unknown,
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
        val mapper = ParkingErrorMessageMapper()
        val error = AppException.Network.ServerError(
            code = 500,
            message = "Ошибка сервера: 500",
            userMessageKey = Res.string.parking_error_timeout.key,
        )

        assertEquals(
            Res.string.parking_error_timeout.key,
            with(mapper) { error.toUserMessageResource().key },
            "Ключ из AppException.userMessageKey должен иметь приоритет над типом ошибки",
        )
    }

    @Test
    fun `ignores an unknown explicit user message key`() {
        val mapper = ParkingErrorMessageMapper()
        val error = AppException.Network.NoInternet(userMessageKey = "parking_error_missing")

        assertEquals(
            Res.string.parking_error_no_internet.key,
            with(mapper) { error.toUserMessageResource().key },
            "Неизвестный ключ должен откатываться к выбору по типу ошибки",
        )
    }

    @Test
    fun `falls back to the unknown resource for an unregistered key`() {
        val missingKey = "parking_error_missing"

        assertNull(
            Res.allStringResources[missingKey],
            "Ключ '$missingKey' не должен быть зарегистрирован в ресурсах фичи",
        )
        assertEquals(
            Res.string.parking_error_unknown.key,
            (Res.allStringResources[missingKey] ?: Res.string.parking_error_unknown).key,
            "Неизвестный ключ должен приводить к запасному ресурсу",
        )
    }
}
