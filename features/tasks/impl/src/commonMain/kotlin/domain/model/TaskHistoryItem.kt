package domain.model

/** Запись истории изменения задачи. */
internal data class TaskHistoryItem(
    val userId: Int?,
    val assigned: List<String>,
    val inProgress: List<String>,
    val completed: List<String>,
)
