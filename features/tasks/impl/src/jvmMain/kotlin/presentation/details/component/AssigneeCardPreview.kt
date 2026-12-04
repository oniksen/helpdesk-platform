package presentation.details.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import presentation.details.screen.PreviewWrapper
import utils.TaskDetailsPreviewBuilder

@Preview
@Composable
private fun AssigneeCardPreview() {
    PreviewWrapper {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AssigneeCard(assignee = TaskDetailsPreviewBuilder.DEFAULT_ASSIGNEE)
        }
    }
}

@Preview
@Composable
private fun AssigneeCardDarkPreview() {
    PreviewWrapper(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AssigneeCard(assignee = TaskDetailsPreviewBuilder.DEFAULT_ASSIGNEE)
        }
    }
}

@Preview
@Composable
private fun AssigneeCardWithoutAssigneePreview() {
    PreviewWrapper {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Исполнитель не определён — карточка скрыта",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
