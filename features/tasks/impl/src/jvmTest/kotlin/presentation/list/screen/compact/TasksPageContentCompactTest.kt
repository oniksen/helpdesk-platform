package presentation.list.screen.compact

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import domain.model.TaskModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import presentation.list.actions.TasksPageActions
import presentation.list.effect.TasksPageEffect
import presentation.list.screen.LocalTasksPageActions
import presentation.shared.errors.LIST_LOAD_ERROR_TEST_TAG
import presentation.list.state.TasksPageState
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Проверяет реакцию экрана на ошибку загрузки списка: при критической ошибке
 * вместо задач показывается предупреждающий текст, а snackbar не скрывает
 * уже загруженный список.
 *
 * Тест лежит в jvmTest: на JavaScript-таргете Compose UI-тесты требуют
 * инициализации WASM-рантайма Skiko, который в браузерном тестовом окружении
 * не поднимается. Проверяется при этом общий код из commonMain.
 */
@OptIn(ExperimentalTestApi::class)
internal class TasksPageContentCompactTest {

    @Test
    fun `shows the warning instead of the task list on a critical error`() = runComposeUiTest {
        setContent {
            TasksScreen(
                state = TasksPageState(
                    currentList = listOf(task),
                    hasNextPage = false,
                    listCriticalError = LIST_ERROR,
                ),
                effect = MutableSharedFlow(),
            )
        }

        // Список не должен отрисоваться, даже если в состоянии есть задачи.
        onNodeWithTag(TASKS_LIST_TEST_TAG).assertDoesNotExist()
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertIsDisplayed()
        onNodeWithText(LIST_ERROR).assertIsDisplayed()
    }

    @Test
    fun `shows the error description in a snackbar`() = runComposeUiTest {
        val effect = MutableSharedFlow<TasksPageEffect>(extraBufferCapacity = 1)
        setContent {
            TasksScreen(state = TasksPageState(listCriticalError = LIST_ERROR), effect = effect)
        }

        // Ждём, пока LaunchedEffect подпишется на поток эффектов, иначе emit потеряется.
        waitForIdle()
        effect.tryEmit(TasksPageEffect.ShowSnackBar(SNACKBAR_MESSAGE))

        waitUntilAtLeastOneExists(hasText(SNACKBAR_MESSAGE), timeoutMillis = 3_000L)
        onNodeWithText(SNACKBAR_MESSAGE).assertIsDisplayed()
    }

    @Test
    fun `keeps the task list when a snackbar is shown`() = runComposeUiTest {
        val effect = MutableSharedFlow<TasksPageEffect>(extraBufferCapacity = 1)
        setContent {
            TasksScreen(
                state = TasksPageState(
                    currentList = listOf(task),
                    hasNextPage = false,
                ),
                effect = effect,
            )
        }

        waitForIdle()
        effect.tryEmit(TasksPageEffect.ShowSnackBar(SNACKBAR_MESSAGE))

        waitUntilAtLeastOneExists(hasText(SNACKBAR_MESSAGE), timeoutMillis = 3_000L)
        onNodeWithTag(TASKS_LIST_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `shows the next page indicator when there is no critical error`() = runComposeUiTest {
        setContent {
            TasksScreen(
                state = TasksPageState(
                    currentList = listOf(task),
                    hasNextPage = true,
                ),
                effect = MutableSharedFlow(),
            )
        }

        onNodeWithTag(TASKS_LOADING_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `hides the next page indicator on a critical error`() = runComposeUiTest {
        setContent {
            TasksScreen(
                state = TasksPageState(
                    currentList = listOf(task),
                    hasNextPage = true,
                    listCriticalError = LIST_ERROR,
                ),
                effect = MutableSharedFlow(),
            )
        }

        onNodeWithTag(TASKS_LOADING_TEST_TAG).assertDoesNotExist()
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertIsDisplayed()
        onNodeWithTag(TASKS_LIST_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `shows the end of the list for a successful empty list`() = runComposeUiTest {
        setContent {
            TasksScreen(
                state = TasksPageState(
                    currentList = emptyList(),
                    hasNextPage = false,
                ),
                effect = MutableSharedFlow(),
            )
        }

        onNodeWithText(END_OF_LIST_MESSAGE).assertIsDisplayed()
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `shows the end of the list on a first-page non-critical error`() = runComposeUiTest {
        val effect = MutableSharedFlow<TasksPageEffect>(extraBufferCapacity = 1)
        setContent {
            TasksScreen(
                state = TasksPageState(
                    currentList = emptyList(),
                    hasNextPage = false,
                ),
                effect = effect,
            )
        }

        waitForIdle()
        effect.tryEmit(TasksPageEffect.ShowSnackBar(SNACKBAR_MESSAGE))

        waitUntilAtLeastOneExists(hasText(SNACKBAR_MESSAGE), timeoutMillis = 3_000L)
        onNodeWithText(END_OF_LIST_MESSAGE).assertIsDisplayed()
        onNodeWithTag(LIST_LOAD_ERROR_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `does not show a retry action in the snackbar`() = runComposeUiTest {
        val effect = MutableSharedFlow<TasksPageEffect>(extraBufferCapacity = 1)
        setContent {
            TasksScreen(
                state = TasksPageState(currentList = listOf(task)),
                effect = effect,
            )
        }

        waitForIdle()
        effect.tryEmit(TasksPageEffect.ShowSnackBar(SNACKBAR_MESSAGE))

        waitUntilAtLeastOneExists(hasText(SNACKBAR_MESSAGE), timeoutMillis = 3_000L)
        onNodeWithText("Повторить").assertDoesNotExist()
    }

    @Test
    fun `opens details with the tapped task id`() = runComposeUiTest {
        val openedIds = mutableListOf<Int>()
        setContent {
            TasksScreen(
                state = TasksPageState(currentList = listOf(task), hasNextPage = false),
                effect = MutableSharedFlow(),
                actions = TasksPageActions(
                    openDetailsPage = { openedIds += it },
                    changeLastVisibleIndex = {},
                    cancelJobs = {},
                ),
            )
        }

        onNodeWithText(task.title).performClick()

        assertEquals(
            listOf(task.id.toInt()),
            openedIds,
            "Клик по карточке должен открыть детали с id ${task.id}",
        )
    }

    @Composable
    private fun TasksScreen(
        state: TasksPageState,
        effect: SharedFlow<TasksPageEffect>,
        actions: TasksPageActions = NoopActions,
    ) {
        CompositionLocalProvider(LocalTasksPageActions provides actions) {
            Box(Modifier.size(SCREEN_SIZE)) {
                TasksPageContentCompact(state = state, effect = effect)
            }
        }
    }

    private companion object {
        const val LIST_ERROR = "Ошибка загрузки списка"
        const val SNACKBAR_MESSAGE = "Не удалось загрузить задачи. Проверьте подключение"
        const val END_OF_LIST_MESSAGE = "Конец списка"

        val SCREEN_SIZE = DpSize(411.dp, 731.dp)

        val task = TaskModel(
            id = 1L,
            title = "Задача #1",
            service = "Электрики",
            dateCreate = "01.01",
            description = "",
            building = "Корпус 1",
            status = "Принято в работу",
            category = "Текущая",
            categoryColor = "#FFA500",
        )

        val NoopActions = TasksPageActions(
            openDetailsPage = {},
            changeLastVisibleIndex = {},
            cancelJobs = {},
        )
    }
}
