package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ErrorBody(
    @SerialName("message") val message: String? = null,
)
