package domain.model

internal data class TasksMeta(
    val statuses: Map<String, String> = emptyMap(),
    val categories: Map<String, CategoryMeta> = emptyMap(),
    val buildings: Map<String, String> = emptyMap(),
    val services: Map<String, String> = emptyMap(),
) {
    companion object {
        val EMPTY = TasksMeta()
    }
}
