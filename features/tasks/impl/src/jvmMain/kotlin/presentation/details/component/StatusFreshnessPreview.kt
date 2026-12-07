package presentation.details.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import presentation.details.screen.PreviewWrapper

@Preview
@Composable
private fun StatusFreshnessPreview() {
    PreviewWrapper {
        StatusFreshnessTable()
    }
}

@Preview
@Composable
private fun StatusFreshnessDarkPreview() {
    PreviewWrapper(dark = true) {
        StatusFreshnessTable()
    }
}

@Composable
private fun StatusFreshnessTable() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusFreshnessIndicator(lastUpdatedAt = null)
        StatusFreshnessIndicator(lastUpdatedAt = minutesAgo(0))
        StatusFreshnessIndicator(lastUpdatedAt = hoursAgo(3))
        StatusFreshnessIndicator(lastUpdatedAt = daysAgo(2))
        StatusFreshnessIndicator(lastUpdatedAt = daysAgo(10))
    }
}

private fun minutesAgo(minutes: Int): LocalDateTime = ago(minutes.minutes)

private fun hoursAgo(hours: Int): LocalDateTime = ago(hours.hours)

private fun daysAgo(days: Int): LocalDateTime = ago(days.days)

private fun ago(duration: kotlin.time.Duration): LocalDateTime =
    Clock.System.now()
        .minus(duration)
        .toLocalDateTime(TimeZone.currentSystemDefault())
