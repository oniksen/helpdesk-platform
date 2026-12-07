package presentation.list.viewmodel

import AppException
import AppNavigator
import BaseViewModel
import ErrorTextMapper
import data.repository.TasksRepository
import domain.intent.list.TasksPageIntent
import domain.model.Filters
import domain.model.Order
import domain.model.Sort
import domain.model.SortParam
import domain.model.TaskModel
import domain.model.TasksPage
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_critical_list
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.number
import navigation.TaskDetailsRoute
import presentation.TasksSelectionStore
import presentation.list.effect.TasksPageEffect
import presentation.list.state.TasksPageState
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class TasksPageViewModel(
    private val tasksRepository: TasksRepository,
    private val navigator: AppNavigator,
    errorTextMapper: ErrorTextMapper,
    private val selectionStore: TasksSelectionStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
): BaseViewModel<TasksPageState, TasksPageEffect>(TasksPageState(), errorTextMapper) {
    /** Кэш самих объектов. */
    private val entityCache: MutableMap<Long, TaskModel> = HashMap()
    private val filterCache: MutableMap<Int, MutableList<Long>> = HashMap()
    private val _currentPage = MutableStateFlow(1)
    private val lastShownErrorMessage = MutableStateFlow<String?>(null)
    private var pollingJob: Job? = null

    init {
        scope.launch {
            selectionStore.selectedTaskId.collect { selectedTaskId ->
                updateState { copy(selectedTaskId = selectedTaskId) }
            }
        }
        pollingJob = scope.launch(start = CoroutineStart.LAZY) {
            tasksRepository.loadTasksMeta().getResultOrSendEffect { error -> onTasksMetaError(error) }

            _currentPage.flatMapLatest { page ->
                flow {
                    while(currentCoroutineContext().isActive) {
                        emit(page)
                        delay(5_000.milliseconds)
                    }
                }
            }.collect { page ->
                loadPage(
                    page = page,
                    filters = Filters(buildings = listOf(5)),
                    sort = Sort(SortParam.DateLastChanged, Order.DESC)
                )
            }
        }
        pollingJob?.start()
    }

    fun sendIntent(intent: TasksPageIntent) {
        when (intent) {
            is TasksPageIntent.OpenDetailsPage -> openDetailsPage(intent.id)
            TasksPageIntent.CancelJobs -> cancelScope()
            is TasksPageIntent.LastVisibleIndexChanged -> emitNewPage(intent.index)
        }
    }

    private fun openDetailsPage(id: Int) {
        selectionStore.select(id)
        navigator.navigate(TaskDetailsRoute(id))
    }

    private fun emitNewPage(lastIndex: Int) {
        // Если индекс на текущей странице < порогового значения, не должны подгружать следующую страницу. Иначе должны.
        val nextPageIndex = if (
            (lastIndex % TasksRepository.DEFAULT_PAGE_SIZE) < (TasksRepository.DEFAULT_PAGE_SIZE - PAGE_THRESHOLD)
        ) 0 else 1
        val currentPage = lastIndex / 10 + 1 + nextPageIndex

        _currentPage.value = currentPage
    }

    private fun loadPage(page: Int, filters: Filters, sort: Sort) {
        scope.launch(dispatcher) {
            tasksRepository.loadPage(
                page = page,
                filters = filters,
                sort = sort,
            )
                .getResultOrSendEffect { error -> onPageLoadCriticalError(error) }
                ?.let { result ->
                    // Поздний успешный ответ не должен стирать критическую ошибку.
                    if (uiState.value.listCriticalError != null) return@let

                    lastShownErrorMessage.value = null
                    onDataLoaded(filters, page, result)
                    val filterHash = filters.hashCode()
                    val actualListIds = filterCache[filterHash] ?: emptyList()
                    val actualEntities = actualListIds.mapNotNull { entityCache[it] }

                    updateState {
                        copy(
                            currentList = actualEntities,
                            hasNextPage = result.pagination.hasNext,
                            listCriticalError = null,
                        )
                    }
                }
        }
    }

    private suspend fun onPageLoadCriticalError(error: AppException) {
        if (uiState.value.listCriticalError != null) return

        showSnackBar(error.toUserMessage())

        // TasksException не исправляются повторным запросом, поэтому полинг отключаем.
        if (error is AppException.TasksException) {
            pollingJob?.cancel()
            val criticalMessage = userMessageOf(Res.string.tasks_error_critical_list.key)
            updateState {
                copy(listCriticalError = criticalMessage)
            }
        }
    }

    private suspend fun onTasksMetaError(error: AppException) {
        showSnackBar(error.toUserMessage())
    }

    private fun showSnackBar(message: String) {
        val previous = lastShownErrorMessage.value
        if (previous == message) return
        if (!lastShownErrorMessage.compareAndSet(previous, message)) return

        updateEffect {
            TasksPageEffect.ShowSnackBar(message = message)
        }
    }

    /** Обновить данные в кэше. */
    private fun onDataLoaded(filters: Filters, page: Int, rawData: TasksPage) {
        val filtersHash = filters.hashCode()

        rawData.data.forEach {
            entityCache[it.id.toLong()] = TaskModel(
                id = it.id.toLong(),
                title = it.title,
                service = it.service,
                dateCreate = formatTaskDate(it.dateCreate),
                description = it.description,
                building = it.building,
                status = it.status,
                category = it.category,
                categoryColor = it.categoryColor,
            )
        }

        if (page == 1) {
            filterCache[filtersHash] = rawData.data.map { it.id.toLong() }.toMutableList()
        } else {
            val currentListIds = filterCache[filtersHash] ?: mutableListOf()
            val newPageIds = rawData.data.map { it.id.toLong() }

            // Merge
            currentListIds.removeAll(newPageIds)
            currentListIds.addAll(newPageIds)

            filterCache[filtersHash] = currentListIds
        }
    }

    private fun cancelScope() {
        scope.cancel()
    }

    private fun formatTaskDate(value: kotlinx.datetime.LocalDateTime?): String {
        if (value == null) return "Не указано"
        val currentYear = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year
        val day = value.day.toString().padStart(2, '0')
        val month = value.month.number.toString().padStart(2, '0')
        return if (value.year == currentYear) "$day.$month" else "$day.$month.${value.year}"
    }

    private companion object {
        const val PAGE_THRESHOLD = 3
    }
}
