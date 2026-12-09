package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Запись об отклонении задачи. */
@Serializable
internal data class TaskRejectHistoryItemDto(
    @SerialName("reject_id") val idDto: Int? = null,
    @SerialName("reason") val reasonDto: String? = null,
    @SerialName("reject_date_time") val dateTimeDto: String? = null,
)
