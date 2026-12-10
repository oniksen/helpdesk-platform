package access

import user.AccessLevel
import user.UserAccess
import user.UserRole

/** Политика доступа к возможностям приложения по роли и уровню (аддитивно). */
object AccessPolicy {

    private data class FeatureAccess(
        val roles: Set<UserRole> = emptySet(),
        val levels: Set<AccessLevel> = emptySet(),
    )

    private val ALL_DIRECTORS_ROLES = setOf(
        UserRole.DEPARTMENT_HEAD,
        UserRole.COMPANY_DIRECTOR,
        UserRole.HOLDING_DIRECTOR,
    )

    private val ALL_DIRECTORS_LEVELS = setOf(
        AccessLevel.DEPARTMENT_HEAD,
        AccessLevel.COMPANY_DIRECTOR,
        AccessLevel.HOLDING_DIRECTOR,
    )

    private val STAFF = setOf(UserRole.MANAGER, UserRole.DISPATCHER)

    private val FEATURES: Map<UiFeature, FeatureAccess> = mapOf(
        UiFeature.CloseTask to FeatureAccess(roles = STAFF),
        UiFeature.ToManagerCheck to FeatureAccess(
            roles = setOf(UserRole.DEPARTMENT_HEAD, UserRole.COMPANY_DIRECTOR),
            levels = setOf(AccessLevel.DEPARTMENT_HEAD, AccessLevel.COMPANY_DIRECTOR),
        ),
        UiFeature.RejectTask to FeatureAccess(
            roles = STAFF + UserRole.HOLDING_DIRECTOR,
            levels = setOf(AccessLevel.HOLDING_DIRECTOR),
        ),
        UiFeature.ReworkTask to FeatureAccess(
            roles = STAFF + ALL_DIRECTORS_ROLES,
            levels = ALL_DIRECTORS_LEVELS,
        ),
        UiFeature.EscalationTask to FeatureAccess(
            roles = STAFF + ALL_DIRECTORS_ROLES,
            levels = ALL_DIRECTORS_LEVELS,
        ),
        UiFeature.ChangeCommercial to FeatureAccess(
            roles = STAFF + UserRole.DEPARTMENT_HEAD + UserRole.COMPANY_DIRECTOR,
            levels = setOf(AccessLevel.DEPARTMENT_HEAD, AccessLevel.COMPANY_DIRECTOR),
        ),
        UiFeature.EmployeeManagement to FeatureAccess(
            roles = STAFF + ALL_DIRECTORS_ROLES,
            levels = ALL_DIRECTORS_LEVELS,
        ),
        UiFeature.ReopenTask to FeatureAccess(
            roles = STAFF + ALL_DIRECTORS_ROLES,
            levels = ALL_DIRECTORS_LEVELS,
        ),
    )

    fun canAccess(feature: UiFeature, access: UserAccess): Boolean {
        val rule = FEATURES[feature] ?: return false
        return access.role in rule.roles || access.accessLevel in rule.levels
    }
}
