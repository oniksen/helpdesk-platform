package presentation.list.state

import domain.model.TaskModel

internal data class TasksPageState(
    val loading: Boolean = false,
    val currentList: List<TaskModel> = emptyList(),
    val hasNextPage: Boolean = false,
    val listCriticalError: String? = null,
    val selectedTaskId: Int? = null,
)
