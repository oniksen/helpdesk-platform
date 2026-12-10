package presentation.error

import AppException
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_action_failed
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_data
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_pagination
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_props
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_no_internet
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_server
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_timeout
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_unknown
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Проверяет выбор ресурса текста без загрузки самих строк: тест не зависит
 * от инициализации compose-ресурсов на таргете.
 */
internal class TasksErrorMessageMapperTest {

    @Test
    fun `maps known error types to their resource keys`() {
        val mapper = TasksErrorMessageMapper()
        val cases = listOf(
            AppException.Network.NoInternet() to Res.string.tasks_error_no_internet,
            AppException.Network.Timeout() to Res.string.tasks_error_timeout,
            AppException.Network.ServerError(500, "Ошибка сервера: 500") to Res.string.tasks_error_server,
            AppException.TasksException.ListIncorrectProp() to Res.string.tasks_error_invalid_props,
            AppException.TasksException.ListIncorrectPaginationProp() to
                Res.string.tasks_error_invalid_pagination,
            AppException.TasksException.ActionFailed("unknown_task") to
                Res.string.tasks_error_action_failed,
            AppException.ValidationError.MappingFailed("field") to Res.string.tasks_error_invalid_data,
            AppException.Unknown(IllegalStateException("boom")) to Res.string.tasks_error_unknown,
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
        val mapper = TasksErrorMessageMapper()
        val error = AppException.Network.ServerError(
            code = 500,
            message = "Ошибка сервера: 500",
            userMessageKey = Res.string.tasks_error_timeout.key,
        )

        assertEquals(
            Res.string.tasks_error_timeout.key,
            with(mapper) { error.toUserMessageResource().key },
            "Ключ из AppException.userMessageKey должен иметь приоритет над типом ошибки",
        )
    }

    @Test
    fun `ignores an unknown explicit user message key`() {
        val mapper = TasksErrorMessageMapper()
        val error = AppException.Network.NoInternet(userMessageKey = "tasks_error_missing")

        assertEquals(
            Res.string.tasks_error_no_internet.key,
            with(mapper) { error.toUserMessageResource().key },
            "Неизвестный ключ должен откатываться к выбору по типу ошибки",
        )
    }
}
