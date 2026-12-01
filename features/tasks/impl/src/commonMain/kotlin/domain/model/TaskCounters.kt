package domain.model

/** Количество повторов операции и их временные метки. */
internal data class TaskCounters(
    val count: Int,
    val history: List<String>,
)
