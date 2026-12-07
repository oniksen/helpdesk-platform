package presentation.details.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import domain.model.TaskTimelineStep
import domain.model.TaskTimelineStepState

/** Вертикальная шкала статусов задачи от создания до ожидаемых шагов. */
@Composable
internal fun TaskTimeline(
    steps: List<TaskTimelineStep>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        steps.forEachIndexed { index, step ->
            TimelineStep(
                step = step,
                isLast = index == steps.lastIndex,
            )
        }
    }
}

@Composable
private fun TimelineStep(
    step: TaskTimelineStep,
    isLast: Boolean,
) {
    Row {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            TimelineDot(state = step.state)
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(28.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.padding(bottom = if (isLast) 0.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = step.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (step.state == TaskTimelineStepState.Current) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Normal
                },
                color = if (step.state == TaskTimelineStepState.Pending) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            step.timestamp?.let { timestamp ->
                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TimelineDot(state: TaskTimelineStepState) {
    val isCurrent = state == TaskTimelineStepState.Current
    val outerSize = if (isCurrent) 16.dp else 12.dp
    val outerColor = when (state) {
        TaskTimelineStepState.Completed -> MaterialTheme.colorScheme.primary
        TaskTimelineStepState.Current -> MaterialTheme.colorScheme.primaryContainer
        TaskTimelineStepState.Pending -> MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = Modifier.size(outerSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(outerSize)
                .background(outerColor, CircleShape),
        )
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
    }
}
