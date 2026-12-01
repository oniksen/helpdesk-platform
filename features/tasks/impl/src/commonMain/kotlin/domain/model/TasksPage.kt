package domain.model

internal data class TasksPage(
    val data: List<TaskData>,
    val pagination: Pagination,
)