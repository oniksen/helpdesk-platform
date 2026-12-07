package presentation.details.viewmodel

import AppException
import AppNavigator
import ErrorTextMapper
import NetworkResult
import androidx.navigation3.runtime.NavKey
import data.repository.TasksRepository
import data.repository.UsersRepository
import domain.intent.details.TaskDetailsIntent
import domain.model.Filters
import domain.model.ServiceUser
import domain.model.Sort
import domain.model.Statuses
import domain.model.TaskAction
import domain.model.TaskCounters
import domain.model.TaskDetails
import domain.model.TasksMeta
import domain.model.TasksPage
import domain.usecase.TaskActionsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import presentation.TasksSelectionStore
import presentation.details.effect.TaskDetailsEffect
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class TaskDetailsViewModelTest {

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads details users and assignee`(): TestResult = runTest {
        val usersRepository = FakeUsersRepository(
            result = NetworkResult.Success(listOf(user(id = ASSIGNEE_ID))),
        )
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(
                detailsResult = NetworkResult.Success(details(inProgressUsers = listOf(ASSIGNEE_ID))),
            ),
            usersRepository = usersRepository,
        )
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.loading, "Загрузка должна завершиться")
        assertEquals(TASK_ID, state.details?.id, "Детали должны попасть в состояние")
        assertEquals(
            listOf(SERVICE_ID),
            usersRepository.requestedServiceIds,
            "Пользователи запрашиваются по сервису задачи",
        )
        assertEquals(listOf(ASSIGNEE_ID), state.serviceUsers.map { it.id }, "Пользователи сервиса сохраняются")
        assertEquals(
            "Кузьмин Константин Андреевич",
            state.assignee?.fullName,
            "Исполнитель должен быть найден по inProgressUsersDto",
        )
    }

    @Test
    fun `does not request users for zero service id`(): TestResult = runTest {
        val usersRepository = FakeUsersRepository(result = NetworkResult.Success(listOf(user(id = ASSIGNEE_ID))))
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(
                detailsResult = NetworkResult.Success(
                    details(serviceId = 0, inProgressUsers = listOf(ASSIGNEE_ID)),
                ),
            ),
            usersRepository = usersRepository,
        )
        runCurrent()

        assertTrue(usersRepository.requestedServiceIds.isEmpty(), "Для serviceId = 0 пользователи не запрашиваются")
        assertNotNull(viewModel.uiState.value.details, "Детали загружаются независимо от сервиса")
        assertNull(viewModel.uiState.value.assignee, "Без загруженных пользователей исполнитель неизвестен")
        assertTrue(viewModel.uiState.value.serviceUsers.isEmpty(), "Пользователи сервиса остаются пустыми")
    }

    @Test
    fun `hides assignee when the user is missing`(): TestResult = runTest {
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(
                detailsResult = NetworkResult.Success(details(inProgressUsers = listOf(MISSING_USER_ID))),
            ),
            usersRepository = FakeUsersRepository(result = NetworkResult.Success(listOf(user(id = ASSIGNEE_ID)))),
        )
        runCurrent()

        assertNotNull(viewModel.uiState.value.details, "Детали должны остаться")
        assertNull(viewModel.uiState.value.assignee, "Отсутствующий в справочнике исполнитель не показывается")
    }

    @Test
    fun `keeps details when users fail`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(
                detailsResult = NetworkResult.Success(details(inProgressUsers = listOf(ASSIGNEE_ID))),
            ),
            usersRepository = FakeUsersRepository(result = NetworkResult.Error(AppException.Network.NoInternet())),
            effects = effects,
        )
        runCurrent()

        assertNotNull(viewModel.uiState.value.details, "Ошибка пользователей не скрывает детали")
        assertNull(viewModel.uiState.value.assignee, "Без справочника исполнитель не показывается")
        assertEquals(
            listOf("Нет подключения к интернету"),
            effects.snackbarMessages(),
            "Ошибка пользователей показывается snackbar",
        )
    }

    @Test
    fun `shows error state when details fail`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(
                detailsResult = NetworkResult.Error(AppException.Network.ServerError(500, "Ошибка сервера: 500")),
            ),
            effects = effects,
        )
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.loading, "Загрузка должна завершиться")
        assertNull(state.details, "При ошибке детали отсутствуют")
        assertEquals("Сервис временно недоступен", state.error, "Ошибка попадает в состояние")
        assertEquals(
            listOf("Сервис временно недоступен"),
            effects.snackbarMessages(),
            "Ошибка деталей показывается snackbar",
        )
    }

    @Test
    fun `shows placeholder snackbar for an action`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(detailsResult = NetworkResult.Success(details())),
            effects = effects,
        )
        runCurrent()

        viewModel.sendIntent(TaskDetailsIntent.Action(TaskAction.Complete))
        runCurrent()

        assertEquals(
            listOf("В разработке"),
            effects.snackbarMessages(),
            "Действие по задаче показывается заглушкой",
        )
    }

    @Test
    fun `shows placeholder snackbar for every task action`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(detailsResult = NetworkResult.Success(details())),
            effects = effects,
        )
        runCurrent()

        ALL_ACTIONS.forEach { action ->
            viewModel.sendIntent(TaskDetailsIntent.Action(action))
            runCurrent()
        }

        assertEquals(
            List(ALL_ACTIONS.size) { "В разработке" },
            effects.snackbarMessages(),
            "Каждое действие задачи показывается заглушкой",
        )
    }

    @Test
    fun `navigates back`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = FakeTasksRepository(detailsResult = NetworkResult.Success(details())),
            effects = effects,
        )
        runCurrent()

        viewModel.sendIntent(TaskDetailsIntent.Back)
        runCurrent()

        assertTrue(
            effects.filterIsInstance<TaskDetailsEffect.NavigateBack>().isNotEmpty(),
            "Кнопка «Назад» должна отправлять эффект NavigateBack",
        )
    }

    @Test
    fun `marks the opened task as selected`(): TestResult = runTest {
        val selectionStore = TasksSelectionStore()
        createViewModel(
            tasksRepository = FakeTasksRepository(detailsResult = NetworkResult.Success(details())),
            selectionStore = selectionStore,
        )
        runCurrent()

        assertEquals(
            TASK_ID,
            selectionStore.selectedTaskId.value,
            "Открытая задача должна сохраниться в общем store",
        )
    }

    private fun TestScope.createViewModel(
        tasksRepository: TasksRepository,
        usersRepository: UsersRepository = FakeUsersRepository(),
        effects: MutableList<TaskDetailsEffect> = mutableListOf(),
        selectionStore: TasksSelectionStore = TasksSelectionStore(),
    ): TaskDetailsViewModel {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val viewModel = TaskDetailsViewModel(
            taskId = TASK_ID,
            tasksRepository = tasksRepository,
            usersRepository = usersRepository,
            actionsUseCase = TaskActionsUseCase(),
            selectionStore = selectionStore,
            navigator = NoopAppNavigator,
            errorTextMapper = FakeErrorTextMapper(),
            dispatcher = dispatcher,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effect.collect { effects += it }
        }
        return viewModel
    }

    private fun List<TaskDetailsEffect>.snackbarMessages(): List<String> =
        filterIsInstance<TaskDetailsEffect.ShowSnackBar>().map { it.message }

    private fun details(
        serviceId: Int = SERVICE_ID,
        inProgressUsers: List<Int> = emptyList(),
    ): TaskDetails = TaskDetails(
        id = TASK_ID,
        title = "Течёт кран",
        description = "Описание задачи",
        dateCreate = "2026-01-01T10:00:00",
        dateClose = null,
        serviceId = serviceId,
        initiator = "Иванов Иван",
        contacts = emptyList(),
        building = null,
        floor = null,
        room = null,
        status = "IN_PROGRESS",
        commercial = false,
        category = "Сантехника",
        statuses = Statuses(
            assignedUsersDto = emptyList(),
            completedUsersDto = emptyList(),
            inProgressUsersDto = inProgressUsers,
        ),
        history = emptyList(),
        reopen = TaskCounters(0, emptyList()),
        rework = TaskCounters(0, emptyList()),
        reject = TaskCounters(0, emptyList()),
    )

    private fun user(id: Int): ServiceUser = ServiceUser(
        id = id,
        name = "Константин",
        surname = "Кузьмин",
        patronymic = "Андреевич",
        services = listOf(SERVICE_ID),
        buildings = emptyList(),
        accessLevel = null,
        groups = emptyList(),
    )

    private class FakeTasksRepository(
        private val metaResult: NetworkResult<TasksMeta> = NetworkResult.Success(TasksMeta.EMPTY),
        private val detailsResult: NetworkResult<TaskDetails>,
    ) : TasksRepository {
        override suspend fun loadPage(
            page: Int,
            pageSize: Int,
            filters: Filters,
            sort: Sort,
        ): NetworkResult<TasksPage> = error("Не используется в тестах")

        override suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails> = detailsResult

        override suspend fun loadTasksMeta(): NetworkResult<TasksMeta> = metaResult
    }

    private class FakeUsersRepository(
        private val result: NetworkResult<List<ServiceUser>> = NetworkResult.Success(emptyList()),
    ) : UsersRepository {
        val requestedServiceIds = mutableListOf<Int>()

        override suspend fun loadUsersByService(serviceId: Int): NetworkResult<List<ServiceUser>> {
            requestedServiceIds += serviceId
            return result
        }
    }

    private class FakeErrorTextMapper : ErrorTextMapper {
        override suspend fun map(error: Throwable): String = when (error) {
            is AppException.Network.NoInternet -> "Нет подключения к интернету"
            is AppException.Network.Timeout -> "Время ожидания истекло"
            is AppException.Network.ServerError -> "Сервис временно недоступен"
            is AppException.TasksException -> "Не удалось загрузить задачу"
            else -> "Не удалось загрузить задачу"
        }

        override suspend fun map(userMessageKey: String): String = "Не удалось загрузить задачу"
    }

    private object NoopAppNavigator : AppNavigator {
        override fun navigate(route: NavKey) = Unit
        override fun popBackStack() = Unit
        override fun navigateAndClearBackStack(route: NavKey) = Unit
    }

    private companion object {
        const val TASK_ID = 42
        const val SERVICE_ID = 18
        const val ASSIGNEE_ID = 11
        const val MISSING_USER_ID = 99

        val ALL_ACTIONS = listOf(
            TaskAction.Complete,
            TaskAction.Cancel,
            TaskAction.Escalate,
            TaskAction.Rework,
            TaskAction.Commercialize,
            TaskAction.AssignEmployee,
        )
    }
}
