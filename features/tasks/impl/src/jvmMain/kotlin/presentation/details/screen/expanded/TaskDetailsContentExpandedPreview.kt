package presentation.details.screen.expanded

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import domain.model.TasksMeta
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import model.TaskDetailsPreviewData
import presentation.details.screen.PreviewWrapper
import utils.TaskDetailsPreviewBuilder
import utils.taskDetailsPreviewData

@Preview
@Composable
private fun TaskDetailsExpandedLoadedWithAssigneePreview() {
    ExpandedPreview(taskDetailsPreviewData {})
}

@Preview
@Composable
private fun TaskDetailsExpandedLoadedWithAssigneeDarkPreview() {
    ExpandedPreview(taskDetailsPreviewData {}, dark = true)
}

@Preview
@Composable
private fun TaskDetailsExpandedLoadedWithoutAssigneePreview() {
    ExpandedPreview(
        taskDetailsPreviewData {
            updateState { copy(assignee = null) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsExpandedLoadingPreview() {
    ExpandedPreview(
        taskDetailsPreviewData {
            updateState { copy(loading = true, details = null) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsExpandedErrorPreview() {
    ExpandedPreview(
        taskDetailsPreviewData {
            updateState {
                copy(loading = false, details = null, error = TaskDetailsPreviewBuilder.DEFAULT_ERROR)
            }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsExpandedUnknownMetadataPreview() {
    ExpandedPreview(
        taskDetailsPreviewData {
            updateState { copy(meta = TasksMeta.EMPTY, timeline = emptyList()) }
        },
    )
}

@Preview
@Composable
private fun TaskDetailsExpandedLongContentPreview() {
    ExpandedPreview(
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
private fun TaskDetailsExpandedFreshnessYellowPreview() {
    ExpandedPreview(
        taskDetailsPreviewData {
            updateState { copy(lastUpdatedAt = daysAgo(2)) }
        },
    )
}

@Composable
private fun ExpandedPreview(data: TaskDetailsPreviewData, dark: Boolean = false) {
    PreviewWrapper(dark = dark) {
        Box(modifier = Modifier.fillMaxSize()) {
            TaskDetailsContentExpanded(state = data.state, effect = data.effect)
        }
    }
}

private fun daysAgo(days: Int): LocalDateTime =
    Clock.System.now()
        .minus(days.days)
        .toLocalDateTime(TimeZone.currentSystemDefault())
