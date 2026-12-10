package presentation.details.viewmodel

import AppException
import AppNavigator
import ErrorTextMapper
import NetworkResult
import data.repository.TasksRepository
import data.repository.UsersRepository
import dev.mokkery.MockMode.autoUnit
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode.Companion.not
import dev.mokkery.verifySuspend
import domain.intent.details.TaskDetailsIntent
import domain.model.Filters
import domain.model.ServiceUser
import domain.model.Sort
import domain.model.Statuses
import domain.model.TaskAction
import domain.model.TaskCounters
import domain.model.TaskDetails
import domain.model.TaskHistoryItem
import domain.model.TasksMeta
import domain.model.TasksPage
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
import user.AccessLevel
import user.UserAccess
import user.UserData
import user.UserRole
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
        val usersRepository = mock<UsersRepository> {
            everySuspend { loadUsersByService(any()) } returns NetworkResult.Success(listOf(user(id = ASSIGNEE_ID)))
        }
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(details(inProgressUsers = listOf(ASSIGNEE_ID))),
            ),
            usersRepository = usersRepository,
        )
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.loading, "Загрузка должна завершиться")
        assertEquals(TASK_ID, state.details?.id, "Детали должны попасть в состояние")
        verifySuspend { usersRepository.loadUsersByService(SERVICE_ID) }
        assertEquals(listOf(ASSIGNEE_ID), state.serviceUsers.map { it.id }, "Пользователи сервиса сохраняются")
        assertEquals(
            "Кузьмин Константин Андреевич",
            state.assignee?.fullName,
            "Исполнитель должен быть найден по inProgressUsersDto",
        )
    }

    @Test
    fun `resolves assignee from history user id`(): TestResult = runTest {
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(
                    details().copy(
                        history = listOf(
                            TaskHistoryItem(
                                userId = ASSIGNEE_ID,
                                assigned = listOf("2026-12-07 08:42:06"),
                                inProgress = emptyList(),
                                completed = emptyList(),
                            ),
                        ),
                    ),
                ),
            ),
            usersRepository = usersRepository(
                result = NetworkResult.Success(listOf(user(id = ASSIGNEE_ID))),
            ),
        )
        runCurrent()

        assertEquals(
            "Кузьмин Константин Андреевич",
            viewModel.uiState.value.assignee?.fullName,
            "Исполнитель определяется по user_id из истории",
        )
    }

    @Test
    fun `does not request users for zero service id`(): TestResult = runTest {
        val usersRepository = mock<UsersRepository> {
            everySuspend { loadUsersByService(any()) } returns NetworkResult.Success(listOf(user(id = ASSIGNEE_ID)))
        }
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(
                    details(serviceId = 0, inProgressUsers = listOf(ASSIGNEE_ID)),
                ),
            ),
            usersRepository = usersRepository,
        )
        runCurrent()

        verifySuspend(not) { usersRepository.loadUsersByService(any()) }
        assertNotNull(viewModel.uiState.value.details, "Детали загружаются независимо от сервиса")
        assertNull(viewModel.uiState.value.assignee, "Без загруженных пользователей исполнитель неизвестен")
        assertTrue(viewModel.uiState.value.serviceUsers.isEmpty(), "Пользователи сервиса остаются пустыми")
    }

    @Test
    fun `hides assignee when the user is missing`(): TestResult = runTest {
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(details(inProgressUsers = listOf(MISSING_USER_ID))),
            ),
            usersRepository = usersRepository(result = NetworkResult.Success(listOf(user(id = ASSIGNEE_ID)))),
        )
        runCurrent()

        assertNotNull(viewModel.uiState.value.details, "Детали должны остаться")
        assertNull(viewModel.uiState.value.assignee, "Отсутствующий в справочнике исполнитель не показывается")
    }

    @Test
    fun `keeps details when users fail`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(details(inProgressUsers = listOf(ASSIGNEE_ID))),
            ),
            usersRepository = usersRepository(result = NetworkResult.Error(AppException.Network.NoInternet())),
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
            tasksRepository = tasksRepository(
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
            effects.filterIsInstance<TaskDetailsEffect.ShowSnackBarWithRetryAction>().map { it.message },
            "Ошибка деталей показывается snackbar с действием повтора",
        )
    }

    @Test
    fun `retries loading after error`(): TestResult = runTest {
        val tasksRepository = mock<TasksRepository> {
            everySuspend { loadTasksMeta() } returns NetworkResult.Success(TasksMeta.EMPTY)
            everySuspend { loadTaskDetails(any()) } returns NetworkResult.Error(
                AppException.Network.ServerError(500, "Ошибка сервера: 500"),
            )
        }
        val viewModel = createViewModel(tasksRepository = tasksRepository)
        runCurrent()
        assertNull(viewModel.uiState.value.details, "Первая загрузка должна завершиться ошибкой")

        everySuspend { tasksRepository.loadTaskDetails(any()) } returns NetworkResult.Success(details())
        viewModel.sendIntent(TaskDetailsIntent.Retry)
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.loading, "Повторная загрузка должна завершиться")
        assertNull(state.error, "После успешного повтора ошибка исчезает")
        assertEquals(TASK_ID, state.details?.id, "Повтор должен перезапросить данные")
    }

    @Test
    fun `shows placeholder snackbar for an action`(): TestResult = runTest {
        val effects = mutableListOf<TaskDetailsEffect>()
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(detailsResult = NetworkResult.Success(details())),
            effects = effects,
        )
        runCurrent()

        viewModel.sendIntent(TaskDetailsIntent.Action(TaskAction.Close))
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
            tasksRepository = tasksRepository(detailsResult = NetworkResult.Success(details())),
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
            tasksRepository = tasksRepository(detailsResult = NetworkResult.Success(details())),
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
            tasksRepository = tasksRepository(detailsResult = NetworkResult.Success(details())),
            selectionStore = selectionStore,
        )
        runCurrent()

        assertEquals(
            TASK_ID,
            selectionStore.selectedTaskId.value,
            "Открытая задача должна сохраниться в общем store",
        )
    }

    @Test
    fun `exposes available actions for manager`(): TestResult = runTest {
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(details(status = "REQUIRE_CHECK")),
            ),
            currentUser = { currentUserData(UserAccess(UserRole.MANAGER, AccessLevel.EMPLOYEE)) },
        )
        runCurrent()

        val actions = viewModel.uiState.value.availableActions
        assertTrue(TaskAction.Close in actions, "Менеджер видит закрытие задачи на проверке: $actions")
        assertFalse(TaskAction.SubmitForCheck in actions, "Менеджер не отправляет задачу на проверку: $actions")
    }

    @Test
    fun `exposes submit action for department head`(): TestResult = runTest {
        val viewModel = createViewModel(
            tasksRepository = tasksRepository(
                detailsResult = NetworkResult.Success(details(status = "ACCEPTED")),
            ),
            currentUser = { currentUserData(UserAccess(UserRole.EMPLOYEE, AccessLevel.DEPARTMENT_HEAD)) },
        )
        runCurrent()

        assertTrue(
            TaskAction.SubmitForCheck in viewModel.uiState.value.availableActions,
            "Руководитель отдела отправляет задачу на проверку: ${viewModel.uiState.value.availableActions}",
        )
    }

    private fun TestScope.createViewModel(
        tasksRepository: TasksRepository,
        usersRepository: UsersRepository = usersRepository(),
        effects: MutableList<TaskDetailsEffect> = mutableListOf(),
        selectionStore: TasksSelectionStore = TasksSelectionStore(),
        currentUser: () -> UserData = { currentUserData() },
    ): TaskDetailsViewModel {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val viewModel = TaskDetailsViewModel(
            taskId = TASK_ID,
            tasksRepository = tasksRepository,
            usersRepository = usersRepository,
            selectionStore = selectionStore,
            currentUser = currentUser,
            navigator = appNavigator(),
            errorTextMapper = errorTextMapper(),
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
        status: String? = "IN_PROGRESS",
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
        status = status,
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

    private fun tasksRepository(
        detailsResult: NetworkResult<TaskDetails>,
        metaResult: NetworkResult<TasksMeta> = NetworkResult.Success(TasksMeta.EMPTY),
    ): TasksRepository = mock {
        everySuspend { loadTaskDetails(any()) } returns detailsResult
        everySuspend { loadTasksMeta() } returns metaResult
    }

    private fun usersRepository(
        result: NetworkResult<List<ServiceUser>> = NetworkResult.Success(emptyList()),
    ): UsersRepository = mock {
        everySuspend { loadUsersByService(any()) } returns result
    }

    private fun errorTextMapper(): ErrorTextMapper = mock {
        everySuspend { map(any<Throwable>()) } calls { (error: Throwable) ->
            when (error) {
                is AppException.Network.NoInternet -> "Нет подключения к интернету"
                is AppException.Network.Timeout -> "Время ожидания истекло"
                is AppException.Network.ServerError -> "Сервис временно недоступен"
                else -> "Не удалось загрузить задачу"
            }
        }
        everySuspend { map(any<String>()) } returns "Не удалось загрузить задачу"
    }

    private fun appNavigator(): AppNavigator = mock(autoUnit)

    private companion object {
        const val TASK_ID = 42
        const val SERVICE_ID = 18
        const val ASSIGNEE_ID = 11
        const val MISSING_USER_ID = 99

        fun currentUserData(
            access: UserAccess = UserAccess(UserRole.EMPLOYEE, AccessLevel.EMPLOYEE),
        ): UserData = UserData(
            id = 42,
            name = "Иван",
            lastName = null,
            patronymic = null,
            email = "user@example.com",
            access = access,
            buildings = emptyList(),
            services = emptyList(),
        )

        val ALL_ACTIONS = listOf(
            TaskAction.Close,
            TaskAction.Reject,
            TaskAction.Escalate,
            TaskAction.Rework,
            TaskAction.Commercialize,
            TaskAction.AssignEmployees,
        )
    }
}
