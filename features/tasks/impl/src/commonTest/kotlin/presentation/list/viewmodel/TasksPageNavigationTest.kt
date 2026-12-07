package presentation.list.viewmodel

import AppException
import AppNavigator
import ErrorTextMapper
import NetworkResult
import data.repository.TasksRepository
import dev.mokkery.MockMode.autoUnit
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import domain.intent.list.TasksPageIntent
import domain.model.TasksMeta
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
        val navigator = mock<AppNavigator>(autoUnit)
        val selectionStore = TasksSelectionStore()
        val viewModel = TasksPageViewModel(
            tasksRepository = mock {
                everySuspend { loadPage(any(), any(), any(), any()) } returns
                    NetworkResult.Error(AppException.Network.NoInternet())
                everySuspend { loadTasksMeta() } returns NetworkResult.Success(TasksMeta.EMPTY)
            },
            navigator = navigator,
            errorTextMapper = mock { everySuspend { map(any<Throwable>()) } returns "Не удалось загрузить задачи" },
            selectionStore = selectionStore,
            dispatcher = dispatcher,
        )

        try {
            viewModel.sendIntent(TasksPageIntent.OpenDetailsPage(TASK_ID))
            runCurrent()

            verify { navigator.navigate(TaskDetailsRoute(TASK_ID)) }
            assertEquals(
                TASK_ID,
                selectionStore.selectedTaskId.value,
                "Выбранная задача должна сохраниться в общем store",
            )
        } finally {
            viewModel.sendIntent(TasksPageIntent.CancelJobs)
        }
    }

    private companion object {
        const val TASK_ID = 6681
    }
}
