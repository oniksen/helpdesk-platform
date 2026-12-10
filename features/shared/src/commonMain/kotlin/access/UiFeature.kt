package access

/** Возможность приложения, доступ к которой проверяется по роли и уровню. */
enum class UiFeature {
    CloseTask,
    ToManagerCheck,
    RejectTask,
    ReworkTask,
    EscalationTask,
    ChangeCommercial,
    EmployeeManagement,
    ReopenTask,
}
