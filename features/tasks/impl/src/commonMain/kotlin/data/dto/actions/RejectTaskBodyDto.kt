package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class RejectTaskBodyDto(
    @SerialName("initiator_id") val initiatorId: Int,
    @SerialName("reject_reason") val rejectReason: String? = null,
)
