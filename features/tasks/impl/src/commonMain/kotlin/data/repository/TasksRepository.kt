package data.repository

import NetworkResult
import domain.model.Filters
import domain.model.Sort
import domain.model.TaskDetails
import domain.model.TasksPage

/** Контракт постраничной загрузки списка задач. */
internal interface TasksRepository {

    /**
     * Загрузка указанной страницы с фильтрами и сортировкой.
     *
     * @throws NoTransformationFoundException Не найдена трансформация для запрашиваемого типа ответа.
     * @throws DoubleReceiveException Если тело ответа уже было использовано.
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
     * @throws NoTransformationFoundException Не найдена трансформация для запрашиваемого типа ответа.
     * @throws DoubleReceiveException Если тело ответа уже было использовано.
     */
    suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails>

    companion object {
        const val DEFAULT_PAGE_SIZE = 10
    }
}
