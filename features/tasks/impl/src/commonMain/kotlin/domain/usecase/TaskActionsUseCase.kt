package domain.usecase

import domain.model.TaskAction
import domain.model.TaskActionResult

internal class TaskActionsUseCase {
    suspend fun execute(action: TaskAction): TaskActionResult = TaskActionResult.Success
}