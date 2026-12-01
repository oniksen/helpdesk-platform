package data.dto

import data.serializer.TaskStatusesMetaDtoSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TaskStatusesMetaDtoSerializer::class)
data class TaskStatusesMetaDto(val values: Map<String, String> = emptyMap())
