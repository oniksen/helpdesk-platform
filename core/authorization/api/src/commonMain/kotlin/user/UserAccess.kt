package user

/** ID группы диспетчеров в справочнике сервера. */
private const val DISPATCHER_GROUP_ID = 5

/** ID группы менеджеров в справочнике сервера. */
private const val MANAGER_GROUP_ID = 7

/** Роль пользователя и его уровень доступа — две независимые оси прав. */
data class UserAccess(
    val role: UserRole,
    val accessLevel: AccessLevel,
)

/**
 * Определить доступ пользователя по группам и сырому уровню доступа.
 *
 * Роль берётся из групп: при наличии обеих групп приоритет у диспетчера.
 * При отсутствии ключевых групп роль директора определяется из уровня доступа.
 * Неизвестный, пустой или устаревший уровень доступа не роняет разбор и даёт
 * [AccessLevel.EMPLOYEE] и [UserRole.EMPLOYEE].
 */
fun resolveUserAccess(
    groups: List<Int>,
    rawAccessLevel: String?,
): UserAccess {
    val accessLevel = rawAccessLevel.toAccessLevel()
    val role = when {
        groups.contains(DISPATCHER_GROUP_ID) -> UserRole.DISPATCHER
        groups.contains(MANAGER_GROUP_ID) -> UserRole.MANAGER
        accessLevel == AccessLevel.DEPARTMENT_HEAD -> UserRole.DEPARTMENT_HEAD
        accessLevel == AccessLevel.COMPANY_DIRECTOR -> UserRole.COMPANY_DIRECTOR
        accessLevel == AccessLevel.HOLDING_DIRECTOR -> UserRole.HOLDING_DIRECTOR
        else -> UserRole.EMPLOYEE
    }
    return UserAccess(role = role, accessLevel = accessLevel)
}

private fun String?.toAccessLevel(): AccessLevel {
    val normalized = this?.trim()?.replace(" ", "")?.uppercase() ?: return AccessLevel.EMPLOYEE
    return AccessLevel.entries.firstOrNull { it.name == normalized } ?: AccessLevel.EMPLOYEE
}
