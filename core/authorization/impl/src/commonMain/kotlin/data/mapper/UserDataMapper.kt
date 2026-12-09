package data.mapper

import data.dto.user.UserDataDto
import user.UserData
import user.resolveUserAccess

internal fun UserDataDto.toDomain(): UserData {
    val message = this.messageDto ?: error("Не удалось получить данные для авторизации")

    val groups = message.userGroupsDto
        ?.mapNotNull { it?.toIntOrNull() }
        ?: emptyList()

    return UserData(
        id = message.idDto?.toIntOrNull() ?: error("Не удалось получить ID пользователя"),
        name = message.nameDto ?: error("Не удалось получить имя пользователя"),
        lastName = message.lastNameDto,
        patronymic = message.secondNameDto,
        email = message.emailDto ?: error("Не удалось получить email пользователя"),
        access = resolveUserAccess(groups = groups, rawAccessLevel = message.accessLevelDto),
        buildings = message.buildingsDto?.mapNotNull { it?.toIntOrNull() } ?: emptyList(),
        services = message.servicesDto?.filterNotNull() ?: emptyList(),
    )
}
