package data.dto

import data.serializer.TaskServicesMetaDtoSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TaskServicesMetaDtoSerializer::class)
data class TaskServicesMetaDto(val values: List<TaskServiceMetaDto> = emptyList())
