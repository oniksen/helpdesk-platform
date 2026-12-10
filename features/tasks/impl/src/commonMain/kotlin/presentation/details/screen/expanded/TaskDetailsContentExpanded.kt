package presentation.details.screen.expanded

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.SharedFlow
import presentation.details.actions.TaskDetailsActions
import presentation.details.component.InfoCard
import presentation.details.effect.TaskDetailsEffect
import presentation.details.screen.LocalTaskDetailsActions
import presentation.details.screen.TaskDetailsError
import presentation.details.screen.TaskDetailsHeader
import presentation.details.screen.TaskDetailsHeroCard
import presentation.details.screen.TaskDetailsLoading
import presentation.details.screen.TaskDetailsScaffold
import presentation.details.screen.TaskDetailsWorkProgress
import presentation.details.state.TaskDetailsState

/** Expanded-версия экрана: контент слева, «Ход работы» справа. */
@Composable
internal fun TaskDetailsContentExpanded(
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            TaskDetailsHeader(state = state, actions = actions)
            when {
                state.loading && state.details == null -> TaskDetailsLoading()
                state.details == null -> TaskDetailsError(
                    message = state.error,
                    onRetry = actions.onRetry,
                )

                else -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(2f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TaskDetailsHeroCard(
                            details = state.details,
                            meta = state.meta,
                        )
                        InfoCard(
                            details = state.details,
                            meta = state.meta,
                            onChange = actions.onChangeInfo,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        TaskDetailsWorkProgress(state = state)
                    }
                }
            }
        }
    }
}
