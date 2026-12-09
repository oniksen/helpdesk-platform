package domain.policy

import domain.model.TaskAction
import domain.model.TaskDetails
import domain.model.TaskStatus
import user.AccessLevel
import user.UserAccess
import user.UserRole

/**
 * Клиентская политика доступности действий задачи.
 *
 * Правила аддитивные: действие доступно, если подходит роль или уровень доступа.
 * Политика нужна только для отображения — источник истины остаётся на сервере.
 */
internal object TaskActionPolicy {

    fun availableActions(task: TaskDetails, access: UserAccess): List<TaskAction> {
        val status = task.status?.let(::TaskStatus) ?: return emptyList()
        if (status !in KNOWN_STATUSES) return emptyList()
        return RULES
            .filter { rule -> rule.matches(access) && rule.matches(status) }
            .map { it.action }
    }

    private class Rule(
        val action: TaskAction,
        private val roles: Set<UserRole> = emptySet(),
        private val levels: Set<AccessLevel> = emptySet(),
        private val allowedStatuses: Set<TaskStatus>? = null,
        private val excludedStatuses: Set<TaskStatus> = emptySet(),
    ) {
        fun matches(access: UserAccess): Boolean =
            access.role in roles || access.accessLevel in levels

        fun matches(status: TaskStatus): Boolean =
            (allowedStatuses == null || status in allowedStatuses) && status !in excludedStatuses
    }

    private val STAFF = setOf(UserRole.MANAGER, UserRole.DISPATCHER)
    private val DIRECTORS = setOf(
        AccessLevel.DEPARTMENT_HEAD,
        AccessLevel.COMPANY_DIRECTOR,
        AccessLevel.HOLDING_DIRECTOR,
    )
    private val TERMINAL_STATUSES = setOf(TaskStatus.CLOSED, TaskStatus.REJECTED)

    private val RULES = listOf(
        Rule(
            action = TaskAction.Close,
            roles = STAFF,
            allowedStatuses = setOf(TaskStatus.REQUIRE_CHECK),
        ),
        Rule(
            action = TaskAction.SubmitForCheck,
            levels = setOf(AccessLevel.DEPARTMENT_HEAD, AccessLevel.COMPANY_DIRECTOR),
            excludedStatuses = TERMINAL_STATUSES + TaskStatus.REQUIRE_CHECK,
        ),
        Rule(
            action = TaskAction.Reject,
            roles = STAFF,
            levels = setOf(AccessLevel.HOLDING_DIRECTOR),
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Rework,
            roles = STAFF,
            levels = DIRECTORS,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Escalate,
            roles = STAFF,
            levels = DIRECTORS,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Commercialize,
            roles = STAFF,
            levels = setOf(AccessLevel.DEPARTMENT_HEAD, AccessLevel.COMPANY_DIRECTOR),
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.AssignEmployees,
            roles = STAFF,
            levels = DIRECTORS,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Reopen,
            roles = STAFF,
            levels = DIRECTORS,
            allowedStatuses = setOf(TaskStatus.CLOSED),
        ),
    )

    private val KNOWN_STATUSES = setOf(
        TaskStatus.CREATED,
        TaskStatus.ACCEPTED,
        TaskStatus.APPOINTED,
        TaskStatus.AWAIT_PROVISION,
        TaskStatus.REQUIRE_CONFIRM,
        TaskStatus.REQUIRE_CHECK,
        TaskStatus.REWORKED,
        TaskStatus.REJECTED,
        TaskStatus.COMPLETED,
        TaskStatus.CLOSED,
    )
}
