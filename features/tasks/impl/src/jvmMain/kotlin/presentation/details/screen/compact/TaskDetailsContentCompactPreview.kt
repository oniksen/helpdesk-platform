package presentation.details.screen.compact

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import domain.model.TasksMeta
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import model.TaskDetailsPreviewData
import presentation.details.effect.TaskDetailsEffect
import presentation.details.screen.PreviewWrapper
import utils.TaskDetailsPreviewBuilder
import utils.taskDetailsPreviewData

@Preview
@Composable
private fun TaskDetailsCompactLoadedWithAssigneePreview() {
    CompactPreview(taskDetailsPreviewData {})
}

@Preview
@Composable
private fun TaskDetailsCompactLoadedWithAssigneeDarkPreview() {
    CompactPreview(taskDetailsPreviewData {}, dark = true)
}

@Preview
@Composable
private fun TaskDetailsCompactLoadedWithoutAssigneePreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(assignee = null) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactLoadingPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(loading = true, details = null) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactErrorPreview() {
    val data = taskDetailsPreviewData {
        updateState {
            copy(loading = false, details = null, error = TaskDetailsPreviewBuilder.DEFAULT_ERROR)
        }
        sendEffect(TaskDetailsEffect.ShowSnackBar(TaskDetailsPreviewBuilder.DEFAULT_ERROR))
    }
    CompactPreview(data)
}

@Preview
@Composable
private fun TaskDetailsCompactUnknownMetadataPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(meta = TasksMeta.EMPTY, timeline = emptyList()) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactLongContentPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState {
                copy(
                    details = details?.copy(
                        title = TaskDetailsPreviewBuilder.LONG_TITLE,
                        description = TaskDetailsPreviewBuilder.LONG_DESCRIPTION,
                    ),
                )
            }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactTimelineCollapsedPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(timeline = TaskDetailsPreviewBuilder.DEFAULT_TIMELINE) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactFreshnessNullPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(lastUpdatedAt = null) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactFreshnessGreenPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(lastUpdatedAt = minutesAgo(5)) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactFreshnessYellowPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(lastUpdatedAt = daysAgo(2)) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsCompactFreshnessRedPreview() {
    CompactPreview(
        taskDetailsPreviewData {
            updateState { copy(lastUpdatedAt = daysAgo(10)) }
        },
    )
}

@Composable
private fun CompactPreview(data: TaskDetailsPreviewData, dark: Boolean = false) {
    PreviewWrapper(dark = dark) {
        Box(modifier = Modifier.fillMaxSize()) {
            TaskDetailsContentCompact(state = data.state, effect = data.effect)
        }
    }
}

private fun minutesAgo(minutes: Int): LocalDateTime =
    Clock.System.now()
        .minus(minutes.minutes)
        .toLocalDateTime(TimeZone.currentSystemDefault())

private fun daysAgo(days: Int): LocalDateTime =
    Clock.System.now()
        .minus(days.days)
        .toLocalDateTime(TimeZone.currentSystemDefault())
