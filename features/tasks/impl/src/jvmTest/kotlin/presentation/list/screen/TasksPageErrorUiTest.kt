package presentation.list.screen

import AppException
import AppNavigator
import NetworkResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import data.repository.TasksRepository
import dev.mokkery.MockMode.autoUnit
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import domain.intent.list.TasksPageIntent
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
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.get
import presentation.TasksSelectionStore
import presentation.error.TasksErrorMessageMapper
import presentation.shared.errors.LIST_LOAD_ERROR_TEST_TAG
import presentation.list.viewmodel.TasksPageViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/**
 * Сквозные UI-тесты ошибок списка: реальный экран, реальная ViewModel
 * и фейковый репозиторий. Проверяют связку состояния ViewModel с отрисовкой
 * предупреждения, списка и пустого результата.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
internal class TasksPageErrorUiTest : KoinTest {

    private lateinit var dispatcher: TestDispatcher
    private lateinit var repository: TasksRepositoryStub
    private lateinit var viewModel: TasksPageViewModel

    @BeforeTest
    fun setUp() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        repository = tasksRepository()

        startKoin {
            modules(
                module {
                    single<TasksRepository> { repository.mock }
                    single<AppNavigator> { mock(autoUnit) }
                    single { TasksSelectionStore() }
                    factory {
                        TasksPageViewModel(
                            tasksRepository = get(),
                            navigator = get(),
                            errorTextMapper = TasksErrorMessageMapper(),
                            selectionStore = get(),
                            dispatcher = dispatcher,
                        )
                    }
                },
            )
        }
        viewModel = get()
    }

    @AfterTest
    fun tearDown() {
        viewModel.sendIntent(TasksPageIntent.CancelJobs)
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun `shows warning when the first page fails with 400`() = runComposeUiTest {
        repository.firstPage = NetworkResult.Error(AppException.TasksException.ListIncorrectProp())

        setContent {
            Box(Modifier.size(SCREEN_SIZE)) {
                TasksPage(tasksPageViewModel = viewModel)
            }
        }

        waitUntilAtLeastOneExists(hasTestTag(LIST_LOAD_ERROR_TEST_TAG), timeoutMillis = 3_000L)
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertIsDisplayed()
        onNodeWithTag(TASKS_LIST_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `shows warning when the next page fails with 400`() = runComposeUiTest {
        repository.nextPage = NetworkResult.Error(
            AppException.TasksException.ListIncorrectPaginationProp(),
        )

        setContent {
            Box(Modifier.size(SCREEN_SIZE)) {
                TasksPage(tasksPageViewModel = viewModel)
            }
        }

        waitUntilAtLeastOneExists(hasText(title(0)), timeoutMillis = 3_000L)
        viewModel.sendIntent(TasksPageIntent.LastVisibleIndexChanged(LAST_INDEX_OF_FIRST_PAGE))

        waitUntilAtLeastOneExists(hasTestTag(LIST_LOAD_ERROR_TEST_TAG), timeoutMillis = 3_000L)
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertIsDisplayed()
        onNodeWithTag(TASKS_LIST_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `keeps the next page indicator when a non-critical error occurs`() = runComposeUiTest {
        repository.nextPage = NetworkResult.Error(AppException.Network.NoInternet())

        setContent {
            Box(Modifier.size(SCREEN_SIZE)) {
                TasksPage(tasksPageViewModel = viewModel)
            }
        }

        waitUntilAtLeastOneExists(hasText(title(0)), timeoutMillis = 3_000L)
        viewModel.sendIntent(TasksPageIntent.LastVisibleIndexChanged(LAST_INDEX_OF_FIRST_PAGE))

        waitUntilAtLeastOneExists(hasText(NO_INTERNET_MESSAGE), timeoutMillis = 3_000L)
        onNodeWithTag(TASKS_LIST_TEST_TAG).assertIsDisplayed()
        onNodeWithTag(TASKS_LIST_TEST_TAG)
            .performScrollToNode(hasTestTag(TASKS_LOADING_TEST_TAG))
        onNodeWithTag(TASKS_LOADING_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `shows the end of the list for a successful empty page`() = runComposeUiTest {
        repository.firstPage = NetworkResult.Success(emptyTasksPage())

        setContent {
            Box(Modifier.size(SCREEN_SIZE)) {
                TasksPage(tasksPageViewModel = viewModel)
            }
        }

        waitUntilAtLeastOneExists(hasText(END_OF_LIST_MESSAGE), timeoutMillis = 3_000L)
        onNodeWithText(END_OF_LIST_MESSAGE).assertIsDisplayed()
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertDoesNotExist()
    }

    private class TasksRepositoryStub(
        val mock: TasksRepository,
        var firstPage: NetworkResult<TasksPage>,
        var nextPage: NetworkResult<TasksPage>,
    )

    private fun tasksRepository(): TasksRepositoryStub {
        val stub = TasksRepositoryStub(
            mock = mock(),
            firstPage = NetworkResult.Success(tasksPage(1)),
            nextPage = NetworkResult.Success(tasksPage(2)),
        )
        stub.mock.apply {
            everySuspend { loadPage(any(), any(), any(), any()) } calls { (page: Int) ->
                if (page == 1) stub.firstPage else stub.nextPage
            }
            everySuspend { loadTasksMeta() } returns NetworkResult.Success(TasksMeta.EMPTY)
        }
        return stub
    }

    private companion object {
        const val PAGE_SIZE = TasksRepository.DEFAULT_PAGE_SIZE
        const val LAST_INDEX_OF_FIRST_PAGE = 9
        const val END_OF_LIST_MESSAGE = "Конец списка"
        const val NO_INTERNET_MESSAGE = "Нет подключения к интернету"
        val SCREEN_SIZE = DpSize(411.dp, 731.dp)

        fun tasksPage(page: Int): TasksPage = TasksPage(
            data = List(PAGE_SIZE) { offset -> taskData((page - 1) * PAGE_SIZE + offset) },
            pagination = Pagination(
                hasNext = page < 2,
                hasPrevious = page > 1,
                page = page,
                pageSize = PAGE_SIZE,
                totalItems = PAGE_SIZE * 2,
                totalPages = 2,
            ),
        )

        fun emptyTasksPage(): TasksPage = TasksPage(
            data = emptyList(),
            pagination = Pagination(
                hasNext = false,
                hasPrevious = false,
                page = 1,
                pageSize = PAGE_SIZE,
                totalItems = 0,
                totalPages = 0,
            ),
        )

        fun taskData(id: Int): TaskData = TaskData(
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
            title = title(id),
        )

        fun title(id: Int): String = "Задача #$id"
    }
}
