package domain.usecase

import domain.model.TaskDetails
import domain.model.TaskHistoryItem
import domain.model.TaskTimelineStepState
import domain.model.TasksMeta
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TaskTimelineBuilderTest {
    @Test
    fun `keeps backend status order`() {
        val meta = TasksMeta(statuses = linkedMapOf("NEW" to "Новая", "ACCEPTED" to "Принята", "IN_PROGRESS" to "В работе"))
        val details = TaskDetails(
            id = 1, title = "t", description = "", dateCreate = "2026-01-01", dateClose = null,
            serviceId = 0, initiator = "", contacts = emptyList(), building = null, floor = null,
            room = null, status = "ACCEPTED", commercial = false, category = "",
            statuses = domain.model.Statuses(emptyList(), emptyList(), emptyList()),
            history = emptyList(), reopen = domain.model.TaskCounters(0, emptyList()), rework = domain.model.TaskCounters(0, emptyList()),
            reject = domain.model.TaskCounters(0, emptyList()),
        )
        val steps = buildTaskTimeline(details, meta)
        assertEquals(listOf("Новая", "Принята", "В работе").take(steps.size), steps.map { it.name })
    }
}