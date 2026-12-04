package model

import kotlinx.coroutines.flow.MutableSharedFlow
import presentation.details.effect.TaskDetailsEffect
import presentation.details.state.TaskDetailsState

internal data class TaskDetailsPreviewData(
    var state: TaskDetailsState,
    var effect: MutableSharedFlow<TaskDetailsEffect>,
)
