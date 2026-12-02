package domain.model

import kotlinx.datetime.LocalDateTime

internal data class TaskData(
    val building: String,
    val category: String,
    val categoryColor: String,
    val commercial: Boolean,
    val contacts: List<String>,
    val dateCreate: LocalDateTime?,
    val description: String,
    val id: Int,
    val initiator: String,
    val reopenCount: Int,
    val service: String,
    val status: String,
    val statuses: Statuses,
    val title: String
)
