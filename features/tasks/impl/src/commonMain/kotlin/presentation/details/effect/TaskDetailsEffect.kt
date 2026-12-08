package presentation.details.effect

internal sealed class TaskDetailsEffect {
    data class ShowSnackBar(val message: String) : TaskDetailsEffect()
    data class ShowSnackBarWithRetryAction(val message: String) : TaskDetailsEffect()
    data object NavigateBack : TaskDetailsEffect()
}
