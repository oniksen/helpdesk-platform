package domain.usecase

import domain.model.StatusFreshness
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

internal class StatusFreshnessCalculatorTest {

    @Test
    fun `returns unknown for null date`() {
        assertEquals(
            StatusFreshness.Unknown,
            calculateStatusFreshness(lastUpdatedAt = null, now = NOW),
            "Без даты свежесть неизвестна",
        )
    }

    @Test
    fun `returns now within one minute`() {
        assertEquals(
            StatusFreshness.Now,
            calculateStatusFreshness(
                lastUpdatedAt = LocalDateTime(2026, 1, 1, 12, 0, 0),
                now = LocalDateTime(2026, 1, 1, 12, 0, 59),
            ),
            "Меньше минуты — статус только что обновлён",
        )
    }

    @Test
    fun `returns recently within one day`() {
        assertEquals(
            StatusFreshness.Recently,
            calculateStatusFreshness(
                lastUpdatedAt = LocalDateTime(2026, 1, 1, 12, 0, 0),
                now = LocalDateTime(2026, 1, 2, 11, 59, 0),
            ),
            "Меньше суток — недавнее обновление",
        )
    }

    @Test
    fun `returns days ago within three days`() {
        assertEquals(
            StatusFreshness.DaysAgo(2),
            calculateStatusFreshness(
                lastUpdatedAt = LocalDateTime(2026, 1, 1, 0, 0, 0),
                now = LocalDateTime(2026, 1, 3, 0, 0, 0),
            ),
            "От суток до трёх — количество прошедших дней",
        )
    }

    @Test
    fun `returns stale after three days`() {
        assertEquals(
            StatusFreshness.Stale(5),
            calculateStatusFreshness(
                lastUpdatedAt = LocalDateTime(2026, 1, 1, 0, 0, 0),
                now = LocalDateTime(2026, 1, 6, 0, 0, 0),
            ),
            "Три дня и больше — устаревший статус",
        )
    }

    @Test
    fun `uses exact freshness boundaries`() {
        BOUNDARY_CASES.forEach { (lastUpdatedAt, now, expected) ->
            assertEquals(
                expected,
                calculateStatusFreshness(lastUpdatedAt = lastUpdatedAt, now = now),
                "Неверная свежесть для границы $expected",
            )
        }
    }

    private companion object {
        val NOW = LocalDateTime(2026, 1, 10, 12, 0, 0)

        /** Границы: 60 секунд, 24 часа, 3 дня и 3 дня + 1 секунда. */
        val BOUNDARY_CASES: List<Triple<LocalDateTime, LocalDateTime, StatusFreshness>> = listOf(
            Triple(
                LocalDateTime(2026, 1, 1, 12, 0, 0),
                LocalDateTime(2026, 1, 1, 12, 1, 0),
                StatusFreshness.Recently,
            ),
            Triple(
                LocalDateTime(2026, 1, 1, 12, 0, 0),
                LocalDateTime(2026, 1, 2, 12, 0, 0),
                StatusFreshness.DaysAgo(1),
            ),
            Triple(
                LocalDateTime(2026, 1, 1, 0, 0, 0),
                LocalDateTime(2026, 1, 4, 0, 0, 0),
                StatusFreshness.Stale(3),
            ),
            Triple(
                LocalDateTime(2026, 1, 1, 0, 0, 0),
                LocalDateTime(2026, 1, 4, 0, 0, 1),
                StatusFreshness.Stale(3),
            ),
        )
    }
}
