package presentation.details.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import domain.model.StatusFreshness
import domain.usecase.calculateStatusFreshness
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_status_unknown
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_updated_days_ago
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_updated_now
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_updated_recently
import kotlin.time.Clock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Зелёный цвет свежего статуса. */
private val FreshnessGreen = Color(0xFF2E7D32)

/** Жёлтый цвет статуса, обновлённого несколько дней назад. */
private val FreshnessYellow = Color(0xFFF9A825)

/** Красный цвет устаревшего статуса. */
private val FreshnessRed = Color(0xFFC62828)

/**
 * Показывает, как давно обновлялся статус задачи: точку-индикатор и подпись.
 * При отсутствии даты выводит серую заглушку.
 */
@Composable
internal fun StatusFreshnessIndicator(
    lastUpdatedAt: LocalDateTime?,
    modifier: Modifier = Modifier,
) {
    val freshness = calculateStatusFreshness(
        lastUpdatedAt = lastUpdatedAt,
        now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
    )
    val dotColor = freshness.dotColor()
    val textColor = if (freshness is StatusFreshness.Unknown) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        dotColor
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape),
        )
        Text(
            text = freshness.text(),
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
        )
    }
}

@Composable
private fun StatusFreshness.dotColor(): Color = when (this) {
    StatusFreshness.Unknown -> MaterialTheme.colorScheme.outline
    StatusFreshness.Now,
    StatusFreshness.Recently,
    -> FreshnessGreen

    is StatusFreshness.DaysAgo -> FreshnessYellow
    is StatusFreshness.Stale -> FreshnessRed
}

@Composable
private fun StatusFreshness.text(): String = when (this) {
    StatusFreshness.Unknown -> stringResource(Res.string.task_details_status_unknown)
    StatusFreshness.Now -> stringResource(Res.string.task_details_updated_now)
    StatusFreshness.Recently -> stringResource(Res.string.task_details_updated_recently)
    is StatusFreshness.DaysAgo -> pluralStringResource(
        resource = Res.plurals.task_details_updated_days_ago,
        quantity = days,
        days,
    )

    is StatusFreshness.Stale -> pluralStringResource(
        resource = Res.plurals.task_details_updated_days_ago,
        quantity = days,
        days,
    )
}
