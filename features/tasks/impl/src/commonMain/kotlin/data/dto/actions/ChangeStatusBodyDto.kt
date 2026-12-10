package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ChangeStatusBodyDto(
    @SerialName("status_code") val statusCode: String,
    @SerialName("initiator_id") val initiatorId: Int,
)
