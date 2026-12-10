package domain.model

/** Запрос на выполнение действия над задачей. */
internal sealed interface TaskActionRequest {
    data class Close(val comment: String? = null) : TaskActionRequest
    data object SubmitForCheck : TaskActionRequest
    data class Reject(val reason: String? = null) : TaskActionRequest
    data class Rework(val reason: String? = null) : TaskActionRequest
    data class Escalate(val serviceId: Int) : TaskActionRequest
    data class Commercialize(val commercial: Boolean) : TaskActionRequest
    data class AssignEmployees(
        val assignedUsers: List<Int>,
        val inProgressUsers: List<Int>,
        val completedUsers: List<Int>,
    ) : TaskActionRequest

    data class Reopen(val reason: String? = null) : TaskActionRequest
}
