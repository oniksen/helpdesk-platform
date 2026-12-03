package model

import kotlinx.coroutines.flow.MutableSharedFlow
import presentation.effect.TasksPageEffect
import presentation.state.TasksPageState

internal data class PreviewPageData(
    var state: TasksPageState,
    var effect: MutableSharedFlow<TasksPageEffect>,
)
