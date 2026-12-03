package domain.model

internal data class TaskModel(
    val id: Long,
    val title: String,
    val description: String,
    val service: String,
    val dateCreate: String,
    val building: String,
    val status: String,
    val category: String = "Текущая",
    val categoryColor: String = "#FFA500",
)
