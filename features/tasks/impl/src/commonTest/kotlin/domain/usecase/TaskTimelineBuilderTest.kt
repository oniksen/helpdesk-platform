package domain.usecase

import domain.model.Statuses
import domain.model.TaskCounters
import domain.model.TaskDetails
import domain.model.TaskHistoryItem
import domain.model.TaskTimelineStepState
import domain.model.TasksMeta
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TaskTimelineBuilderTest {

    @Test
    fun `keeps backend status order`() {
        val meta = TasksMeta(
            statuses = linkedMapOf(
                "NEW" to "Новая",
                "ACCEPTED" to "Принята",
                "IN_PROGRESS" to "В работе",
            ),
        )

        val steps = buildTaskTimeline(details(status = "ACCEPTED"), meta)

        assertEquals(
            listOf("Новая", "Принята", "В работе"),
            steps.map { it.name },
            "Шаги должны идти в порядке ответа бэкенда",
        )
    }

    @Test
    fun `limits timeline to four steps`() {
        val meta = TasksMeta(
            statuses = linkedMapOf(
                "S1" to "Первый",
                "S2" to "Второй",
                "S3" to "Третий",
                "S4" to "Четвёртый",
                "S5" to "Пятый",
                "S6" to "Шестой",
            ),
        )

        val steps = buildTaskTimeline(details(status = "S6"), meta)

        assertEquals(
            listOf("Первый", "Четвёртый", "Пятый", "Шестой"),
            steps.map { it.name },
            "Должны остаться первый, два предыдущих и текущий статусы",
        )
        assertEquals(4, steps.size, "Таймлайн ограничен четырьмя шагами")
        assertEquals(TaskTimelineStepState.Completed, steps.first().state, "Первый статус уже пройден")
        assertEquals(TaskTimelineStepState.Current, steps.last().state, "Последний шаг — текущий статус")
    }

    @Test
    fun `marks current status`() {
        val meta = TasksMeta(
            statuses = linkedMapOf(
                "NEW" to "Новая",
                "ACCEPTED" to "Принята",
                "IN_PROGRESS" to "В работе",
            ),
        )

        val steps = buildTaskTimeline(details(status = "IN_PROGRESS"), meta)

        assertEquals(
            listOf(
                TaskTimelineStepState.Completed,
                TaskTimelineStepState.Completed,
                TaskTimelineStepState.Current,
            ),
            steps.map { it.state },
            "Предыдущие статусы завершены, текущий выделен",
        )
    }

    @Test
    fun `handles unknown current status`() {
        val meta = TasksMeta(
            statuses = linkedMapOf(
                "NEW" to "Новая",
                "ACCEPTED" to "Принята",
            ),
        )

        val steps = buildTaskTimeline(details(status = "ARCHIVED"), meta)

        assertEquals(1, steps.size, "Для неизвестного статуса возвращается один шаг")
        assertEquals("Не указано", steps.single().name, "Неизвестный статус показывается заглушкой")
        assertEquals(TaskTimelineStepState.Current, steps.single().state, "Заглушка считается текущим шагом")
    }

    @Test
    fun `uses creation date for the first step`() {
        val meta = TasksMeta(
            statuses = linkedMapOf(
                "NEW" to "Новая",
                "ACCEPTED" to "Принята",
            ),
        )
        val details = details(
            status = "ACCEPTED",
            dateCreate = "2026-01-01T10:00:00",
        ).copy(
            history = listOf(
                TaskHistoryItem(
                    userId = 1,
                    assigned = listOf("2026-01-02T08:00:00"),
                    inProgress = listOf("2026-01-02T09:00:00"),
                    completed = listOf("2026-01-03T11:00:00"),
                ),
            ),
        )

        val steps = buildTaskTimeline(details, meta)

        assertEquals("2026-01-01T10:00:00", steps.first().timestamp, "Первый шаг берёт дату создания")
        assertEquals(
            "2026-01-03T11:00:00",
            steps.last().timestamp,
            "Текущий шаг берёт максимальную дату из истории, игнорируя id назначенных пользователей",
        )
    }

    @Test
    fun `includes assigned timestamps when choosing current step time`() {
        val meta = TasksMeta(
            statuses = linkedMapOf(
                "NEW" to "Новая",
                "CLOSED" to "Закрыта",
            ),
        )
        val details = details(status = "CLOSED").copy(
            history = listOf(
                TaskHistoryItem(
                    userId = 10,
                    assigned = listOf("2026-12-07 08:42:24"),
                    inProgress = listOf("2026-12-07 08:42:06"),
                    completed = emptyList(),
                ),
            ),
        )

        val steps = buildTaskTimeline(details, meta)

        assertEquals(
            "2026-12-07 08:42:24",
            steps.last().timestamp,
            "Текущий шаг берёт максимальную метку из истории",
        )
    }

    private fun details(
        status: String?,
        dateCreate: String? = "2026-01-01T10:00:00",
    ): TaskDetails = TaskDetails(
        id = 1,
        title = "Течёт кран",
        description = "Описание",
        dateCreate = dateCreate,
        dateClose = null,
        serviceId = 18,
        initiator = "Иванов Иван",
        contacts = emptyList(),
        building = null,
        floor = null,
        room = null,
        status = status,
        commercial = false,
        category = "Сантехника",
        statuses = Statuses(emptyList(), emptyList(), emptyList()),
        history = emptyList(),
        reopen = TaskCounters(0, emptyList()),
        rework = TaskCounters(0, emptyList()),
        reject = TaskCounters(0, emptyList()),
    )
}
