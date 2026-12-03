package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class TaskServiceMetaDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("name") val nameDto: String? = null,
    @SerialName("path") val pathDto: String? = null,
)
