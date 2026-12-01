package data.repository

import KtorClient
import NetworkResult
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
import io.ktor.http.*
import safeNetworkCall
import utils.toJsonString

internal class TasksRepositoryImpl(
    client: KtorClient,
) : TasksRepository {
    private val httpClient = client.baseInstance()

    override suspend fun loadPage(
        page: Int,
        pageSize: Int,
        filters: Filters,
        sort: Sort,
    ): NetworkResult<TasksPage> {
        val jsonFiltersDto = filters.toDto().toJsonString()
        val jsonSort = sort.toJsonString()

        return safeNetworkCall {
            httpClient.get {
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
            }.body<TasksPageDto>().toDomain(tasksMeta ?: TasksMeta.EMPTY)
        }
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

    private var tasksMeta: TasksMeta? = null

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
