package data.mapper

import AppException.ValidationError.MappingFailed
import data.dto.*
import domain.model.*

internal fun TasksPageDto.toDomain(meta: TasksMeta = TasksMeta.EMPTY): TasksPage {
    return TasksPage(
        data = this.dataDto?.mapNotNull { it?.toDomain(meta) } ?: emptyList(),
        pagination = this.paginationDto.toDomain()
    )
}

@Suppress("CyclomaticComplexMethod")
private fun TaskDataDto.toDomain(meta: TasksMeta): TaskData = TaskData(
    building = this.buildingDto?.let { id ->
        val raw = meta.buildings[id.toString()] ?: id.toString()
        if (raw.toIntOrNull() != null) "Корпус $raw" else raw
    } ?: "Не указано",
    category = this.categoryDto?.let { code -> meta.categories[code]?.name ?: "Не указано" } ?: "Текущая",
    categoryColor = this.categoryDto?.let { code -> meta.categories[code]?.defaultLabelColor ?: "#808080" } ?: "#808080",
    commercial = this.commercialDto ?: false,
    contacts = this.contactsDto?.filterNotNull() ?: emptyList(),
    dateCreate = this.dateCreateDto,
    description = this.descriptionDto ?: "Не указано",
    id = this.idDto?.toInt() ?: throw MappingFailed(
        field = "TaskDataDto.id",
        message = "Не указан ID задачи"
    ),
    initiator = this.initiatorDto ?: "Не указан инициатор",
    reopenCount = this.reopenCountDto ?: 0,
    service = meta.services[this.serviceIdDto.orEmpty()] ?: "Не указан",
    status = this.statusDto?.let { meta.statuses[it] ?: "Не указано" } ?: "Не указано",
    statuses = this.statusesDto.toDomain(),
    title = this.titleDto ?: "Не указано",
)

internal fun StatusesDto?.toDomain(): Statuses = Statuses(
    assignedUsersDto = this?.assignedUsersDto?.filterNotNull() ?: emptyList(),
    completedUsersDto = this?.completedUsersDto?.filterNotNull() ?: emptyList(),
    inProgressUsersDto = this?.inProgressUsersDto?.filterNotNull() ?: emptyList(),
)

private fun PaginationDto?.toDomain(): Pagination = Pagination(
    hasNext = this?.hasNextDto ?: false,
    hasPrevious = this?.hasPreviousDto ?: false,
    page = this?.pageDto ?: -1,
    pageSize = this?.pageSizeDto ?: -1,
    totalItems = this?.totalItemsDto ?: -1,
    totalPages = this?.totalPagesDto ?: -1,
)
