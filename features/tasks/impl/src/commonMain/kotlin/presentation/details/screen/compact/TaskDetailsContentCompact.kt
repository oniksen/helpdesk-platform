package presentation.details.screen.compact

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.SharedFlow
import presentation.details.actions.TaskDetailsActions
import presentation.details.effect.TaskDetailsEffect
import presentation.details.screen.LocalTaskDetailsActions
import presentation.details.screen.TaskDetailsBody
import presentation.details.screen.TaskDetailsHeader
import presentation.details.screen.TaskDetailsScaffold
import presentation.details.state.TaskDetailsState

/** Compact-версия экрана деталей: одна колонка с вертикальной прокруткой. */
@Composable
internal fun TaskDetailsContentCompact(
    state: TaskDetailsState,
    effect: SharedFlow<TaskDetailsEffect>,
    actions: TaskDetailsActions = LocalTaskDetailsActions.current,
) {
    TaskDetailsScaffold(
        effect = effect,
        actions = actions,
        availableActions = state.availableActions,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TaskDetailsHeader(state = state, actions = actions)
            TaskDetailsBody(state = state, actions = actions)
        }
    }
}
