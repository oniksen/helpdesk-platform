package presentation.list.viewmodel

import AppException
import AppNavigator
import ErrorTextMapper
import NetworkResult
import androidx.navigation3.runtime.NavKey
import data.repository.TasksRepository
import domain.intent.list.TasksPageIntent
import domain.model.Filters
import domain.model.Sort
import domain.model.TaskDetails
import domain.model.TasksMeta
import domain.model.TasksPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import navigation.TaskDetailsRoute
import presentation.TasksSelectionStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class TasksPageNavigationTest {

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `navigates to details with the tapped task id`(): TestResult = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val navigator = RecordingNavigator()
        val selectionStore = TasksSelectionStore()
        val viewModel = TasksPageViewModel(
            tasksRepository = FakeTasksRepository(),
            navigator = navigator,
            errorTextMapper = FakeErrorTextMapper(),
            selectionStore = selectionStore,
            dispatcher = dispatcher,
        )

        try {
            viewModel.sendIntent(TasksPageIntent.OpenDetailsPage(TASK_ID))
            runCurrent()

            assertEquals(
                listOf<NavKey>(TaskDetailsRoute(TASK_ID)),
                navigator.routes,
                "Навигатор должен получить маршрут деталей с id $TASK_ID",
            )
            assertEquals(
                TASK_ID,
                selectionStore.selectedTaskId.value,
                "Выбранная задача должна сохраниться в общем store",
            )
        } finally {
            viewModel.sendIntent(TasksPageIntent.CancelJobs)
        }
    }

    private class FakeTasksRepository : TasksRepository {
        override suspend fun loadPage(
            page: Int,
            pageSize: Int,
            filters: Filters,
            sort: Sort,
        ): NetworkResult<TasksPage> = NetworkResult.Error(AppException.Network.NoInternet())

        override suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails> =
            error("Не используется в тестах")

        override suspend fun loadTasksMeta(): NetworkResult<TasksMeta> =
            NetworkResult.Success(TasksMeta.EMPTY)
    }

    private class FakeErrorTextMapper : ErrorTextMapper {
        override suspend fun map(error: Throwable): String = "Не удалось загрузить задачи"

        override suspend fun map(userMessageKey: String): String = "Не удалось загрузить задачи"
    }

    private class RecordingNavigator : AppNavigator {
        val routes = mutableListOf<NavKey>()

        override fun navigate(route: NavKey) {
            routes += route
        }

        override fun popBackStack() = Unit

        override fun navigateAndClearBackStack(route: NavKey) = Unit
    }

    private companion object {
        const val TASK_ID = 6681
    }
}
