package data.repository

import AppException.ValidationError.MappingFailed
import NetworkResult
import domain.model.Filters
import domain.model.Sort
import domain.model.TaskDetails
import domain.model.TasksMeta
import domain.model.TasksPage

/** Контракт постраничной загрузки списка задач. */
internal interface TasksRepository {

    /**
     * Загрузка указанной страницы с фильтрами и сортировкой.
     *
     * @throws [MappingFailed] Не удалось преобразовать ответ в доменную модель.
     */
    suspend fun loadPage(
        page: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE,
        filters: Filters,
        sort: Sort,
    ): NetworkResult<TasksPage>

    /**
     * Загрузка подробной информации о задаче по её идентификатору.
     *
     * @throws [MappingFailed] Не удалось преобразовать ответ в доменную модель.
     */
    suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails>

    /**
     * Однократная загрузка справочников статусов, категорий, зданий и сервисов.
     */
    suspend fun loadTasksMeta(): NetworkResult<TasksMeta>

    companion object {
        const val DEFAULT_PAGE_SIZE = 10
    }
}
