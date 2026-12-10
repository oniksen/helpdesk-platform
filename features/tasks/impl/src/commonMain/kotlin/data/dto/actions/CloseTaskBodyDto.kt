package data.dto.actions

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CloseTaskBodyDto(
    @SerialName("closed_by") val closedBy: Int,
    @SerialName("comment") val comment: String? = null,
)
