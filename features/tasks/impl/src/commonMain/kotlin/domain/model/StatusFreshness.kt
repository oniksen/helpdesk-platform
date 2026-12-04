package domain.model

import kotlinx.datetime.LocalDateTime

internal sealed interface StatusFreshness {
    data object Unknown : StatusFreshness
    data object Now : StatusFreshness
    data object Recently : StatusFreshness
    data class DaysAgo(val days: Int) : StatusFreshness
    data class Stale(val days: Int) : StatusFreshness
}
