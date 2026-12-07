package data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ServiceUserDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("name") val nameDto: String? = null,
    @SerialName("surname") val surnameDto: String? = null,
    @SerialName("patronymic") val patronymicDto: String? = null,
    @SerialName("services") val servicesDto: List<Int?>? = null,
    @SerialName("buildings") val buildingsDto: List<Int?>? = null,
    @SerialName("access_level") val accessLevelDto: String? = null,
    @SerialName("groups") val groupsDto: List<Int?>? = null,
)
