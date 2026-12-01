package domain.model

/** Запись истории изменения задачи. */
internal data class TaskHistoryItem(
    val userId: Int?,
    val assigned: List<Int>,
    val inProgress: List<String>,
    val completed: List<String>,
)
