package domain.model

internal sealed interface TaskAction {
    data object Complete : TaskAction
}