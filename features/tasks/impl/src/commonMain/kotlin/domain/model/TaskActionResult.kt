package domain.model

internal sealed interface TaskActionResult {
    data object Success : TaskActionResult
    data class Error(val message: String) : TaskActionResult
}
