package domain.policy

import domain.model.Statuses
import domain.model.TaskAction
import domain.model.TaskCounters
import domain.model.TaskDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import user.AccessLevel
import user.UserAccess
import user.UserRole

internal class TaskActionPolicyTest {

    @Test
    fun `availability depends on role level and status`() {
        CASES.forEach { case ->
            assertEquals(
                case.expected,
                TaskActionPolicy.availableActions(task(status = case.status), case.access),
                "Неверные действия для роли ${case.access.role}, уровня ${case.access.accessLevel} и статуса ${case.status}",
            )
        }
    }

    @Test
    fun `unknown status hides all actions`() {
        assertEquals(
            emptyList(),
            TaskActionPolicy.availableActions(task(status = "IN_PROGRESS"), MANAGER),
            "Неизвестный статус задачи не должен ронять политику",
        )
    }

    @Test
    fun `missing status hides all actions`() {
        assertEquals(
            emptyList(),
            TaskActionPolicy.availableActions(task(status = null), MANAGER),
            "Отсутствующий статус задачи не должен ронять политику",
        )
    }

    @Test
    fun `terminal statuses deny actions except reopen`() {
        assertEquals(
            emptyList(),
            TaskActionPolicy.availableActions(task(status = "REJECTED"), MANAGER),
            "Отклонённая задача не предлагает действий менеджеру",
        )
        assertEquals(
            listOf(TaskAction.Reopen),
            TaskActionPolicy.availableActions(task(status = "CLOSED"), MANAGER),
            "Закрытая задача предлагает менеджеру только повторное открытие",
        )
    }

    private fun task(status: String?): TaskDetails = TaskDetails(
        id = TASK_ID,
        title = "Течёт кран",
        description = "Описание задачи",
        dateCreate = null,
        dateClose = null,
        serviceId = SERVICE_ID,
        initiator = "Иванов Иван",
        contacts = emptyList(),
        building = null,
        floor = null,
        room = null,
        status = status,
        commercial = false,
        category = "CURRENT",
        statuses = Statuses(
            assignedUsersDto = emptyList(),
            inProgressUsersDto = emptyList(),
            completedUsersDto = emptyList(),
        ),
        history = emptyList(),
        reopen = TaskCounters(0, emptyList()),
        rework = TaskCounters(0, emptyList()),
        reject = TaskCounters(0, emptyList()),
    )

    private data class Case(
        val access: UserAccess,
        val status: String,
        val expected: List<TaskAction>,
    )

    private companion object {
        const val TASK_ID = 42
        const val SERVICE_ID = 18

        val MANAGER = UserAccess(UserRole.MANAGER, AccessLevel.EMPLOYEE)
        val DISPATCHER = UserAccess(UserRole.DISPATCHER, AccessLevel.EMPLOYEE)
        val DEPARTMENT_HEAD = UserAccess(UserRole.EMPLOYEE, AccessLevel.DEPARTMENT_HEAD)
        val COMPANY_DIRECTOR = UserAccess(UserRole.EMPLOYEE, AccessLevel.COMPANY_DIRECTOR)
        val HOLDING_DIRECTOR = UserAccess(UserRole.EMPLOYEE, AccessLevel.HOLDING_DIRECTOR)

        val CASES = listOf(
            Case(UserAccess(UserRole.EMPLOYEE, AccessLevel.EMPLOYEE), "ACCEPTED", emptyList()),
            Case(
                MANAGER,
                "REQUIRE_CHECK",
                listOf(
                    TaskAction.Close,
                    TaskAction.Reject,
                    TaskAction.Rework,
                    TaskAction.Escalate,
                    TaskAction.Commercialize,
                    TaskAction.AssignEmployees,
                ),
            ),
            Case(
                DISPATCHER,
                "REQUIRE_CHECK",
                listOf(
                    TaskAction.Close,
                    TaskAction.Reject,
                    TaskAction.Rework,
                    TaskAction.Escalate,
                    TaskAction.Commercialize,
                    TaskAction.AssignEmployees,
                ),
            ),
            Case(
                MANAGER,
                "ACCEPTED",
                listOf(
                    TaskAction.Reject,
                    TaskAction.Rework,
                    TaskAction.Escalate,
                    TaskAction.Commercialize,
                    TaskAction.AssignEmployees,
                ),
            ),
            Case(
                DEPARTMENT_HEAD,
                "ACCEPTED",
                listOf(
                    TaskAction.SubmitForCheck,
                    TaskAction.Rework,
                    TaskAction.Escalate,
                    TaskAction.Commercialize,
                    TaskAction.AssignEmployees,
                ),
            ),
            Case(
                HOLDING_DIRECTOR,
                "ACCEPTED",
                listOf(
                    TaskAction.Reject,
                    TaskAction.Rework,
                    TaskAction.Escalate,
                    TaskAction.AssignEmployees,
                ),
            ),
            Case(
                UserAccess(UserRole.MANAGER, AccessLevel.DEPARTMENT_HEAD),
                "ACCEPTED",
                listOf(
                    TaskAction.SubmitForCheck,
                    TaskAction.Reject,
                    TaskAction.Rework,
                    TaskAction.Escalate,
                    TaskAction.Commercialize,
                    TaskAction.AssignEmployees,
                ),
            ),
            Case(COMPANY_DIRECTOR, "CLOSED", listOf(TaskAction.Reopen)),
        )
    }
}
