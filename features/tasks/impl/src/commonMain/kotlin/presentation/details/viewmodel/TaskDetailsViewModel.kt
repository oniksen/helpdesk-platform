package presentation.details.viewmodel

import AppNavigator
import BaseViewModel
import ErrorTextMapper
import NetworkResult
import data.repository.TasksRepository
import data.repository.UsersRepository
import domain.intent.details.TaskDetailsIntent
import domain.model.ServiceUser
import domain.model.TaskAction
import domain.model.TaskActionResult
import domain.model.TaskDetails
import domain.model.TasksMeta
import domain.usecase.TaskActionsUseCase
import domain.usecase.buildTaskTimeline
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import presentation.TasksSelectionStore
import presentation.details.effect.TaskDetailsEffect
import presentation.details.state.TaskDetailsState

internal class TaskDetailsViewModel(
    private val taskId: Int,
    private val tasksRepository: TasksRepository,
    private val usersRepository: UsersRepository,
    private val actionsUseCase: TaskActionsUseCase,
    private val selectionStore: TasksSelectionStore,
    private val navigator: AppNavigator,
    errorTextMapper: ErrorTextMapper,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseViewModel<TaskDetailsState, TaskDetailsEffect>(TaskDetailsState(), errorTextMapper) {

    init {
        // Выбор сохраняется и после возврата назад: список продолжает выделять задачу.
        selectionStore.select(taskId)
        load()
    }

    fun sendIntent(intent: TaskDetailsIntent) {
        when (intent) {
            TaskDetailsIntent.Load,
            TaskDetailsIntent.Retry,
            -> load()

            TaskDetailsIntent.Back -> {
                navigator.popBackStack()
                updateEffect { TaskDetailsEffect.NavigateBack }
            }
            TaskDetailsIntent.OpenDiscussion,
            TaskDetailsIntent.ChangeInfo,
            -> showInDevelopment()

            is TaskDetailsIntent.Action -> handleAction(intent.action)
        }
    }

    private fun load() {
        scope.launch(dispatcher) {
            updateState { copy(loading = true, error = null) }
            val meta = loadMeta()
            when (val result = tasksRepository.loadTaskDetails(taskId)) {
                is NetworkResult.Error -> {
                    val message = result.exception.toUserMessage()
                    updateState { copy(loading = false, details = null, error = message) }
                    updateEffect { TaskDetailsEffect.ShowSnackBar(message) }
                }
                is NetworkResult.Success -> {
                    val details = result.data
                    val users = loadUsers(details)
                    updateState {
                        copy(
                            loading = false,
                            details = details,
                            meta = meta,
                            assignee = resolveAssignee(details, users),
                            serviceUsers = users,
                            timeline = buildTaskTimeline(details, meta),
                            error = null,
                        )
                    }
                }
            }
        }
    }

    /** Метаданные не критичны: при ошибке показываем snackbar и работаем с пустым справочником. */
    private suspend fun loadMeta(): TasksMeta =
        when (val result = tasksRepository.loadTasksMeta()) {
            is NetworkResult.Success -> result.data
            is NetworkResult.Error -> {
                val message = result.exception.toUserMessage()
                updateEffect { TaskDetailsEffect.ShowSnackBar(message) }
                TasksMeta.EMPTY
            }
        }

    /** Ошибка пользователей не скрывает детали: показываем snackbar и оставляем их пустыми. */
    private suspend fun loadUsers(details: TaskDetails): List<ServiceUser> {
        if (details.serviceId <= 0) return emptyList()
        return when (val result = usersRepository.loadUsersByService(details.serviceId)) {
            is NetworkResult.Success -> result.data
            is NetworkResult.Error -> {
                val message = result.exception.toUserMessage()
                updateEffect { TaskDetailsEffect.ShowSnackBar(message) }
                emptyList()
            }
        }
    }

    private fun handleAction(action: TaskAction) {
        scope.launch(dispatcher) {
            when (val result = actionsUseCase.execute(action)) {
                is TaskActionResult.Success -> showInDevelopment()
                is TaskActionResult.Error -> updateEffect {
                    TaskDetailsEffect.ShowSnackBar(result.message)
                }
            }
        }
    }

    private fun showInDevelopment() {
        updateEffect { TaskDetailsEffect.ShowSnackBar(IN_DEVELOPMENT_MESSAGE) }
    }

    private fun resolveAssignee(details: TaskDetails, users: List<ServiceUser>): ServiceUser? {
        val candidates = buildList {
            addAll(details.statuses.inProgressUsersDto)
            addAll(details.statuses.assignedUsersDto)
            addAll(details.statuses.completedUsersDto)
            // В истории `assigned` содержит метки времени, а id пользователя — `user_id`.
            addAll(details.history.mapNotNull { it.userId })
        }
        for (id in candidates) {
            val user = users.firstOrNull { it.id == id }
            if (user != null) return user
        }
        return null
    }

    private companion object {
        const val IN_DEVELOPMENT_MESSAGE = "В разработке"
    }
}
