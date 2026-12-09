package domain.usecase

import NetworkResult
import data.repository.TaskActionsRepository
import domain.model.TaskActionRequest
import user.UserData

/** Выполнение действия над задачей от имени авторизованного пользователя. */
internal class TaskActionsUseCase(
    private val repository: TaskActionsRepository,
    private val currentUser: () -> UserData,
) {
    suspend fun execute(taskId: Int, request: TaskActionRequest): NetworkResult<Unit> =
        repository.execute(
            taskId = taskId,
            initiatorId = currentUser().id,
            request = request,
        )
}
