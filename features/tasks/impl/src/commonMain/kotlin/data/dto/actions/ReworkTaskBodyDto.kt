package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ReworkTaskBodyDto(
    @SerialName("initiator_id") val initiatorId: Int,
    @SerialName("rework_reason") val reworkReason: String? = null,
)
