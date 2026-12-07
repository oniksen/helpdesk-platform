package presentation.list.effect

internal sealed class TasksPageEffect {
    data class ShowSnackBar(val message: String) : TasksPageEffect()
}
