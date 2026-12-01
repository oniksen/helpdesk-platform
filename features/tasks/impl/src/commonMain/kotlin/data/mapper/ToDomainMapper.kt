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

private fun StatusesDto?.toDomain(): Statuses = Statuses(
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

internal fun TaskDetailsDto.toDomain(): TaskDetails = TaskDetails(
    id = this.idDto ?: throw MappingFailed(
        field = "TaskDetailsDto.id",
        message = "Не указан ID задачи"
    ),
    title = this.titleDto ?: "Не указано",
    description = this.descriptionDto ?: "Не указано",
    dateCreate = this.dateCreateDto,
    dateClose = this.dateCloseDto,
    serviceId = this.serviceIdDto ?: 0,
    initiator = this.initiatorDto ?: "Не указан инициатор",
    contacts = this.contactsDto?.filterNotNull() ?: emptyList(),
    building = this.buildingDto,
    floor = this.floorDto,
    room = this.roomDto,
    status = this.statusDto,
    commercial = this.commercialDto ?: false,
    category = this.categoryDto ?: "CURRENT",
    statuses = this.statusesDto.toDomain(),
    history = this.historyDto?.mapNotNull { it?.toDomain() } ?: emptyList(),
    reopen = this.reopenDto.toDomain(),
    rework = this.reworkDto.toDomain(),
    reject = this.rejectDto.toDomain(),
)

private fun TaskHistoryItemDto.toDomain(): TaskHistoryItem = TaskHistoryItem(
    userId = this.userIdDto,
    assigned = this.assignedDto?.filterNotNull() ?: emptyList(),
    inProgress = this.inProgressDto?.filterNotNull() ?: emptyList(),
    completed = this.completedDto?.filterNotNull() ?: emptyList(),
)

private fun TaskReopenDto?.toDomain(): TaskCounters = TaskCounters(
    count = this?.countDto ?: 0,
    history = this?.historyDto?.filterNotNull() ?: emptyList(),
)

private fun TaskReworkDto?.toDomain(): TaskCounters = TaskCounters(
    count = this?.countDto ?: 0,
    history = this?.historyDto?.filterNotNull() ?: emptyList(),
)

private fun TaskRejectDto?.toDomain(): TaskCounters = TaskCounters(
    count = this?.countDto ?: 0,
    history = this?.historyDto?.filterNotNull() ?: emptyList(),
)

internal fun TaskStatusesMetaDto.toDomain(): Map<String, String> = this.values

internal fun TaskBuildingsMetaDto.toDomain(): Map<String, String> = this.values

internal fun TaskCategoriesMetaDto.toDomain(): Map<String, CategoryMeta> =
    this.values.mapValues { (_, dto) ->
        CategoryMeta(
            id = dto.idDto,
            name = dto.nameDto ?: "Не указано",
            defaultLabelColor = dto.defaultLabelColorDto,
        )
    }

internal fun TaskServicesMetaDto.toDomain(): Map<String, String> =
    this.values.mapNotNull { dto ->
        val id = dto.idDto ?: return@mapNotNull null
        val name = dto.nameDto ?: return@mapNotNull null
        id.toString() to name
    }.toMap()
