package presentation.viewmodel

import AppException
import AppNavigator
import NetworkResult
import androidx.navigation3.runtime.NavKey
import data.repository.TasksRepository
import domain.intent.TasksPageIntent
import domain.model.Filters
import domain.model.Pagination
import domain.model.Sort
import domain.model.Statuses
import domain.model.TaskData
import domain.model.TaskDetails
import domain.model.TasksMeta
import domain.model.TasksPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import presentation.effect.TasksPageEffect
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class TasksPageViewModelTest {

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `shows a friendly message for a server error`(): TestResult = runViewModelTest(
        repository = FakeTasksRepository { _, _ ->
            NetworkResult.Error(AppException.Network.ServerError(500, "Ошибка сервера: 500"))
        },
    ) { viewModel, repository ->
        val effects = collectEffects(viewModel)
        runCurrent()

        assertEquals(
            listOf("Сервис временно недоступен"),
            effects.filterIsInstance<TasksPageEffect.ShowSnackBar>().map { it.message },
            "Snackbar не должен показывать технический текст ошибки",
        )
    }

    @Test
    fun `does not repeat the same snackbar while the error persists`(): TestResult = runViewModelTest(
        repository = FakeTasksRepository { _, _ ->
            NetworkResult.Error(AppException.Network.NoInternet())
        },
    ) { viewModel, repository ->
        val effects = collectEffects(viewModel)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()

        assertEquals(
            1,
            effects.filterIsInstance<TasksPageEffect.ShowSnackBar>().size,
            "Одинаковая ошибка при polling не должна повторять snackbar",
        )
    }

    @Test
    fun `stops polling after a critical list error`(): TestResult = runViewModelTest(
        repository = FakeTasksRepository { _, _ ->
            NetworkResult.Error(AppException.TasksException.ListIncorrectProp())
        },
    ) { viewModel, repository ->
        runCurrent()

        assertNotNull(viewModel.uiState.value.listError, "Критическая ошибка должна попасть в состояние")
        val callsAfterError = repository.requestedPages.size

        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(
            callsAfterError,
            repository.requestedPages.size,
            "После критической ошибки polling не должен повторять запросы",
        )
    }

    @Test
    fun `sets the critical error when a later page fails with 400`(): TestResult = runViewModelTest(
        repository = FakeTasksRepository { page, _ ->
            if (page == 1) {
                NetworkResult.Success(tasksPage(page))
            } else {
                NetworkResult.Error(AppException.TasksException.ListIncorrectPaginationProp())
            }
        },
    ) { viewModel, repository ->
        runCurrent()

        viewModel.sendIntent(TasksPageIntent.LastVisibleIndexChanged(LAST_INDEX_OF_FIRST_PAGE))
        runCurrent()

        assertNotNull(viewModel.uiState.value.listError, "400 на второй странице должен включать предупреждение")
        val callsAfterError = repository.requestedPages.size

        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(
            callsAfterError,
            repository.requestedPages.size,
            "После 400 на любой странице polling должен остановиться",
        )
    }

    @Test
    fun `keeps loaded tasks when the next page fails with a network error`(): TestResult = runViewModelTest(
        repository = FakeTasksRepository { page, _ ->
            if (page == 1) {
                NetworkResult.Success(tasksPage(page))
            } else {
                NetworkResult.Error(AppException.Network.NoInternet())
            }
        },
    ) { viewModel, repository ->
        val effects = collectEffects(viewModel)
        runCurrent()

        viewModel.sendIntent(TasksPageIntent.LastVisibleIndexChanged(LAST_INDEX_OF_FIRST_PAGE))
        runCurrent()

        assertEquals(10, viewModel.uiState.value.currentList.size, "Загруженные задачи должны остаться")
        assertNull(viewModel.uiState.value.listError, "Некритичная ошибка не должна включать предупреждение")
        assertTrue(
            effects.filterIsInstance<TasksPageEffect.ShowSnackBar>()
                .any { it.message == "Нет подключения к интернету" },
            "Некритичная ошибка должна показываться snackbar",
        )
    }

    @Test
    fun `does not stop polling when the list is successfully empty`(): TestResult = runViewModelTest(
        repository = FakeTasksRepository { page, _ ->
            NetworkResult.Success(emptyTasksPage(page))
        },
    ) { viewModel, repository ->
        val effects = collectEffects(viewModel)
        runCurrent()

        assertNull(viewModel.uiState.value.listError, "Пустой список не является ошибкой")
        assertTrue(effects.isEmpty(), "Пустой список не должен показывать snackbar")
        val callsAfterFirstPage = repository.requestedPages.size

        advanceTimeBy(5_000)
        runCurrent()

        assertTrue(
            repository.requestedPages.size > callsAfterFirstPage,
            "Для пустого списка polling должен продолжаться",
        )
    }

    private fun runViewModelTest(
        repository: FakeTasksRepository,
        block: suspend TestScope.(TasksPageViewModel, FakeTasksRepository) -> Unit,
    ): TestResult = runTest {
        val viewModel = createViewModel(repository)
        try {
            block(viewModel, repository)
        } finally {
            viewModel.sendIntent(TasksPageIntent.CancelJobs)
        }
    }

    private fun TestScope.createViewModel(repository: TasksRepository): TasksPageViewModel {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        return TasksPageViewModel(
            tasksRepository = repository,
            navigator = NoopAppNavigator,
            dispatcher = dispatcher,
        )
    }

    private fun TestScope.collectEffects(viewModel: TasksPageViewModel): List<TasksPageEffect> {
        val effects = mutableListOf<TasksPageEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effect.collect { effects += it }
        }
        return effects
    }

    private fun tasksPage(page: Int): TasksPage = TasksPage(
        data = List(PAGE_SIZE) { offset -> taskData((page - 1) * PAGE_SIZE + offset) },
        pagination = Pagination(
            hasNext = true,
            hasPrevious = page > 1,
            page = page,
            pageSize = PAGE_SIZE,
            totalItems = PAGE_SIZE * 2,
            totalPages = 2,
        ),
    )

    private fun emptyTasksPage(page: Int): TasksPage = TasksPage(
        data = emptyList(),
        pagination = Pagination(
            hasNext = false,
            hasPrevious = page > 1,
            page = page,
            pageSize = PAGE_SIZE,
            totalItems = 0,
            totalPages = 0,
        ),
    )

    private fun taskData(id: Int): TaskData = TaskData(
        building = "Корпус 1",
        category = "Текущая",
        categoryColor = "#FFA500",
        commercial = false,
        contacts = emptyList(),
        dateCreate = null,
        description = "",
        id = id,
        initiator = "",
        reopenCount = 0,
        service = "Электрики",
        status = "Принято в работу",
        statuses = Statuses(emptyList(), emptyList(), emptyList()),
        title = "Задача #$id",
    )

    private class FakeTasksRepository(
        private val result: (page: Int, attempt: Int) -> NetworkResult<TasksPage>,
    ) : TasksRepository {
        val requestedPages = mutableListOf<Int>()

        override suspend fun loadPage(
            page: Int,
            pageSize: Int,
            filters: Filters,
            sort: Sort,
        ): NetworkResult<TasksPage> {
            requestedPages += page
            return result(page, requestedPages.count { it == page })
        }

        override suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails> =
            error("Не используется в тестах")

        override suspend fun loadTasksMeta(): NetworkResult<TasksMeta> =
            NetworkResult.Success(TasksMeta.EMPTY)
    }

    private object NoopAppNavigator : AppNavigator {
        override fun navigate(route: NavKey) = Unit
        override fun popBackStack() = Unit
        override fun navigateAndClearBackStack(route: NavKey) = Unit
    }

    private companion object {
        const val PAGE_SIZE = TasksRepository.DEFAULT_PAGE_SIZE
        const val LAST_INDEX_OF_FIRST_PAGE = 9
    }
}
