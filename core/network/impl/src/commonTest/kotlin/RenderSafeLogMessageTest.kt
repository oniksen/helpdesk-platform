import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals

class RenderSafeLogMessageTest {
    @Test
    fun `removes email addresses from log messages`() {
        CASES.forEach { (input, expected) ->
            val output: String = renderSafeLogMessage(input)
            assertEquals(
                expected,
                output,
                "Неверное редактирование email для входных данных: $input",
            )
        }
    }

    @Test
    fun `output does not contain synthetic email address`() {
        val personalData = "person@example.invalid"
        val output: String = renderSafeLogMessage("email=$personalData&api_key=x")

        assertFalse(output.contains(personalData), "Email не должен попадать в output; output=$output")
    }

    private companion object {
        val CASES = listOf(
            "Пользователь person@example.invalid" to "Пользователь [redacted]",
            "email=person@example.invalid&api_key=x" to "email=[redacted]&api_key=x",
            "email=person%40example.invalid&api_key=x" to "email=[redacted]&api_key=x",
            "{\"email\":\"person@example.invalid\"}" to "{\"email\":\"[redacted]\"}",
        )
    }
}
