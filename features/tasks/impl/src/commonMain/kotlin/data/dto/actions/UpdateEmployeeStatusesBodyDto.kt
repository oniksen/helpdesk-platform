package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class UpdateEmployeeStatusesBodyDto(
    @SerialName("initiator_id") val initiatorId: Int,
    @SerialName("statuses") val statuses: EmployeeStatusesDto,
)

@Serializable
internal data class EmployeeStatusesDto(
    @SerialName("assigned_users") val assignedUsers: List<Int>,
    @SerialName("in_progress_users") val inProgressUsers: List<Int>,
    @SerialName("completed_users") val completedUsers: List<Int>,
)
