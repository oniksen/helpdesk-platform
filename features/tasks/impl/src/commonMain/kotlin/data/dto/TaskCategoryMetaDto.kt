package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class TaskCategoryMetaDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("name") val nameDto: String? = null,
    @SerialName("default_label_color") val defaultLabelColorDto: String? = null,
)
