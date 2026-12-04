package presentation.details.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import domain.model.TaskTimelineStep
import domain.model.TaskTimelineStepState
import presentation.details.screen.PreviewWrapper
import utils.TaskDetailsPreviewBuilder

@Preview
@Composable
private fun TaskTimelinePreview() {
    PreviewWrapper {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            TaskTimeline(steps = THREE_STEPS)
        }
    }
}

@Preview
@Composable
private fun TaskTimelineTruncatedPreview() {
    PreviewWrapper {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            TaskTimeline(steps = TaskDetailsPreviewBuilder.DEFAULT_TIMELINE)
        }
    }
}

private val THREE_STEPS = listOf(
    TaskTimelineStep(
        name = "Новая",
        timestamp = "12.11.2026",
        state = TaskTimelineStepState.Completed,
    ),
    TaskTimelineStep(
        name = "В работе",
        timestamp = "13.11.2026 09:10",
        state = TaskTimelineStepState.Current,
    ),
    TaskTimelineStep(
        name = "Завершена",
        timestamp = null,
        state = TaskTimelineStepState.Pending,
    ),
)
