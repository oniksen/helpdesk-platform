package presentation.details.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import domain.model.TaskDetails
import domain.model.TasksMeta
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_building
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_category
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_edit
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_floor
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_info
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_room
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_unknown_value
import org.jetbrains.compose.resources.stringResource

/** Блок «Информация»: корпус, этаж, кабинет и категория задачи. */
@Composable
internal fun InfoCard(
    details: TaskDetails,
    meta: TasksMeta,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(Res.string.task_details_unknown_value)
    val building = details.building?.let { meta.buildings[it.toString()] } ?: unknown
    val category = meta.categories[details.category]?.name ?: unknown

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.task_details_info),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onChange,
                    enabled = false,
                ) {
                    Text(text = stringResource(Res.string.task_details_edit))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoField(
                    modifier = Modifier.weight(1f),
                    label = stringResource(Res.string.task_details_building),
                    value = building,
                )
                InfoField(
                    modifier = Modifier.weight(1f),
                    label = stringResource(Res.string.task_details_floor),
                    value = details.floor ?: unknown,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoField(
                    modifier = Modifier.weight(1f),
                    label = stringResource(Res.string.task_details_room),
                    value = details.room ?: unknown,
                )
                InfoField(
                    modifier = Modifier.weight(1f),
                    label = stringResource(Res.string.task_details_category),
                    value = category,
                )
            }
        }
    }
}

@Composable
private fun InfoField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
