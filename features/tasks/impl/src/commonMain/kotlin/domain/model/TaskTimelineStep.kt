package domain.model

internal enum class TaskTimelineStepState { Completed, Current, Pending }

internal data class TaskTimelineStep(
    val name: String,
    val timestamp: String?,
    val state: TaskTimelineStepState,
)
