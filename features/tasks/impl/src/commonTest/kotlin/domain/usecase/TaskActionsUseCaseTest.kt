package domain.usecase

import AppException.TasksException.ActionFailed
import NetworkResult
import data.repository.TaskActionsRepository
import domain.model.TaskActionRequest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import user.AccessLevel
import user.UserAccess
import user.UserData
import user.UserRole

internal class TaskActionsUseCaseTest {

    @Test
    fun `passes current user id and request to repository`() = runTest {
        val repository = FakeRepository(NetworkResult.Success(Unit))
        val request = TaskActionRequest.Escalate(serviceId = 18)
        val useCase = TaskActionsUseCase(repository) { user(id = USER_ID) }

        useCase.execute(taskId = TASK_ID, request = request)

        assertEquals(TASK_ID, repository.taskId, "ID задачи должен уйти в репозиторий")
        assertEquals(USER_ID, repository.initiatorId, "ID авторизованного пользователя подставляет use case")
        assertEquals(request, repository.request, "Запрос должен уйти в репозиторий без изменений")
    }

    @Test
    fun `returns repository error as is`() = runTest {
        val error = ActionFailed(code = "unknown_task")
        val useCase = TaskActionsUseCase(
            repository = FakeRepository(NetworkResult.Error(error)),
            currentUser = { user(id = USER_ID) },
        )

        val result = useCase.execute(taskId = TASK_ID, request = TaskActionRequest.SubmitForCheck)

        assertIs<NetworkResult.Error>(result, "Ошибка репозитория должна вернуться как есть: $result")
        assertEquals(error, result.exception, "Ошибка не должна подменяться")
    }

    private class FakeRepository(
        private val result: NetworkResult<Unit>,
    ) : TaskActionsRepository {
        var taskId: Int? = null
        var initiatorId: Int? = null
        var request: TaskActionRequest? = null

        override suspend fun execute(
            taskId: Int,
            initiatorId: Int,
            request: TaskActionRequest,
        ): NetworkResult<Unit> {
            this.taskId = taskId
            this.initiatorId = initiatorId
            this.request = request
            return result
        }
    }

    private companion object {
        const val TASK_ID = 6936
        const val USER_ID = 42

        fun user(id: Int): UserData = UserData(
            id = id,
            name = "Иван",
            lastName = null,
            patronymic = null,
            email = "user@example.com",
            access = UserAccess(role = UserRole.EMPLOYEE, accessLevel = AccessLevel.EMPLOYEE),
            buildings = emptyList(),
            services = emptyList(),
        )
    }
}
