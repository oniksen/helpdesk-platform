package presentation.screen.shared.version

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import domain.AppUpdatePhase
import domain.AppUpdateStatus
import helpdesk_platform.features.settings.impl.generated.resources.Res
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_check_failed
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_error_copy
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_error_details
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_error_title
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_failed
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_restarting_in
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_title
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_version
import org.jetbrains.compose.resources.stringResource
import presentation.utils.titleResource

internal const val UPDATE_PROGRESS_TEST_TAG = "settings_update_progress"
internal const val UPDATE_ERROR_TOGGLE_TEST_TAG = "settings_update_error_toggle"
internal const val UPDATE_ERROR_DETAILS_TEST_TAG = "settings_update_error_details"
internal const val UPDATE_ERROR_COPY_TEST_TAG = "settings_update_error_copy"

@Composable
internal fun UpdateCard(
    modifier: Modifier = Modifier,
    status: AppUpdateStatus,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors().copy(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        when (status) {
            is AppUpdateStatus.InProgress -> InProgressContent(status)
            is AppUpdateStatus.Failed -> FailedContent(status)
            AppUpdateStatus.Hidden -> Unit
        }
    }
}

@Composable
private fun InProgressContent(status: AppUpdateStatus.InProgress) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(24.dp)
                .testTag(UPDATE_PROGRESS_TEST_TAG),
            strokeWidth = 3.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.settings_update_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = phaseText(status),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            status.version?.let { version ->
                Text(
                    text = stringResource(Res.string.settings_update_version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
private fun phaseText(status: AppUpdateStatus.InProgress): String {
    val phase = status.phase
    val seconds = status.secondsToRestart
    return if (phase == AppUpdatePhase.RESTARTING && seconds != null) {
        stringResource(Res.string.settings_update_restarting_in, seconds)
    } else {
        stringResource(phase.titleResource())
    }
}

@Composable
private fun FailedContent(status: AppUpdateStatus.Failed) {
    var expanded by remember { mutableStateOf(false) }
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val details = status.details.orEmpty()
    val checkFailed = status.phase == AppUpdatePhase.CHECKING

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(Res.string.settings_update_error_title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(
                if (checkFailed) Res.string.settings_update_check_failed else Res.string.settings_update_failed,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
        if (details.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .testTag(UPDATE_ERROR_TOGGLE_TEST_TAG)
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.settings_update_error_details),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (expanded) "▲" else "▼",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (expanded) {
                Text(
                    modifier = Modifier.testTag(UPDATE_ERROR_DETAILS_TEST_TAG),
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(
                    modifier = Modifier.testTag(UPDATE_ERROR_COPY_TEST_TAG),
                    onClick = { clipboardManager.setText(AnnotatedString(details)) },
                ) {
                    Text(text = stringResource(Res.string.settings_update_error_copy))
                }
            }
        }
    }
}
