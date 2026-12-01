package data.dto

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class TaskServicesMetaDto(val values: List<TaskServiceMetaDto>)