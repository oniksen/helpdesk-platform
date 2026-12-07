package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Счётчик возвратов задачи на доработку. */
@Serializable
internal data class TaskReworkDto(
    @SerialName("rework_count") val countDto: Int? = null,
    @SerialName("rework_history") val historyDto: List<TaskReworkHistoryItemDto?>? = null,
)
