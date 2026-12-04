package domain.usecase

import domain.model.TaskDetails
import domain.model.TaskTimelineStep
import domain.model.TaskTimelineStepState
import domain.model.TasksMeta

/** Название шага, если статус задачи отсутствует в метаданных. */
private const val UNKNOWN_STATUS_NAME = "Не указано"

/** Максимальное количество шагов таймлайна. */
private const val MAX_TIMELINE_STEPS = 4

/** Количество предыдущих статусов, которые добираются к первому и текущему. */
private const val PREVIOUS_STATUSES_TO_ADD = 2

internal fun buildTaskTimeline(details: TaskDetails, meta: TasksMeta): List<TaskTimelineStep> {
    val statuses = meta.statuses
    val keys = statuses.keys.toList()
    val currentIndex = keys.indexOf(details.status)
    if (keys.isEmpty() || currentIndex < 0) {
        return listOf(
            TaskTimelineStep(
                name = UNKNOWN_STATUS_NAME,
                timestamp = details.dateCreate,
                state = TaskTimelineStepState.Current,
            ),
        )
    }
    // Первый, текущий и два ближайших предыдущих статуса.
    val selected = linkedSetOf<Int>()
    selected.add(0)
    selected.add(currentIndex)
    var previous = currentIndex - 1
    var added = 0
    while (added < PREVIOUS_STATUSES_TO_ADD && previous >= 0) {
        selected.add(previous)
        added++
        previous--
    }
    // Если предыдущих не хватило — добираем следующие после текущего.
    var next = currentIndex + 1
    while (selected.size < MAX_TIMELINE_STEPS && next < keys.size) {
        selected.add(next)
        next++
    }
    // Время текущего шага — максимум из временных меток истории.
    // `assigned` содержит идентификаторы пользователей, а не даты, поэтому не используется.
    val currentTimestamp = details.history
        .flatMap { it.inProgress + it.completed }
        .maxOrNull()

    return selected
        .sorted()
        .take(MAX_TIMELINE_STEPS)
        .map { index ->
            val code = keys[index]
            TaskTimelineStep(
                name = statuses[code] ?: code,
                timestamp = when (index) {
                    0 -> details.dateCreate
                    currentIndex -> currentTimestamp
                    else -> null
                },
                state = when {
                    index < currentIndex -> TaskTimelineStepState.Completed
                    index == currentIndex -> TaskTimelineStepState.Current
                    else -> TaskTimelineStepState.Pending
                },
            )
        }
}
