package domain

import AppException

private val EMAIL_REGEX = Regex(
    "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}",
)
private val TOKEN_PARAM_REGEX = Regex(
    "(?i)(token|access[_-]?token|refresh[_-]?token|api[_-]?key|authorization|password|secret)=[^\\s&,;]+",
)
private val BEARER_REGEX = Regex("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+")
private val LONG_HEX_REGEX = Regex("\\b[A-Fa-f0-9]{32,}\\b")

/**
 * Собирает очищенный текст ошибки проверки для карточки обновления.
 *
 * В текст попадают только сообщение исключения и класс/сообщение причины.
 * Email, токены и длинные hexadecimal-строки вырезаются, original exception
 * в общий статус не передаётся.
 */
internal fun renderCheckErrorDetails(error: AppException.UpdateError): String {
    val parts = listOfNotNull(
        error.message?.takeIf { it.isNotBlank() },
        error.cause?.let { cause ->
            listOfNotNull(
                cause::class.simpleName,
                cause.message?.takeIf { it.isNotBlank() },
            ).joinToString(": ").takeIf { it.isNotBlank() }
        },
    )

    return sanitizeErrorText(parts.joinToString("\n"))
}

/** Удаляет персональные данные и токеноподобные фрагменты из текста ошибки. */
internal fun sanitizeErrorText(text: String): String = text
    .let { TOKEN_PARAM_REGEX.replace(it, "<скрыто>") }
    .let { BEARER_REGEX.replace(it, "Bearer <скрыто>") }
    .let { EMAIL_REGEX.replace(it, "<email>") }
    .let { LONG_HEX_REGEX.replace(it, "<хэш>") }
    .lines()
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .distinct()
    .joinToString("\n")
    .ifBlank { "Неизвестная ошибка проверки" }
