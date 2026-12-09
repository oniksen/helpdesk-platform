package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ChangeCommercialBodyDto(
    @SerialName("initiator_id") val initiatorId: Int,
    @SerialName("commercial") val commercial: String,
)
