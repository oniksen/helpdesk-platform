package data.repository

import NetworkResult
import domain.model.TaskActionRequest

/** Вызов серверного API действий над задачей. */
internal interface TaskActionsRepository {
    suspend fun execute(
        taskId: Int,
        initiatorId: Int,
        request: TaskActionRequest,
    ): NetworkResult<Unit>
}
