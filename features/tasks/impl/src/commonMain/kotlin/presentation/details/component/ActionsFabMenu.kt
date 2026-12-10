package presentation.details.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import domain.model.TaskAction
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_action_assign_employee
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_action_cancel
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_action_commercialization
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_action_escalation
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_action_rework
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_actions
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Тег FAB-кнопки меню действий для Compose UI-тестов. */
internal const val TASK_DETAILS_ACTIONS_FAB_TEST_TAG = "task_details_actions_fab"

private data class ActionMenuItem(
    val action: TaskAction,
    val icon: ImageVector,
    val label: StringResource,
)

/**
 * Меню действий задачи в правом нижнем углу. Свёрнутое состояние — круглая
 * кнопка с вертикальным многоточием, раскрытое — список действий вверх.
 */
@Composable
internal fun ActionsFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAction: (TaskAction) -> Unit,
    availableActions: List<TaskAction> = emptyList(),
    modifier: Modifier = Modifier,
) {
    FloatingActionButtonMenu(
        expanded = expanded,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = onExpandedChange,
                modifier = Modifier.testTag(TASK_DETAILS_ACTIONS_FAB_TEST_TAG),
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.Close else Icons.Default.MoreVert,
                    contentDescription = stringResource(Res.string.task_details_actions),
                )
            }
        },
    ) {
        ACTIONS.filter { it.action in availableActions }.forEach { item ->
            FloatingActionButtonMenuItem(
                onClick = { onAction(item.action) },
                text = { Text(text = stringResource(item.label)) },
                icon = { Icon(imageVector = item.icon, contentDescription = null) },
            )
        }
    }
}

private val ACTIONS = listOf(
    ActionMenuItem(
        action = TaskAction.Commercialize,
        icon = Icons.Default.AttachMoney,
        label = Res.string.task_details_action_commercialization,
    ),
    ActionMenuItem(
        action = TaskAction.Reject,
        icon = Icons.Default.Cancel,
        label = Res.string.task_details_action_cancel,
    ),
    ActionMenuItem(
        action = TaskAction.Escalate,
        icon = Icons.Default.PriorityHigh,
        label = Res.string.task_details_action_escalation,
    ),
    ActionMenuItem(
        action = TaskAction.Rework,
        icon = Icons.Default.Refresh,
        label = Res.string.task_details_action_rework,
    ),
    ActionMenuItem(
        action = TaskAction.AssignEmployees,
        icon = Icons.Default.PersonAdd,
        label = Res.string.task_details_action_assign_employee,
    ),
)
