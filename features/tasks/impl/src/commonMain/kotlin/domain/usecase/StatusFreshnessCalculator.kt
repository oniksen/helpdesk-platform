package domain.usecase

import domain.model.StatusFreshness
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

internal fun calculateStatusFreshness(
    lastUpdatedAt: LocalDateTime?,
    now: LocalDateTime,
): StatusFreshness {
    if (lastUpdatedAt == null) return StatusFreshness.Unknown
    val diffSeconds = (now.toInstant(TimeZone.UTC) - lastUpdatedAt.toInstant(TimeZone.UTC))
        .inWholeSeconds
    val diffDays = diffSeconds / (24 * 3600)
    return when {
        diffSeconds < 60 -> StatusFreshness.Now
        diffSeconds < 24 * 3600 -> StatusFreshness.Recently
        diffSeconds < 3 * 24 * 3600 -> StatusFreshness.DaysAgo(diffDays.toInt().coerceAtLeast(1))
        else -> StatusFreshness.Stale(diffDays.toInt().coerceAtLeast(1))
    }
}
