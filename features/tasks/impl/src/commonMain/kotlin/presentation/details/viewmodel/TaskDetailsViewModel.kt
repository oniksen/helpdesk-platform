package presentation.details.viewmodel

import AppException
import AppNavigator
import BaseViewModel
import ErrorTextMapper
import NetworkResult
import data.repository.TasksRepository
import data.repository.UsersRepository
import domain.model.TaskDetails
import domain.intent.details.TaskDetailsIntent
import domain.model.ServiceUser
import domain.model.TaskAction
import domain.model.TasksMeta
import domain.usecase.TaskActionsUseCase
import domain.usecase.buildTaskTimeline
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import presentation.details.effect.TaskDetailsEffect
import presentation.details.state.TaskDetailsState

internal class TaskDetailsViewModel(
    private val taskId: Int,
    private val tasksRepository: TasksRepository,
    private val usersRepository: UsersRepository,
    private val actionsUseCase: TaskActionsUseCase,
    private val navigator: AppNavigator,
    errorTextMapper: ErrorTextMapper,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseViewModel<TaskDetailsState, TaskDetailsEffect>(TaskDetailsState(), errorTextMapper) {

    init {
        load()
    }

    fun sendIntent(intent: TaskDetailsIntent) {
        when (intent) {
            TaskDetailsIntent.Load -> load()
            TaskDetailsIntent.Retry -> load()
            TaskDetailsIntent.Back -> updateEffect { TaskDetailsEffect.NavigateBack }
            TaskDetailsIntent.OpenDiscussion -> updateEffect { TaskDetailsEffect.ShowSnackBar("В разработке") }
            TaskDetailsIntent.ChangeInfo -> updateEffect { TaskDetailsEffect.ShowSnackBar("В разработке") }
            is TaskDetailsIntent.Action -> updateEffect { TaskDetailsEffect.ShowSnackBar("В разработке") }
        }
    }

    private fun load() {
        scope.launch(dispatcher) {
            updateState { copy(loading = true, error = null) }
            val metaResult = tasksRepository.loadTasksMeta()
            val meta = when (metaResult) {
                is NetworkResult.Success -> metaResult.data
                is NetworkResult.Error -> {
                    // ignore meta error, use EMPTY
                    TasksMeta.EMPTY
                }
            }
            val detailsResult = tasksRepository.loadTaskDetails(taskId)
            when (detailsResult) {
                is NetworkResult.Error -> {
                    val msg = detailsResult.exception.message ?: "Ошибка"
                    updateState { copy(loading = false, error = msg) }
                    updateEffect { TaskDetailsEffect.ShowSnackBar(msg) }
                    return@launch
                }
                is NetworkResult.Success -> {
                    val details = detailsResult.data
                    var users: List<ServiceUser> = emptyList()
                    if (details.serviceId > 0) {
                        val usersResult = usersRepository.loadUsersByService(details.serviceId)
                        when (usersResult) {
                            is NetworkResult.Success -> users = usersResult.data
                            is NetworkResult.Error -> {
                                updateEffect { TaskDetailsEffect.ShowSnackBar(usersResult.exception.message ?: "Ошибка") }
                            }
                        }
                    }
                    val assignee = resolveAssignee(details, users)
                    val timeline = buildTaskTimeline(details, meta)
                    updateState {
                        copy(
                            loading = false,
                            details = details,
                            meta = meta,
                            assignee = assignee,
                            serviceUsers = users,
                            timeline = timeline,
                            error = null,
                        )
                    }
                }
            }
        }
    }

    private fun resolveAssignee(details: TaskDetails, users: List<ServiceUser>): ServiceUser? {
        val candidates = buildList {
            addAll(details.statuses.inProgressUsersDto)
            addAll(details.statuses.assignedUsersDto)
            addAll(details.history.flatMap { it.assigned })
        }
        for (id in candidates) {
            val user = users.firstOrNull { it.id == id }
            if (user != null) return user
        }
        return null
    }
}