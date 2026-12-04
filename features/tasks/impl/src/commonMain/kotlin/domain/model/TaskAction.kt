package domain.model

/** Действие над задачей, доступное из карточки деталей и FAB-меню. */
internal sealed interface TaskAction {
    data object Complete : TaskAction
    data object Cancel : TaskAction
    data object Escalate : TaskAction
    data object Rework : TaskAction
    data object Commercialize : TaskAction
    data object AssignEmployee : TaskAction
}
