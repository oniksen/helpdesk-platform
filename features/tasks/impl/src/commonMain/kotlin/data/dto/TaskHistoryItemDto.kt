package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Запись истории изменения задачи. */
@Serializable
internal data class TaskHistoryItemDto(
    @SerialName("user_id") val userIdDto: Int? = null,
    @SerialName("assigned") val assignedDto: List<String?>? = null,
    @SerialName("in_progress") val inProgressDto: List<String?>? = null,
    @SerialName("completed") val completedDto: List<String?>? = null,
)
