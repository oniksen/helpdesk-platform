/**
 * Базовое исключение приложения.
 *
 * @param message Техническое описание ошибки для логов. Не отображается пользователю.
 * @param userMessageKey Ключ строкового ресурса фичи, которым владеет сама фича.
 * Модуль исключений не знает о ресурсах и способах их резолва.
 * @param cause Исходная причина ошибки, если она есть.
 */
sealed class AppException(
    message: String? = null,
    val userMessageKey: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) { // Передаем аргументы позиционно, без имён параметров

    sealed class Network(
        message: String? = null,
        userMessageKey: String? = null,
        cause: Throwable? = null
    ) : AppException(message, userMessageKey, cause) {

        class NoInternet(
            message: String? = "Нет подключения к интернету",
            userMessageKey: String? = null
        ) : Network(message = message, userMessageKey = userMessageKey)

        class ServerError(
            val code: Int,
            message: String?,
            userMessageKey: String? = null
        ) : Network(message = message, userMessageKey = userMessageKey)

        class Timeout(
            message: String? = "Время ожидания истекло",
            userMessageKey: String? = null
        ) : Network(message = message, userMessageKey = userMessageKey)
    }

    sealed class ValidationError(
        message: String? = null,
        userMessageKey: String? = null,
        cause: Throwable? = null
    ) : AppException(message, userMessageKey, cause) {

        /**
         * Ошибка маппинга DTO -> Domain или парсинга данных.
         * Используется, когда сырые данные принципиально невозможно превратить в доменный объект.
         *
         * @property field Имя свойства/поля, в котором произошел сбой (например, "birth_date").
         */
        class MappingFailed(
            val field: String,
            message: String? = "Ошибка обработки данных поля $field",
            userMessageKey: String? = null
        ) : ValidationError(message = message, userMessageKey = userMessageKey)

        /**
         * Ошибка валидации конкретного поля (например, пустой email, короткий пароль).
         * Отлично подходит для UI, чтобы подсветить конкретный инпут.
         *
         * @property field Название поля (например, "email").
         * @property details Конкретная причина (например, "Неверный формат").
         *                   Вместо String здесь может быть enum или ID строки.
         */
        class InvalidField(
            val field: String,
            val details: String,
            userMessageKey: String? = null
        ) : ValidationError(message = details, userMessageKey = userMessageKey)

        /**
         * Комплексная ошибка формы, когда неверно сочетание нескольких полей.
         * (Например: "Дата окончания не может быть раньше даты начала").
         *
         * @property fields Список полей, вовлеченных в ошибку.
         */
        class InvalidForm(
            val fields: List<String>,
            message: String,
            userMessageKey: String? = null
        ) : ValidationError(message = message, userMessageKey = userMessageKey)

        /**
         * Общая ошибка входных параметров функции/Use Case.
         * Используется, когда UI передал некорректный аргумент общего характера.
         */
        class InvalidArgument(
            message: String,
            userMessageKey: String? = null
        ) : ValidationError(message = message, userMessageKey = userMessageKey)
    }

    sealed class UpdateError(
        message: String? = null,
        userMessageKey: String? = null,
        cause: Throwable? = null
    ) : AppException(message, userMessageKey, cause) {

        /**
         * Ошибка при проверке обновлений или работе с каналами/манифестом (например, канал не найден или устарел).
         */
        class CheckFailed(
            val channel: String? = null,
            message: String? = "Не удалось проверить наличие обновлений",
            userMessageKey: String? = null,
            cause: Throwable? = null
        ) : UpdateError(message, userMessageKey, cause)

        /**
         * Ошибка при скачивании файла обновления (например, обрыв загрузки, нехватка места на диске).
         */
        class DownloadFailed(
            message: String? = "Ошибка при загрузке обновления",
            userMessageKey: String? = null,
            cause: Throwable? = null
        ) : UpdateError(message, userMessageKey, cause)

        /**
         * Файл скачался, но поврежден (не совпала контрольная сумма / хэш или подпись).
         */
        class CorruptedPackage(
            message: String? = "Файл обновления поврежден",
            userMessageKey: String? = null
        ) : UpdateError(message, userMessageKey)

        /**
         * Ошибка при установке (например, нет разрешений на установку из неизвестных источников или отказ системы).
         */
        class InstallFailed(
            message: String? = "Не удалось установить обновление",
            userMessageKey: String? = null,
            cause: Throwable? = null
        ) : UpdateError(message, userMessageKey, cause)
    }

    sealed class LoginError(
        message: String? = null,
        userMessageKey: String? = null,
        cause: Throwable? = null
    ) : AppException(message, userMessageKey, cause) {

        /** Оболочка MAX сервиса по какой-то причине недоступна. */
        class MaxLoginUnavailable(
            message: String? = "MAX авторизация недоступна.",
            userMessageKey: String? = null,
            cause: Throwable? = null
        ) : LoginError(message, userMessageKey, cause)

        /** Пользователь указал неправильный логин или пароль. */
        class IncorrectCredentials(
            message: String? = "Неверный логин или пароль",
            userMessageKey: String? = null,
            cause: Throwable? = null
        ) : LoginError(message, userMessageKey, cause)

        /** Сервер отклонил сохранённую сессию: токен просрочен или доступ запрещён. */
        class SessionExpiredException(
            message: String? = "Срок действия сессии истёк",
            userMessageKey: String? = null,
            cause: Throwable? = null
        ) : LoginError(message, userMessageKey, cause)
    }

    sealed class TasksException(
        message: String? = null,
        userMessageKey: String? = null,
        cause: Throwable? = null
    ) : AppException(message, userMessageKey, cause) {

        class ListIncorrectPaginationProp(
            message: String? = "Один из обязательных параметров пагинации (page или pageSize) не указан или равен нулю.",
            userMessageKey: String? = null
        ) : TasksException(message = message, userMessageKey = userMessageKey)

        class ListIncorrectProp(
            message: String? = "Один из обязательных параметров не указан или равен нулю.",
            userMessageKey: String? = null
        ) : TasksException(message = message, userMessageKey = userMessageKey)

        /**
         * Сервер отклонил действие над задачей.
         *
         * @property code Код причины из ответа сервера (например, "unknown_task").
         */
        class ActionFailed(
            val code: String?,
            message: String? = "Не удалось выполнить действие: $code",
            userMessageKey: String? = null
        ) : TasksException(message = message, userMessageKey = userMessageKey)
    }

    class Unknown(
        cause: Throwable?,
        userMessageKey: String? = null
    ) : AppException(message = cause?.message, userMessageKey = userMessageKey, cause = cause)
}
