package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Запись о повторном открытии задачи. */
@Serializable
internal data class TaskReopenHistoryItemDto(
    @SerialName("reopen_id") val idDto: Int? = null,
    @SerialName("reason") val reasonDto: String? = null,
    @SerialName("reopen_date_time") val dateTimeDto: String? = null,
)
