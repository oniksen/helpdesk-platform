package domain.model

/** Подробная информация о задаче. */
internal data class TaskDetails(
    val id: Int,
    val title: String,
    val description: String,
    val dateCreate: String?,
    val dateClose: String?,
    val serviceId: Int,
    val initiator: String,
    val contacts: List<String>,
    val building: Int?,
    val floor: String?,
    val room: String?,
    val status: String?,
    val commercial: Boolean,
    val category: String,
    val statuses: Statuses,
    val history: List<TaskHistoryItem>,
    val reopen: TaskCounters,
    val rework: TaskCounters,
    val reject: TaskCounters,
)
