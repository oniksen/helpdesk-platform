package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Счётчик повторных открытий задачи. */
@Serializable
data class TaskReopenDto(
    @SerialName("reopen_count") val countDto: Int? = null,
    @SerialName("reopen_history") val historyDto: List<String?>? = null,
)

/** Счётчик возвратов задачи на доработку. */
@Serializable
data class TaskReworkDto(
    @SerialName("rework_count") val countDto: Int? = null,
    @SerialName("rework_history") val historyDto: List<String?>? = null,
)

/** Счётчик отклонений задачи. */
@Serializable
data class TaskRejectDto(
    @SerialName("reject_count") val countDto: Int? = null,
    @SerialName("reject_history") val historyDto: List<String?>? = null,
)
