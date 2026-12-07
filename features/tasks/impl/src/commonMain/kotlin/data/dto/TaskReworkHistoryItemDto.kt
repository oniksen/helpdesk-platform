package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Запись о возврате задачи на доработку. */
@Serializable
internal data class TaskReworkHistoryItemDto(
    @SerialName("rework_id") val idDto: Int? = null,
    @SerialName("reason") val reasonDto: String? = null,
    @SerialName("rework_date_time") val dateTimeDto: String? = null,
)
