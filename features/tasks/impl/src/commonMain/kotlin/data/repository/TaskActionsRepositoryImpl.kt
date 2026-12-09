package data.repository

import AppException
import KtorClient
import NetworkResult
import data.dto.ErrorBody
import data.dto.actions.ChangeCommercialBodyDto
import data.dto.actions.ChangeStatusBodyDto
import data.dto.actions.CloseTaskBodyDto
import data.dto.actions.EmployeeStatusesDto
import data.dto.actions.EscalateTaskBodyDto
import data.dto.actions.RejectTaskBodyDto
import data.dto.actions.ReopenTaskBodyDto
import data.dto.actions.ReworkTaskBodyDto
import data.dto.actions.UpdateEmployeeStatusesBodyDto
import domain.model.TaskActionRequest
import domain.model.TaskStatus
import io.ktor.client.call.body
import io.ktor.client.plugins.retry
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.path
import safeNetworkCall
import kotlin.coroutines.cancellation.CancellationException

internal class TaskActionsRepositoryImpl(
    client: KtorClient,
) : TaskActionsRepository {
    private val httpClient = client.baseInstance()

    override suspend fun execute(
        taskId: Int,
        initiatorId: Int,
        request: TaskActionRequest,
    ): NetworkResult<Unit> = safeNetworkCall {
        when (request) {
            is TaskActionRequest.Close -> patch(
                taskId = taskId,
                actionPath = "close",
                body = CloseTaskBodyDto(closedBy = initiatorId, comment = request.comment),
            )
            TaskActionRequest.SubmitForCheck -> patch(
                taskId = taskId,
                actionPath = "status",
                body = ChangeStatusBodyDto(
                    statusCode = TaskStatus.REQUIRE_CHECK.code,
                    initiatorId = initiatorId,
                ),
            )
            is TaskActionRequest.Reject -> patch(
                taskId = taskId,
                actionPath = "reject",
                body = RejectTaskBodyDto(initiatorId = initiatorId, rejectReason = request.reason),
            )
            is TaskActionRequest.Rework -> patch(
                taskId = taskId,
                actionPath = "rework",
                body = ReworkTaskBodyDto(initiatorId = initiatorId, reworkReason = request.reason),
            )
            is TaskActionRequest.Reopen -> patch(
                taskId = taskId,
                actionPath = "reopen",
                body = ReopenTaskBodyDto(initiatorId = initiatorId, reopenReason = request.reason),
            )
            is TaskActionRequest.Escalate -> patch(
                taskId = taskId,
                actionPath = "escalation",
                body = EscalateTaskBodyDto(serviceId = request.serviceId, escalatedBy = initiatorId),
            )
            is TaskActionRequest.Commercialize -> patch(
                taskId = taskId,
                actionPath = "commercial-status",
                body = ChangeCommercialBodyDto(
                    initiatorId = initiatorId,
                    commercial = if (request.commercial) "Y" else "N",
                ),
            )
            is TaskActionRequest.AssignEmployees -> patch(
                taskId = taskId,
                actionPath = "employee_statuses",
                body = UpdateEmployeeStatusesBodyDto(
                    initiatorId = initiatorId,
                    statuses = EmployeeStatusesDto(
                        assignedUsers = request.assignedUsers,
                        inProgressUsers = request.inProgressUsers,
                        completedUsers = request.completedUsers,
                    ),
                ),
            )
        }
    }

    private suspend inline fun <reified T : Any> patch(
        taskId: Int,
        actionPath: String,
        body: T,
    ) {
        val response = httpClient.patch {
            // Мутирующее действие нельзя повторять: сервер мог уже его применить.
            retry { noRetry() }
            url {
                protocol = URLProtocol.HTTPS
                host = KtorClient.DEFAULT_BASE_URL
                path("help-desk", "v3", "tasks", taskId.toString(), actionPath)
            }
            contentType(ContentType.Application.Json)
            setBody(body)
        }

        if (response.status == HttpStatusCode.BadRequest) {
            throw actionFailed(response.readErrorCode())
        }

        if (!response.status.isSuccess()) {
            throw AppException.Network.ServerError(
                code = response.status.value,
                message = "Ошибка сервера: ${response.status.value}",
            )
        }
    }

    private suspend fun HttpResponse.readErrorCode(): String? =
        try {
            body<ErrorBody>().message
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private fun actionFailed(code: String?): AppException =
        AppException.TasksException.ActionFailed(code = code)
}
