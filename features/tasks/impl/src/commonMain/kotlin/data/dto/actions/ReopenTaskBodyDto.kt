package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ReopenTaskBodyDto(
    @SerialName("initiator_id") val initiatorId: Int,
    @SerialName("reopen_reason") val reopenReason: String? = null,
)
