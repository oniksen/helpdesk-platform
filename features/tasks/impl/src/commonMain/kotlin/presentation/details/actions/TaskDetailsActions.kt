package presentation.details.actions

import domain.model.TaskAction

/** Колбэки экрана деталей задачи. */
internal data class TaskDetailsActions(
    val onBack: () -> Unit = {},
    val onOpenDiscussion: () -> Unit = {},
    val onChangeInfo: () -> Unit = {},
    val onAction: (TaskAction) -> Unit = {},
    val onRetry: () -> Unit = {},
)
