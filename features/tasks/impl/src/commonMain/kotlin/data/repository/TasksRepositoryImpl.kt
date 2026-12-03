package data.repository

import AppException
import KtorClient
import NetworkResult
import data.dto.ErrorBody
import data.dto.TaskBuildingsMetaDto
import data.dto.TaskCategoriesMetaDto
import data.dto.TaskDetailsDto
import data.dto.TaskServicesMetaDto
import data.dto.TaskStatusesMetaDto
import data.dto.TasksPageDto
import data.mapper.toDomain
import data.mapper.toDto
import domain.model.Filters
import domain.model.Sort
import domain.model.TaskDetails
import domain.model.TasksMeta
import domain.model.TasksPage
import io.ktor.client.call.*
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_pagination
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_invalid_props
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import safeNetworkCall
import utils.toJsonString
import kotlin.coroutines.cancellation.CancellationException

internal class TasksRepositoryImpl(
    client: KtorClient,
) : TasksRepository {
    private val httpClient = client.baseInstance()
    private var tasksMeta: TasksMeta? = null

    override suspend fun loadPage(
        page: Int,
        pageSize: Int,
        filters: Filters,
        sort: Sort,
    ): NetworkResult<TasksPage> {
        val jsonFiltersDto = filters.toDto().toJsonString()
        val jsonSort = sort.toJsonString()

        return safeNetworkCall {
            val rawResponse = httpClient.get {
                method = HttpMethod.Get
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "tasks", "listing")
                    parameters.apply {
                        append("page_size", pageSize.toString())
                        append("page", page.toString())
                        append("filters", jsonFiltersDto)
                        append("sort", jsonSort)
                    }
                }
            }

            if (rawResponse.status == HttpStatusCode.BadRequest) {
                throw badRequestException(readBadRequestCode(rawResponse))
            }

            if (!rawResponse.status.isSuccess()) {
                throw AppException.Network.ServerError(
                    code = rawResponse.status.value,
                    message = "Ошибка сервера: ${rawResponse.status.value}"
                )
            }

            rawResponse.body<TasksPageDto>().toDomain(meta = tasksMeta ?: TasksMeta.EMPTY)
        }
    }

    private suspend fun readBadRequestCode(rawResponse: HttpResponse): String? =
        try {
            rawResponse.body<ErrorBody>().message
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private fun badRequestException(errorCode: String?): AppException = when (errorCode) {
        "incorrect_prop" -> AppException.TasksException.ListIncorrectPaginationProp(
            userMessageKey = Res.string.tasks_error_invalid_pagination.key,
        )
        else -> AppException.TasksException.ListIncorrectProp(
            userMessageKey = Res.string.tasks_error_invalid_props.key,
        )
    }

    override suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails> {
        return safeNetworkCall {
            httpClient.get {
                expectSuccess = true
                method = HttpMethod.Get
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "tasks", taskId.toString())
                }
            }.body<TaskDetailsDto>().toDomain()
        }
    }

    override suspend fun loadTasksMeta(): NetworkResult<TasksMeta> {
        tasksMeta?.let { return NetworkResult.Success(it) }

        return safeNetworkCall {
            val statuses = httpClient.get {
                expectSuccess = true
                method = HttpMethod.Get
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "tasks", "meta", "statuses")
                }
            }.body<TaskStatusesMetaDto>().toDomain()

            val categories = httpClient.get {
                expectSuccess = true
                method = HttpMethod.Get
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "tasks", "meta", "categories")
                }
            }.body<TaskCategoriesMetaDto>().toDomain()

            val buildings = httpClient.get {
                expectSuccess = true
                method = HttpMethod.Get
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "tasks", "meta", "buildings")
                }
            }.body<TaskBuildingsMetaDto>().toDomain()

            val services = httpClient.get {
                expectSuccess = true
                method = HttpMethod.Get
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "tasks", "meta", "services")
                }
            }.body<TaskServicesMetaDto>().toDomain()

            TasksMeta(
                statuses = statuses,
                categories = categories,
                buildings = buildings,
                services = services,
            ).also { tasksMeta = it }
        }
    }
}
