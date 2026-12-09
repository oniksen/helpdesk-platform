package presentation.details.state

import domain.model.ServiceUser
import domain.model.TaskAction
import domain.model.TaskDetails
import domain.model.TaskTimelineStep
import domain.model.TasksMeta
import kotlinx.datetime.LocalDateTime

internal data class TaskDetailsState(
    val loading: Boolean = true,
    val details: TaskDetails? = null,
    val meta: TasksMeta = TasksMeta.EMPTY,
    val assignee: ServiceUser? = null,
    val serviceUsers: List<ServiceUser> = emptyList(),
    val timeline: List<TaskTimelineStep> = emptyList(),
    val availableActions: List<TaskAction> = emptyList(),
    val lastUpdatedAt: LocalDateTime? = null,
    val error: String? = null,
)
