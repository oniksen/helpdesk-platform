package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class EscalateTaskBodyDto(
    @SerialName("service_id") val serviceId: Int,
    @SerialName("escalated_by") val escalatedBy: Int,
)
