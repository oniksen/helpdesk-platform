package domain.model

import kotlin.jvm.JvmInline

/** Статус задачи из справочника сервера. Неизвестный код допустим. */
@JvmInline
internal value class TaskStatus(val code: String) {
    companion object {
        val CREATED = TaskStatus("CREATED")
        val ACCEPTED = TaskStatus("ACCEPTED")
        val APPOINTED = TaskStatus("APPOINTED")
        val AWAIT_PROVISION = TaskStatus("AWAIT_PROVISION")
        val REQUIRE_CONFIRM = TaskStatus("REQUIRE_CONFIRM")
        val REQUIRE_CHECK = TaskStatus("REQUIRE_CHECK")
        val REWORKED = TaskStatus("REWORKED")
        val REJECTED = TaskStatus("REJECTED")
        val COMPLETED = TaskStatus("COMPLETED")
        val CLOSED = TaskStatus("CLOSED")
    }
}
