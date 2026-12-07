package data.mapper

import data.dto.ServiceUserDto
import domain.model.ServiceUser

internal fun ServiceUserDto.toDomain(): ServiceUser {
    val id = idDto ?: throw IllegalStateException("Не указан ID пользователя")
    return ServiceUser(
        id = id,
        name = nameDto,
        surname = surnameDto,
        patronymic = patronymicDto,
        services = servicesDto?.filterNotNull() ?: emptyList(),
        buildings = buildingsDto?.filterNotNull() ?: emptyList(),
        accessLevel = accessLevelDto,
        groups = groupsDto?.filterNotNull() ?: emptyList(),
    )
}
