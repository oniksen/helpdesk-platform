package domain.usecase

import domain.model.TaskDetails
import domain.model.TaskTimelineStep
import domain.model.TaskTimelineStepState
import domain.model.TasksMeta

internal fun buildTaskTimeline(details: TaskDetails, meta: TasksMeta): List<TaskTimelineStep> {
    val statuses = meta.statuses
    if (statuses.isEmpty()) {
        return listOf(
            TaskTimelineStep(name = "Не указано", timestamp = details.dateCreate, state = TaskTimelineStepState.Current),
        )
    }
    val keys = statuses.keys.toList()
    val currentCode = details.status
    val currentIndex = keys.indexOf(currentCode)
    if (currentIndex < 0) {
        return listOf(
            TaskTimelineStep(name = "Не указано", timestamp = details.dateCreate, state = TaskTimelineStepState.Current),
        )
    }
    // Выбрать первый, текущий и два ближайших предыдущих (добирая следующие при необходимости).
    val selected = linkedSetOf<Int>()
    selected.add(0)
    selected.add(currentIndex)
    var prev = currentIndex - 1
    var added = 0
    while (added < 2 && prev >= 0) {
        selected.add(prev)
        added++
        prev--
    }
    // Если предыдущих не хватило — добираем следующие после текущего.
    var next = currentIndex + 1
    while (selected.size < 4 && next < keys.size) {
        selected.add(next)
        next++
    }
    // Ограничить 4, сортировать по исходному порядку.
    val sorted = selected.sorted().take(4)
    val historyTimestamps = details.history.flatMap { it.assigned.map { v -> v.toString() } + it.inProgress + it.completed }
    val currentTimestamp = historyTimestamps.maxOrNull()
    return sorted.map { idx ->
        val code = keys[idx]
        val name = statuses[code] ?: code
        val state = when {
            idx < currentIndex -> TaskTimelineStepState.Completed
            idx == currentIndex -> TaskTimelineStepState.Current
            else -> TaskTimelineStepState.Pending
        }
        val timestamp = when (idx) {
            0 -> details.dateCreate
            currentIndex -> currentTimestamp
            else -> null
        }
        TaskTimelineStep(name = name, timestamp = timestamp, state = state)
    }
}