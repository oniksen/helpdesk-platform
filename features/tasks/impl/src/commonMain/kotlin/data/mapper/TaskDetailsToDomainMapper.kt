package data.mapper

import AppException.ValidationError.MappingFailed
import data.dto.*
import domain.model.*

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
    history = this?.historyDto?.mapNotNull { it?.dateTimeDto } ?: emptyList(),
)

private fun TaskReworkDto?.toDomain(): TaskCounters = TaskCounters(
    count = this?.countDto ?: 0,
    history = this?.historyDto?.mapNotNull { it?.dateTimeDto } ?: emptyList(),
)

private fun TaskRejectDto?.toDomain(): TaskCounters = TaskCounters(
    count = this?.countDto ?: 0,
    history = this?.historyDto?.mapNotNull { it?.dateTimeDto } ?: emptyList(),
)
