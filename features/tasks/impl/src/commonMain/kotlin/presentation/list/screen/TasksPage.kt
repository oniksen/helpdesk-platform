package presentation.list.screen

import AdaptiveLayoutWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import domain.intent.list.TasksPageIntent
import kotlinx.coroutines.flow.SharedFlow
import presentation.list.actions.TasksPageActions
import presentation.list.effect.TasksPageEffect
import androidx.window.core.layout.WindowSizeClass
import presentation.list.screen.compact.TasksPageContentCompact
import presentation.screen.expanded.TasksPageContentExpanded
import presentation.screen.medium.TasksPageContentMedium
import presentation.list.state.TasksPageState
import presentation.list.viewmodel.TasksPageViewModel

internal val LocalTasksPageActions = staticCompositionLocalOf<TasksPageActions> {
    error("No actions provided")
}

@Composable
internal fun TasksPage(
    tasksPageViewModel: TasksPageViewModel,
    windowSizeClass: WindowSizeClass = androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2().windowSizeClass,
) {
    val uiState by tasksPageViewModel.uiState.collectAsState()
    val effect = tasksPageViewModel.effect
    val actions = remember {
        TasksPageActions(
            openDetailsPage = { tasksPageViewModel.sendIntent(TasksPageIntent.OpenDetailsPage(it)) },
            changeLastVisibleIndex = { tasksPageViewModel.sendIntent(TasksPageIntent.LastVisibleIndexChanged(it)) },
            cancelJobs = { tasksPageViewModel.sendIntent(TasksPageIntent.CancelJobs) }
        )
    }

    CompositionLocalProvider(LocalTasksPageActions provides actions) {
        TasksPageContentShell(
            state = uiState,
            effect = effect,
            windowSizeClass = windowSizeClass,
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            actions.cancelJobs()
        }
    }
}

@Composable
internal fun TasksPageContentShell(
    state: TasksPageState,
    effect: SharedFlow<TasksPageEffect>,
    windowSizeClass: WindowSizeClass = androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2().windowSizeClass,
) {
    AdaptiveLayoutWrapper(
        state = state,
        effect = effect,
        windowSizeClass = windowSizeClass,
        compact = { state, effect ->
            TasksPageContentCompact(state, effect)
        },
        medium = { state, effect ->
            TasksPageContentMedium(state, effect)
        },
        expanded = { state, effect ->
            TasksPageContentExpanded(state, effect)
        },
    )
}

