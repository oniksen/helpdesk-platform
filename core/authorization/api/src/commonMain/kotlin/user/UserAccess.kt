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
 * Неизвестный, пустой или устаревший уровень доступа не роняет разбор и даёт
 * [AccessLevel.EMPLOYEE].
 */
fun resolveUserAccess(
    groups: List<Int>,
    rawAccessLevel: String?,
): UserAccess = UserAccess(
    role = when {
        groups.contains(DISPATCHER_GROUP_ID) -> UserRole.DISPATCHER
        groups.contains(MANAGER_GROUP_ID) -> UserRole.MANAGER
        else -> UserRole.EMPLOYEE
    },
    accessLevel = rawAccessLevel.toAccessLevel(),
)

private fun String?.toAccessLevel(): AccessLevel {
    val normalized = this?.trim()?.replace(" ", "")?.uppercase() ?: return AccessLevel.EMPLOYEE
    return AccessLevel.entries.firstOrNull { it.name == normalized } ?: AccessLevel.EMPLOYEE
}
