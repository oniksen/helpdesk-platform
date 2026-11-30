package data.repository

/** Сервер отклонил сохранённую сессию: токен просрочен или доступ запрещён. */
internal class SessionExpiredException : Exception("Срок действия сессии истёк")
