package domain.model

/** Действие над задачей, доступное из карточки деталей и FAB-меню. */
internal enum class TaskAction {
    Close,
    SubmitForCheck,
    Reject,
    Rework,
    Escalate,
    Commercialize,
    AssignEmployees,
    Reopen,
}
