package presentation.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import domain.model.CategoryMeta
import domain.model.ServiceUser
import domain.model.Statuses
import domain.model.TaskCounters
import domain.model.TaskDetails
import domain.model.TaskTimelineStep
import domain.model.TaskTimelineStepState
import domain.model.TasksMeta
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import presentation.details.actions.TaskDetailsActions
import presentation.details.component.TASK_DETAILS_ACTIONS_FAB_TEST_TAG
import presentation.details.effect.TaskDetailsEffect
import presentation.details.screen.compact.TaskDetailsContentCompact
import presentation.details.state.TaskDetailsState
import kotlin.test.Test

/**
 * UI-тесты compact-версии экрана деталей задачи. Тесты лежат в jvmTest,
 * потому что Compose UI-тесты на JavaScript-таргете требуют WASM-рантайма.
 */
@OptIn(ExperimentalTestApi::class)
internal class TaskDetailsContentTest {

    @Test
    fun `shows task header and hero content`() = runComposeUiTest {
        setContent {
            Screen(state = loadedState())
        }

        onNodeWithText("Заявка № 6681").assertIsDisplayed()
        // Дата и заголовок встречаются в шапке, hero-карточке и шкале статусов.
        onAllNodesWithText(DATE_CREATE).onFirst().assertIsDisplayed()
        onAllNodesWithText(TASK_TITLE).onFirst().assertIsDisplayed()
        onNodeWithText(TASK_DESCRIPTION).assertIsDisplayed()
        onAllNodesWithText("Текущая").onFirst().assertIsDisplayed()
        onAllNodesWithText("В работе").onFirst().assertIsDisplayed()
    }

    @Test
    fun `hides assignee card when assignee is null`() = runComposeUiTest {
        setContent {
            Screen(state = loadedState(assignee = null))
        }

        onNodeWithText(ASSIGNEE_FULL_NAME).assertDoesNotExist()
        onNodeWithText(ASSIGNEE_SHORT_NAME).assertDoesNotExist()
    }

    @Test
    fun `keeps edit disabled`() = runComposeUiTest {
        setContent {
            Screen(state = loadedState())
        }

        onNodeWithText("Изменить").assertIsNotEnabled()
    }

    @Test
    fun `shows discussion badge with zero`() = runComposeUiTest {
        setContent {
            Screen(state = loadedState())
        }

        onNodeWithText("0").assertIsDisplayed()
    }

    @Test
    fun `expands actions menu`() = runComposeUiTest {
        setContent {
            Screen(state = loadedState())
        }

        onNodeWithTag(TASK_DETAILS_ACTIONS_FAB_TEST_TAG).performClick()

        waitUntilAtLeastOneExists(hasText("Эскалация"), timeoutMillis = 3_000L)
        onNodeWithText("Эскалация").assertIsDisplayed()
    }

    @Test
    fun `shows placeholder snackbar for action`() = runComposeUiTest {
        val effect = MutableSharedFlow<TaskDetailsEffect>(extraBufferCapacity = 1)
        setContent {
            Screen(state = loadedState(), effect = effect)
        }

        // Ждём подписки на эффекты, иначе emit потеряется.
        waitForIdle()
        effect.tryEmit(TaskDetailsEffect.ShowSnackBar("В разработке"))

        waitUntilAtLeastOneExists(hasText("В разработке"), timeoutMillis = 3_000L)
        onNodeWithText("В разработке").assertIsDisplayed()
    }

    @Composable
    private fun Screen(
        state: TaskDetailsState,
        effect: SharedFlow<TaskDetailsEffect> = MutableSharedFlow(),
        actions: TaskDetailsActions = NoopActions,
    ) {
        MaterialTheme {
            Box(Modifier.size(SCREEN_SIZE)) {
                TaskDetailsContentCompact(state = state, effect = effect, actions = actions)
            }
        }
    }

    private fun loadedState(assignee: ServiceUser? = ASSIGNEE): TaskDetailsState = TaskDetailsState(
        loading = false,
        details = DETAILS,
        meta = META,
        assignee = assignee,
        serviceUsers = listOf(ASSIGNEE),
        timeline = TIMELINE,
    )

    private companion object {
        const val DATE_CREATE = "15.01.2026"
        const val TASK_TITLE = "Течёт кран в душевой"
        const val TASK_DESCRIPTION = "Нужно заменить смеситель и проверить соединения"
        const val ASSIGNEE_FULL_NAME = "Кузьмин Константин Андреевич"
        const val ASSIGNEE_SHORT_NAME = "Кузьмин К. А."

        val SCREEN_SIZE = DpSize(411.dp, 731.dp)

        val ASSIGNEE = ServiceUser(
            id = 11,
            name = "Константин",
            surname = "Кузьмин",
            patronymic = "Андреевич",
            services = listOf(11),
            buildings = emptyList(),
            accessLevel = "EMPLOYEE",
            groups = emptyList(),
        )

        val DETAILS = TaskDetails(
            id = 6681,
            title = TASK_TITLE,
            description = TASK_DESCRIPTION,
            dateCreate = DATE_CREATE,
            dateClose = null,
            serviceId = 11,
            initiator = "Иванов Иван",
            contacts = emptyList(),
            building = 2,
            floor = "3",
            room = "305",
            status = "IN_PROGRESS",
            commercial = false,
            category = "CURRENT",
            statuses = Statuses(
                assignedUsersDto = emptyList(),
                completedUsersDto = emptyList(),
                inProgressUsersDto = listOf(11),
            ),
            history = emptyList(),
            reopen = TaskCounters(0, emptyList()),
            rework = TaskCounters(0, emptyList()),
            reject = TaskCounters(0, emptyList()),
        )

        val META = TasksMeta(
            statuses = mapOf(
                "NEW" to "Новая",
                "IN_PROGRESS" to "В работе",
                "DONE" to "Завершена",
            ),
            categories = mapOf(
                "CURRENT" to CategoryMeta(id = 1, name = "Текущая", defaultLabelColor = "#FFA500"),
            ),
            buildings = mapOf("2" to "Корпус 2"),
            services = mapOf("11" to "Сантехники"),
        )

        val TIMELINE = listOf(
            TaskTimelineStep("Новая", DATE_CREATE, TaskTimelineStepState.Completed),
            TaskTimelineStep("В работе", "16.01.2026 10:30", TaskTimelineStepState.Current),
        )

        val NoopActions = TaskDetailsActions()
    }
}
