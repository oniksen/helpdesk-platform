package domain

import AppException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateErrorTextMapperTest {

    @Test
    fun `removes emails and tokens from error details`() {
        val error = AppException.UpdateError.CheckFailed(
            message = "Не удалось для user.name@example.com token=abc123 api_key=zzz",
            cause = IllegalStateException(
                "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9 hashes 0123456789abcdef0123456789abcdef",
            ),
        )

        val details = renderCheckErrorDetails(error)

        assertFalse("user.name@example.com" in details, "Email не должен попадать в детали")
        assertFalse("abc123" in details, "Токен не должен попадать в детали")
        assertFalse("zzz" in details, "Ключ API не должен попадать в детали")
        assertFalse("eyJhbGciOiJIUzI1NiJ9" in details, "Bearer-токен не должен попадать в детали")
        assertFalse(
            "0123456789abcdef0123456789abcdef" in details,
            "Длинный хэш не должен попадать в детали",
        )
        assertTrue("IllegalStateException" in details, "Класс причины должен остаться")
        assertFalse("AppException" in details, "Исключение не должно дублироваться в деталях")
    }

    @Test
    fun `uses placeholder when error has no details`() {
        val details = renderCheckErrorDetails(AppException.UpdateError.CheckFailed(message = null))

        assertEquals("Неизвестная ошибка проверки", details, "Пустой текст должен заменяться заглушкой")
    }
}
