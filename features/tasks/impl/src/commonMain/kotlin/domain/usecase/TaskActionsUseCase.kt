package domain.usecase

import domain.model.TaskAction
import domain.model.TaskActionResult

/** Заглушка выполнения действия над задачей. */
internal class TaskActionsUseCase {
    suspend fun execute(action: TaskAction): TaskActionResult =
        when (action) {
            TaskAction.Complete,
            TaskAction.Cancel,
            TaskAction.Escalate,
            TaskAction.Rework,
            TaskAction.Commercialize,
            TaskAction.AssignEmployee,
            -> TaskActionResult.Success
        }
}
