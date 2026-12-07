package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Счётчик отклонений задачи. */
@Serializable
internal data class TaskRejectDto(
    @SerialName("reject_count") val countDto: Int? = null,
    @SerialName("reject_history") val historyDto: List<TaskRejectHistoryItemDto?>? = null,
)
