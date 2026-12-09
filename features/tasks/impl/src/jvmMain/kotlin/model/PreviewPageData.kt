package model

import kotlinx.coroutines.flow.MutableSharedFlow
import presentation.list.effect.TasksPageEffect
import presentation.list.state.TasksPageState

internal data class PreviewPageData(
    var state: TasksPageState,
    var effect: MutableSharedFlow<TasksPageEffect>,
)
