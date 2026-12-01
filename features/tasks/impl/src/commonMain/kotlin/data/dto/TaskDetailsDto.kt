package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ эндпоинта подробной информации о задаче. */
@Serializable
internal data class TaskDetailsDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("title") val titleDto: String? = null,
    @SerialName("description") val descriptionDto: String? = null,
    @SerialName("date_create") val dateCreateDto: String? = null,
    @SerialName("date_close") val dateCloseDto: String? = null,
    @SerialName("service_id") val serviceIdDto: Int? = null,
    @SerialName("initiator") val initiatorDto: String? = null,
    @SerialName("contacts") val contactsDto: List<String?>? = null,
    @SerialName("building") val buildingDto: Int? = null,
    @SerialName("floor") val floorDto: String? = null,
    @SerialName("room") val roomDto: String? = null,
    @SerialName("status") val statusDto: String? = null,
    @SerialName("commercial") val commercialDto: Boolean? = null,
    @SerialName("category") val categoryDto: String? = null,
    @SerialName("statuses") val statusesDto: StatusesDto? = null,
    @SerialName("history") val historyDto: List<TaskHistoryItemDto?>? = null,
    @SerialName("reopen") val reopenDto: TaskReopenDto? = null,
    @SerialName("rework") val reworkDto: TaskReworkDto? = null,
    @SerialName("reject") val rejectDto: TaskRejectDto? = null,
)
