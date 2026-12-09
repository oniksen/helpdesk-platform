package utils

import domain.model.CategoryMeta
import domain.model.ServiceUser
import domain.model.Statuses
import domain.model.TaskCounters
import domain.model.TaskDetails
import domain.model.TaskTimelineStep
import domain.model.TaskTimelineStepState
import domain.model.TasksMeta
import kotlinx.coroutines.flow.MutableSharedFlow
import model.TaskDetailsPreviewData
import presentation.details.effect.TaskDetailsEffect
import presentation.details.state.TaskDetailsState

internal class TaskDetailsPreviewBuilder {
    private var state: TaskDetailsState = TaskDetailsState(
        loading = false,
        details = DEFAULT_DETAILS,
        meta = DEFAULT_META,
        assignee = DEFAULT_ASSIGNEE,
        serviceUsers = listOf(DEFAULT_ASSIGNEE),
        timeline = DEFAULT_TIMELINE,
    )
    private var effect: MutableSharedFlow<TaskDetailsEffect> =
        MutableSharedFlow(replay = 1)

    fun updateState(block: TaskDetailsState.() -> TaskDetailsState) {
        state = block(state)
    }

    fun sendEffect(effect: TaskDetailsEffect) {
        this.effect.tryEmit(effect)
    }

    fun build(): TaskDetailsPreviewData = TaskDetailsPreviewData(state, effect)

    companion object {
        const val DEFAULT_ERROR = "Не удалось загрузить задачу"

        const val LONG_TITLE =
            "Протечка воды в душевой комнате на третьем этаже корпуса 2: " +
                "требуется срочный ремонт смесителя"

        const val LONG_DESCRIPTION =
            "Вода подтекает под смесителем, на полу образуется лужа. " +
                "Доступ в помещение возможен с 9:00 до 18:00 по будням. " +
                "Необходимо заменить прокладку и проверить герметичность соединений."

        val DEFAULT_DETAILS = TaskDetails(
            id = 6681,
            title = "Течёт кран в душевой",
            description = "Нужно заменить смеситель и проверить соединения под раковиной.",
            dateCreate = "12.11.2026",
            dateClose = null,
            serviceId = 11,
            initiator = "Иванов Иван Иванович",
            contacts = emptyList(),
            building = 2,
            floor = "3",
            room = "305",
            status = "IN_PROGRESS",
            commercial = false,
            category = "CURRENT",
            statuses = Statuses(
                assignedUsersDto = emptyList(),
                completedUsersDto = emptyList(),
                inProgressUsersDto = listOf(11),
            ),
            history = emptyList(),
            reopen = TaskCounters(0, emptyList()),
            rework = TaskCounters(0, emptyList()),
            reject = TaskCounters(0, emptyList()),
        )

        val DEFAULT_META = TasksMeta(
            statuses = mapOf(
                "NEW" to "Новая",
                "ASSIGNED" to "Назначена",
                "IN_PROGRESS" to "В работе",
                "DONE" to "Завершена",
                "CANCELLED" to "Отменена",
            ),
            categories = mapOf(
                "CURRENT" to CategoryMeta(id = 1, name = "Текущая", defaultLabelColor = "#FFA500"),
                "PLANNED" to CategoryMeta(id = 2, name = "Плановая", defaultLabelColor = "#2196F3"),
            ),
            buildings = mapOf("2" to "Корпус 2"),
            services = mapOf("11" to "Сантехники"),
        )

        val DEFAULT_ASSIGNEE = ServiceUser(
            id = 11,
            name = "Константин",
            surname = "Кузьмин",
            patronymic = "Андреевич",
            services = listOf(11),
            buildings = emptyList(),
            accessLevel = "EMPLOYEE",
            groups = emptyList(),
        )

        val DEFAULT_TIMELINE = listOf(
            TaskTimelineStep(
                name = "Новая",
                timestamp = "12.11.2026",
                state = TaskTimelineStepState.Completed,
            ),
            TaskTimelineStep(
                name = "Назначена",
                timestamp = "12.11.2026 14:20",
                state = TaskTimelineStepState.Completed,
            ),
            TaskTimelineStep(
                name = "В работе",
                timestamp = "13.11.2026 09:10",
                state = TaskTimelineStepState.Current,
            ),
            TaskTimelineStep(
                name = "Завершена",
                timestamp = null,
                state = TaskTimelineStepState.Pending,
            ),
        )
    }
}

internal fun taskDetailsPreviewData(block: TaskDetailsPreviewBuilder.() -> Unit): TaskDetailsPreviewData =
    TaskDetailsPreviewBuilder().apply(block).build()
