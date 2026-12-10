package domain.policy

import access.AccessPolicy
import access.UiFeature
import domain.model.TaskAction
import domain.model.TaskDetails
import domain.model.TaskStatus
import user.UserAccess

/**
 * Клиентская политика доступности действий задачи.
 *
 * Права (роль/уровень) проверяются через [AccessPolicy]; здесь остаются только
 * правила статусов и порядок действий. Политика нужна только для отображения —
 * источник истины остаётся на сервере.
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
        val feature: UiFeature,
        private val allowedStatuses: Set<TaskStatus>? = null,
        private val excludedStatuses: Set<TaskStatus> = emptySet(),
    ) {
        fun matches(access: UserAccess): Boolean = AccessPolicy.canAccess(feature, access)

        fun matches(status: TaskStatus): Boolean =
            (allowedStatuses == null || status in allowedStatuses) && status !in excludedStatuses
    }

    private val TERMINAL_STATUSES = setOf(TaskStatus.CLOSED, TaskStatus.REJECTED)

    private val RULES = listOf(
        Rule(
            action = TaskAction.Close,
            feature = UiFeature.CloseTask,
            allowedStatuses = setOf(TaskStatus.REQUIRE_CHECK),
        ),
        Rule(
            action = TaskAction.SubmitForCheck,
            feature = UiFeature.ToManagerCheck,
            excludedStatuses = TERMINAL_STATUSES + TaskStatus.REQUIRE_CHECK,
        ),
        Rule(
            action = TaskAction.Reject,
            feature = UiFeature.RejectTask,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Rework,
            feature = UiFeature.ReworkTask,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Escalate,
            feature = UiFeature.EscalationTask,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Commercialize,
            feature = UiFeature.ChangeCommercial,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.AssignEmployees,
            feature = UiFeature.EmployeeManagement,
            excludedStatuses = TERMINAL_STATUSES,
        ),
        Rule(
            action = TaskAction.Reopen,
            feature = UiFeature.ReopenTask,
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
