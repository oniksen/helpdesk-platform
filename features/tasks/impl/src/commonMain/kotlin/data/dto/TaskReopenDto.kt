package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Счётчик повторных открытий задачи. */
@Serializable
internal data class TaskReopenDto(
    @SerialName("reopen_count") val countDto: Int? = null,
    @SerialName("reopen_history") val historyDto: List<TaskReopenHistoryItemDto?>? = null,
)
